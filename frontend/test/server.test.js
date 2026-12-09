import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { mkdtempSync, mkdirSync, writeFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createServer } from '../server.js';

let root, api, apiRequests, server, base;

function listen(s) {
  return new Promise(resolve => s.listen(0, '127.0.0.1', () => resolve(`http://127.0.0.1:${s.address().port}`)));
}

/** A raw GET, so paths such as /../ reach the server exactly as written. */
function rawGet(path) {
  return new Promise((resolve, reject) => {
    const { hostname, port } = new URL(base);
    http.get({ hostname, port, path }, response => {
      let body = '';
      response.on('data', chunk => { body += chunk; });
      response.on('end', () => resolve({ status: response.statusCode, headers: response.headers, body }));
    }).on('error', reject);
  });
}

before(async () => {
  root = mkdtempSync(join(tmpdir(), 'ronsm-frontend-'));
  mkdirSync(join(root, 'site', 'accounts', 'pages', 'student-login'), { recursive: true });
  writeFileSync(join(root, 'site', 'accounts', 'pages', 'student-login', 'StudentLogin.html'), '<h1>Sign in</h1>');
  writeFileSync(join(root, 'site', 'app.js'), 'export {};');
  writeFileSync(join(root, 'secret.txt'), 'outside the site');

  apiRequests = [];
  api = http.createServer((request, response) => {
    let body = '';
    request.on('data', chunk => { body += chunk; });
    request.on('end', () => {
      apiRequests.push({ method: request.method, url: request.url, authorization: request.headers.authorization, body });
      response.writeHead(409, { 'Content-Type': 'application/problem+json' });
      response.end(JSON.stringify({ title: 'Conflict', status: 409 }));
    });
  });
  const apiUrl = await listen(api);

  server = createServer({ root: join(root, 'site'), apiUrl });
  base = await listen(server);
});

after(() => {
  server.close();
  api.close();
  rmSync(root, { recursive: true, force: true });
});

test('serves the pages and scripts of the site', async () => {
  const page = await fetch(`${base}/accounts/pages/student-login/StudentLogin.html`);
  assert.equal(page.status, 200);
  assert.match(page.headers.get('content-type'), /^text\/html/);
  assert.equal(await page.text(), '<h1>Sign in</h1>');

  const script = await fetch(`${base}/app.js`);
  assert.match(script.headers.get('content-type'), /^text\/javascript/, 'browsers load ES modules only with a JavaScript type');
});

test('the address of the site opens the student sign-in screen', async () => {
  const response = await fetch(base, { redirect: 'manual' });

  assert.equal(response.status, 302);
  assert.equal(response.headers.get('location'), '/accounts/pages/student-login/StudentLogin.html');
});

test('a file that is not there is 404', async () => {
  assert.equal((await fetch(`${base}/nothing/here.html`)).status, 404);
});

test('nothing outside the site folder is served', async () => {
  for (const path of ['/../secret.txt', '/%2e%2e/secret.txt', '/accounts/..%2f..%2fsecret.txt']) {
    const response = await rawGet(path);
    assert.notEqual(response.status, 200, path);
    assert.doesNotMatch(response.body, /outside the site/, path);
  }
});

test('passes /api requests to the REST API unchanged and returns its answer', async () => {
  const response = await fetch(`${base}/api/auth/register?x=1`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer t-1' },
    body: JSON.stringify({ contact: 'sarah@student.ug' }),
  });

  assert.equal(response.status, 409);
  assert.match(response.headers.get('content-type'), /problem\+json/);
  assert.deepEqual(await response.json(), { title: 'Conflict', status: 409 });
  assert.deepEqual(apiRequests.at(-1), {
    method: 'POST', url: '/api/auth/register?x=1', authorization: 'Bearer t-1', body: '{"contact":"sarah@student.ug"}',
  });
});

test('when the REST API is not running, /api answers 502 with a problem detail', async () => {
  const offline = createServer({ root: join(root, 'site'), apiUrl: 'http://127.0.0.1:1' });
  const offlineBase = await listen(offline);
  try {
    const response = await fetch(`${offlineBase}/api/me`);

    assert.equal(response.status, 502);
    assert.match(response.headers.get('content-type'), /problem\+json/);
    assert.match((await response.json()).detail, /REST API/);
  } finally {
    offline.close();
  }
});
