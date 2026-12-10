import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createSessionStore } from '../../src/shared/session.js';
import { memoryStorage } from '../fakes.js';

const now = () => new Date('2026-12-09T10:00:00Z');
const signedIn = { token: 't-1', userId: 'u-1', role: 'STUDENT', expiresAt: '2026-12-09T12:00:00Z' };

test('keeps the signed-in session until it is cleared', () => {
  const store = createSessionStore(memoryStorage(), now);

  store.save(signedIn);
  assert.deepEqual(store.current(), signedIn);
  assert.equal(store.token(), 't-1');

  store.clear();
  assert.equal(store.current(), null);
  assert.equal(store.token(), null);
});

test('a page opened later finds the same session', () => {
  const storage = memoryStorage();
  createSessionStore(storage, now).save(signedIn);

  assert.deepEqual(createSessionStore(storage, now).current(), signedIn);
});

test('forgets a session once the API says it has expired (FR-002: sessions expire)', () => {
  const storage = memoryStorage();
  const store = createSessionStore(storage, () => new Date('2026-12-09T12:00:00Z'));
  store.save(signedIn);

  assert.equal(store.current(), null);
  assert.equal(createSessionStore(storage, now).current(), null, 'the expired session is removed from storage');
});

test('treats storage it cannot read as signed out', () => {
  const storage = memoryStorage();
  storage.setItem('ronsm.session', '{not json');

  assert.equal(createSessionStore(storage, now).current(), null);
});
