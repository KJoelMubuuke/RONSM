// On Vercel, vercel.json does what server.js does locally: it serves the screens, opens the student
// login first, and passes every /api request to the REST API, so screens and API share one origin.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { readFileSync, existsSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { createServer } from '../server.js';

const FRONTEND = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const config = JSON.parse(readFileSync(join(FRONTEND, 'vercel.json'), 'utf8'));

/** Where server.js sends a visitor who opens the site's address. */
async function localHome() {
  const server = createServer({ root: join(FRONTEND, 'src'), apiUrl: 'http://127.0.0.1:9' });
  await new Promise(done => server.listen(0, '127.0.0.1', done));
  try {
    return await new Promise((done, fail) => {
      http.get({ host: '127.0.0.1', port: server.address().port, path: '/' }, response => {
        response.resume();
        done(response.headers.location);
      }).on('error', fail);
    });
  } finally {
    server.close();
  }
}

test('Vercel publishes the screens folder, and only after the tests pass', () => {
  assert.equal(config.outputDirectory, 'src');
  assert.equal(config.buildCommand, 'npm test');
});

test('Vercel opens the same first screen as server.js, and that screen exists', async () => {
  const home = config.redirects.find(redirect => redirect.source === '/');
  assert.ok(home, 'vercel.json redirects / somewhere');
  assert.equal(home.destination, await localHome());
  assert.equal(home.permanent, false, 'browsers must not remember the first screen for ever');
  assert.ok(existsSync(join(FRONTEND, 'src', home.destination)), `${home.destination} exists in src/`);
});

test('every /api request goes to the REST API over HTTPS with its path unchanged', () => {
  const api = config.rewrites.find(rewrite => rewrite.source === '/api/:path*');
  assert.ok(api, 'vercel.json passes /api/... on');
  assert.match(api.destination, /^https:\/\/[^/]+\/api\/:path\*$/);
});
