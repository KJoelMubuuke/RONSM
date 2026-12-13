// The adapter that saves a file from a signed link to the device under a chosen name (FR-025, FR-035), so the
// student stays on the page. The store must allow the site to read the file (CORS, A-37).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createFileSaver } from '../../src/content/infrastructure/file-saver.js';
import { fakeFetch } from '../fakes.js';

function fakeBrowser() {
  const events = [];
  const document = {
    body: { append: element => events.push(['append', element.download, element.href]) },
    createElement: tag => ({ tag, click() { events.push(['click', this.download, this.href]); }, remove() { events.push(['remove']); } }),
  };
  const URL = {
    createObjectURL: blob => { events.push(['link', blob]); return 'blob:file-1'; },
    revokeObjectURL: link => events.push(['revoke', link]),
  };
  return { document, URL, events, later: action => action() };
}

test('FR-025, FR-035: the file is fetched and saved under the given name', async () => {
  const blob = new Blob(['%PDF']);
  const { fetch, calls } = fakeFetch({ ok: true, status: 200, blob: async () => blob });
  const browser = fakeBrowser();

  await createFileSaver({ fetch, ...browser })('https://store.test/p.pdf?signed', 'Physics Paper 1 (2024).pdf');

  assert.equal(calls[0].url, 'https://store.test/p.pdf?signed');
  assert.deepEqual(browser.events, [
    ['link', blob],
    ['append', 'Physics Paper 1 (2024).pdf', 'blob:file-1'],
    ['click', 'Physics Paper 1 (2024).pdf', 'blob:file-1'],
    ['remove'],
    ['revoke', 'blob:file-1'],
  ]);
});

test('a refusal from the store is an error, and nothing is saved', async () => {
  const { fetch } = fakeFetch({ ok: false, status: 403, blob: async () => new Blob([]) });
  const browser = fakeBrowser();

  await assert.rejects(createFileSaver({ fetch, ...browser })('https://store.test/p.pdf?expired', 'p.pdf'), /403/);
  assert.deepEqual(browser.events, []);
});
