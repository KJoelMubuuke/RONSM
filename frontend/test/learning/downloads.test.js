import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createDownloads } from '../../src/learning/application/downloads.js';
import { apiError, fakeApi } from '../fakes.js';
import { curriculum, guide, lesson, paper } from './fixtures.js';

/** The offline store's port, in memory. */
function memoryStore(...kept) {
  const rows = new Map(kept.map(copy => [`${copy.kind}/${copy.id}`, copy]));
  return {
    rows,
    all: async () => [...rows.values()],
    get: async (kind, id) => rows.get(`${kind}/${id}`) ?? null,
    put: async copy => { rows.set(`${copy.kind}/${copy.id}`, { ...copy, key: `${copy.kind}/${copy.id}` }); },
    remove: async (kind, id) => { rows.delete(`${kind}/${id}`); },
  };
}

const file = { size: 2516582, type: 'application/pdf' };
const resources = { 'question-papers': paper(), 'premium-guides': guide(), lessons: lesson() };
const answers = (changes = {}) => ({
  ...curriculum,
  describe: kind => resources[kind],
  download: kind => ({ type: 'QUESTION_PAPER', id: resources[kind].id, storageKey: `papers/${resources[kind].id}.pdf`, url: 'https://files.example/signed' }),
  purchased: [guide()],
  ...changes,
});
const kept = (changes = {}) => ({
  kind: 'question-papers', id: 'pap-1', key: 'question-papers/pap-1', title: 'UCE Mathematics Paper 1 (2023)', noun: 'Question Paper',
  place: 'Mathematics • S4', access: 'FREE', status: 'ready', fileType: 'PDF', sizeBytes: 2516582, savedAt: '2026-12-14T08:00:00.000Z',
  file, ...changes,
});

function downloads({ api = fakeApi(answers()).api, store = memoryStore(), fetchFile = async () => file } = {}) {
  return createDownloads({ api, store, fetchFile, now: () => new Date('2026-12-14T08:00:00Z') });
}

test('keeping a paper fetches its file through the signed link and keeps it with its type, size and day (SRS 13.1, 13.3, FR-035)', async () => {
  const store = memoryStore();
  const links = [];

  const copy = await downloads({ store, fetchFile: async url => { links.push(url); return file; } }).keep('question-papers', 'pap-1');

  assert.deepEqual(links, ['https://files.example/signed']);
  assert.deepEqual([copy.status, copy.fileType, copy.size, copy.saved], ['ready', 'PDF', '2.4 MB', '14 Dec 2026']);
  assert.equal(store.rows.get('question-papers/pap-1').file, file);
});

test('a copy whose file could not be fetched is kept as failed, and retrying it makes it ready (SRS 13.3)', async () => {
  const store = memoryStore();
  await downloads({ store, fetchFile: async () => { throw new TypeError('Failed to fetch'); } }).keep('question-papers', 'pap-1');
  assert.equal(store.rows.get('question-papers/pap-1').status, 'failed');

  await downloads({ store }).keep('question-papers', 'pap-1');

  assert.equal(store.rows.get('question-papers/pap-1').status, 'ready');
});

test('a copy the API refuses (a premium guide not bought) is not kept, and the refusal reaches the screen (FR-025, FR-045)', async () => {
  const store = memoryStore();
  const { api } = fakeApi(answers({ download: apiError(403, 'Buy this guide first') }));

  await assert.rejects(downloads({ api, store }).keep('premium-guides', 'gui-1'), { status: 403 });

  assert.equal(store.rows.size, 0);
});

test('a lesson is never kept: it needs an internet connection (SRS 7.6, 13.3)', async () => {
  const { api, calls } = fakeApi(answers());

  await assert.rejects(downloads({ api }).keep('lessons', 'les-1'), /needs an internet connection/);

  assert.ok(!calls.some(([method]) => method === 'download'));
});

test('the list shows the newest copies first, their sizes, the space used and how many are ready (SRS 13.3)', async () => {
  const store = memoryStore(
    kept({ id: 'pap-2', key: 'question-papers/pap-2', savedAt: '2026-12-10T08:00:00.000Z', sizeBytes: 870400 }),
    kept(),
    kept({ id: 'pap-3', key: 'question-papers/pap-3', status: 'failed', sizeBytes: null, file: null }));

  const found = await downloads({ store }).list();

  assert.deepEqual(found.copies.map(copy => [copy.id, copy.size, copy.status]),
    [['pap-1', '2.4 MB', 'ready'], ['pap-3', '', 'failed'], ['pap-2', '850 KB', 'ready']]);
  assert.deepEqual([found.used, found.ready], ['3.2 MB', 2]);
  assert.ok(found.copies.every(copy => !('file' in copy)));
});

test('a premium copy whose purchase ended is deleted from this device; one still owned stays (SRS 13.3, A-39)', async () => {
  const store = memoryStore(
    kept({ kind: 'premium-guides', id: 'gui-1', key: 'premium-guides/gui-1', access: 'PREMIUM', title: 'Worked answers' }),
    kept({ kind: 'premium-guides', id: 'gui-2', key: 'premium-guides/gui-2', access: 'PREMIUM', title: 'Refunded answers' }));

  const found = await downloads({ store }).list();

  assert.deepEqual(found.copies.map(copy => copy.id), ['gui-1']);
  assert.deepEqual(found.withdrawn, ['Refunded answers']);
  assert.deepEqual([...store.rows.keys()], ['premium-guides/gui-1']);
});

test('offline, the purchases cannot be checked, so premium copies stay until the next check (SRS 13.3)', async () => {
  const store = memoryStore(kept({ kind: 'premium-guides', id: 'gui-2', key: 'premium-guides/gui-2', access: 'PREMIUM' }));
  const { api } = fakeApi(answers({ purchased: new TypeError('Failed to fetch') }));

  const found = await downloads({ api, store }).list();

  assert.deepEqual([found.copies.length, found.withdrawn], [1, []]);
});

test('free copies need no check of purchases', async () => {
  const { api, calls } = fakeApi(answers());

  await downloads({ api, store: memoryStore(kept()) }).list();

  assert.ok(!calls.some(([method]) => method === 'purchased'));
});

test('a copy\'s details come from this device and, when online, from the API (SRS 7.6)', async () => {
  const store = memoryStore(kept());

  const online = await downloads({ store }).details('question-papers', 'pap-1');
  const offline = await downloads({ store, api: fakeApi(answers({ describe: new TypeError('Failed to fetch') })).api })
    .details('question-papers', 'pap-1');

  assert.deepEqual([online.copy.size, online.resource.title, online.resource.downloadable], ['2.4 MB', 'UCE Mathematics Paper 1 (2023)', true]);
  assert.deepEqual([offline.copy.title, offline.resource], ['UCE Mathematics Paper 1 (2023)', null]);
});

test('a resource not kept here has no copy; one that is gone from the platform has no resource', async () => {
  const gone = fakeApi(answers({ describe: apiError(404) })).api;

  const notKept = await downloads().details('question-papers', 'pap-1');
  const removed = await downloads({ api: gone }).details('question-papers', 'pap-1');

  assert.deepEqual([notKept.copy, notKept.resource.id], [null, 'pap-1']);
  assert.deepEqual([removed.copy, removed.resource], [null, null]);
});

test('a copy is opened from this device, and deleted from it (SRS 13.3)', async () => {
  const store = memoryStore(kept());
  const offline = downloads({ store });

  assert.equal(await offline.file('question-papers', 'pap-1'), file);
  await offline.forget('question-papers', 'pap-1');

  assert.deepEqual([store.rows.size, await offline.file('question-papers', 'pap-1')], [0, null]);
});
