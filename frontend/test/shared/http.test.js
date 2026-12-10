import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHttpClient, ApiError } from '../../src/shared/http.js';
import { fakeFetch, jsonAnswer } from '../fakes.js';

const signedOut = { token: () => null };

test('sends a JSON body and reads the JSON answer', async () => {
  const { fetch, calls } = fakeFetch(jsonAnswer(201, { userId: 'u-1' }));
  const http = createHttpClient({ fetch, session: signedOut });

  const answer = await http.post('/api/auth/register', { contact: 'sarah@student.ug', password: 'a-long-secret' });

  assert.deepEqual(answer, { userId: 'u-1' });
  assert.equal(calls[0].url, '/api/auth/register');
  assert.equal(calls[0].init.method, 'POST');
  assert.equal(calls[0].init.headers['Content-Type'], 'application/json');
  assert.deepEqual(JSON.parse(calls[0].init.body), { contact: 'sarah@student.ug', password: 'a-long-secret' });
});

test('sends the session token as a bearer token (the API reads Authorization: Bearer)', async () => {
  const { fetch, calls } = fakeFetch(jsonAnswer(200, { userId: 'u-1', role: 'STUDENT' }));
  const http = createHttpClient({ fetch, session: { token: () => 't-123' } });

  await http.get('/api/auth/session');

  assert.equal(calls[0].init.method, 'GET');
  assert.equal(calls[0].init.headers.Authorization, 'Bearer t-123');
  assert.equal(calls[0].init.body, undefined);
});

test('sends no Authorization header when no one is signed in', async () => {
  const { fetch, calls } = fakeFetch(jsonAnswer(202, {}));
  const http = createHttpClient({ fetch, session: signedOut });

  await http.post('/api/auth/password-reset', { contact: 'sarah@student.ug' });

  assert.equal('Authorization' in calls[0].init.headers, false);
});

test('an answer without a body gives null', async () => {
  const { fetch } = fakeFetch(new Response(null, { status: 204 }), new Response('', { status: 202 }));
  const http = createHttpClient({ fetch, session: signedOut });

  assert.equal(await http.put('/api/me/display-name', { displayName: 'Sarah' }), null);
  assert.equal(await http.delete('/api/me'), null);
});

test('a problem detail from the API (RFC 9457) becomes an ApiError with its status, title and detail', async () => {
  const problem = { type: 'about:blank', title: 'Conflict', status: 409, detail: 'That contact is already registered.' };
  const { fetch } = fakeFetch(jsonAnswer(409, problem, 'application/problem+json'));
  const http = createHttpClient({ fetch, session: signedOut });

  const error = await http.post('/api/auth/register', {}).catch(e => e);

  assert.ok(error instanceof ApiError);
  assert.equal(error.status, 409);
  assert.equal(error.title, 'Conflict');
  assert.equal(error.detail, 'That contact is already registered.');
  assert.equal(error.message, 'That contact is already registered.');
});

test('an error without a problem detail still carries its status', async () => {
  const { fetch } = fakeFetch(new Response('<html>Bad gateway</html>', { status: 502, headers: { 'Content-Type': 'text/html' } }));
  const http = createHttpClient({ fetch, session: signedOut });

  const error = await http.get('/api/me').catch(e => e);

  assert.ok(error instanceof ApiError);
  assert.equal(error.status, 502);
  assert.match(error.message, /502/);
});

test('a server that cannot be reached gives an ApiError with status 0', async () => {
  const { fetch } = fakeFetch(new TypeError('fetch failed'));
  const http = createHttpClient({ fetch, session: signedOut });

  const error = await http.get('/api/me').catch(e => e);

  assert.ok(error instanceof ApiError);
  assert.equal(error.status, 0);
  assert.match(error.message, /reach/i);
});

test('puts the base URL in front of every path', async () => {
  const { fetch, calls } = fakeFetch(jsonAnswer(200, {}));
  const http = createHttpClient({ fetch, session: signedOut, baseUrl: 'http://localhost:8080' });

  await http.get('/api/me');

  assert.equal(calls[0].url, 'http://localhost:8080/api/me');
});
