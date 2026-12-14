import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createFileFetcher, createOfflineStore } from '../../src/learning/infrastructure/offline-store.js';
import { fakeFetch } from '../fakes.js';

/** The part of the browser's IndexedDB the store uses: one database with one object store, answering asynchronously. */
function fakeIndexedDB() {
  const rows = new Map();
  const opens = [];
  let made = null;
  const later = run => {
    const request = {};
    queueMicrotask(() => { request.result = run(); request.onsuccess?.(); });
    return request;
  };
  const store = {
    getAll: () => later(() => [...rows.values()].map(row => structuredClone(row))),
    get: key => later(() => (rows.has(key) ? structuredClone(rows.get(key)) : undefined)),
    put: value => later(() => { rows.set(value[made.keyPath], structuredClone(value)); }),
    delete: key => later(() => { rows.delete(key); }),
  };
  const database = {
    createObjectStore: (name, options) => { made = { name, ...options }; },
    transaction: () => ({ objectStore: () => store }),
  };
  return {
    rows, opens, made: () => made,
    open: (name, version) => {
      opens.push([name, version]);
      const request = { result: database };
      queueMicrotask(() => { if (!made) request.onupgradeneeded?.(); request.onsuccess?.(); });
      return request;
    },
  };
}

const copy = (changes = {}) => ({ kind: 'question-papers', id: 'pap-1', title: 'UCE Mathematics Paper 1 (2023)', file: 'pdf bytes', ...changes });

test('a copy kept on this device is found again by its kind and id, and listed (SRS 7.6, 13.3)', async () => {
  const store = createOfflineStore(fakeIndexedDB());

  await store.put(copy());

  assert.equal((await store.get('question-papers', 'pap-1')).title, 'UCE Mathematics Paper 1 (2023)');
  assert.deepEqual((await store.all()).map(found => found.key), ['question-papers/pap-1']);
  assert.equal(await store.get('materials', 'pap-1'), null);
});

test('keeping a copy again replaces the one kept before', async () => {
  const store = createOfflineStore(fakeIndexedDB());

  await store.put(copy({ status: 'failed' }));
  await store.put(copy({ status: 'ready' }));

  assert.deepEqual((await store.all()).map(found => found.status), ['ready']);
});

test('a deleted copy is gone from this device (SRS 13.3)', async () => {
  const store = createOfflineStore(fakeIndexedDB());
  await store.put(copy());

  await store.remove('question-papers', 'pap-1');

  assert.deepEqual(await store.all(), []);
});

test('the database is opened once, and its store is made the first time', async () => {
  const indexedDB = fakeIndexedDB();
  const store = createOfflineStore(indexedDB);

  await store.all();
  await store.put(copy());

  assert.deepEqual(indexedDB.opens, [['ronsm-offline', 1]]);
  assert.deepEqual(indexedDB.made(), { name: 'copies', keyPath: 'key' });
});

test('a file is fetched from its signed link as a Blob', async () => {
  const { fetch, calls } = fakeFetch(new Response('pdf bytes', { status: 200, headers: { 'Content-Type': 'application/pdf' } }));

  const file = await createFileFetcher(fetch)('https://files.example/pap-1.pdf?signature=x');

  assert.deepEqual([calls[0].url, file.size, file.type], ['https://files.example/pap-1.pdf?signature=x', 9, 'application/pdf']);
});

test('a refused or broken fetch is an error, so the copy can be retried', async () => {
  const refused = createFileFetcher(fakeFetch(new Response('', { status: 403 })).fetch);
  const broken = createFileFetcher(fakeFetch(new TypeError('Failed to fetch')).fetch);

  await assert.rejects(refused('https://files.example/x'), /could not be fetched/);
  await assert.rejects(broken('https://files.example/x'), /Failed to fetch/);
});
