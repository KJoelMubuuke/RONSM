// The adapter that sends a new file to storage with the signed link the API gave (SRS 9.3, A-37).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createFileSender } from '../../src/content/infrastructure/file-sender.js';
import { fakeFetch } from '../fakes.js';

test('SRS 9.3: the file is PUT to the signed link, with its type', async () => {
  const file = { name: 'a.pdf' };
  const { fetch, calls } = fakeFetch({ ok: true, status: 200 });

  await createFileSender({ fetch })('https://store.test/documents/u.pdf?signed', file, 'application/pdf');

  assert.deepEqual(calls, [{ url: 'https://store.test/documents/u.pdf?signed', init: { method: 'PUT', body: file, headers: { 'Content-Type': 'application/pdf' } } }]);
});

test('a refusal from storage is an error that says so', async () => {
  const { fetch } = fakeFetch({ ok: false, status: 403 });

  await assert.rejects(createFileSender({ fetch })('https://store.test/u?expired', {}, 'application/pdf'),
    { message: 'The file could not be uploaded (403). Please try again.' });
});

test('storage that cannot be reached, or that does not allow this site, is an error that says so', async () => {
  const { fetch } = fakeFetch(new TypeError('Failed to fetch'));

  await assert.rejects(createFileSender({ fetch })('https://store.test/u', {}, 'application/pdf'),
    { message: 'The file could not be uploaded: storage cannot be reached. Please try again.' });
});
