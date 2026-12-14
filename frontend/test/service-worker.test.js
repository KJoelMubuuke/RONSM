import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

const CODE = readFileSync(new URL('../src/service-worker.js', import.meta.url), 'utf8');
const SITE = 'https://ronsm.example';

/** Runs the worker in a sandbox with a cache in memory and a network that is up or down. */
function worker({ online = true, older = [] } = {}) {
  const listeners = {};
  const kept = new Map();
  const names = new Set(older);
  const fetched = [];
  const cache = { put: async (request, response) => { kept.set(request.url, response); }, match: async request => kept.get(request.url) };
  const caches = {
    open: async name => { names.add(name); return cache; },
    match: async request => kept.get(request.url),
    keys: async () => [...names],
    delete: async name => names.delete(name),
  };
  const fetch = async request => {
    fetched.push(request.url);
    if (!online) throw new TypeError('Failed to fetch');
    return new Response(`body of ${request.url}`, { status: 200 });
  };
  const self = {
    location: { origin: SITE },
    addEventListener: (type, listener) => { listeners[type] = listener; },
    skipWaiting: async () => {},
    clients: { claim: async () => {} },
  };
  vm.runInNewContext(CODE, { self, caches, fetch, Response, URL, Promise });

  return {
    kept, names, fetched,
    /** What the worker answers for a request, or null when it leaves it to the browser. */
    async ask(url, method = 'GET') {
      let answer = null;
      listeners.fetch({ request: { url, method }, respondWith: promise => { answer = promise; } });
      return answer && (await answer);
    },
    async activate() {
      let waiting;
      listeners.activate({ waitUntil: promise => { waiting = promise; } });
      await waiting;
    },
  };
}

const PAGE = `${SITE}/learning/pages/my-downloads/MyDownloads.html`;

test('a page is read from the network and kept, so it opens later without a connection (SRS 13, A-39)', async () => {
  const online = worker();
  const answer = await online.ask(PAGE);
  assert.equal(await answer.text(), `body of ${PAGE}`);
  assert.ok(online.kept.has(PAGE));

  const offline = worker({ online: false });
  offline.kept.set(PAGE, new Response('kept page'));
  assert.equal(await (await offline.ask(PAGE)).text(), 'kept page');
});

test('offline, a page never opened says there is no connection', async () => {
  const answer = await worker({ online: false }).ask(PAGE);

  assert.equal(answer.status, 503);
  assert.match(await answer.text(), /no internet connection/);
});

test('API calls, changes and file links are left to the browser: they are never kept', async () => {
  const online = worker();

  assert.equal(await online.ask(`${SITE}/api/learning/history`), null);
  assert.equal(await online.ask(PAGE, 'POST'), null);
  assert.equal(await online.ask('https://files.example/papers/pap-1.pdf?signature=x'), null);
  assert.deepEqual(online.fetched, []);
});

test('the styles and fonts the pages load from their CDNs are kept too', async () => {
  const online = worker();

  await online.ask('https://cdn.tailwindcss.com/?plugins=forms,container-queries');
  await online.ask('https://fonts.gstatic.com/s/inter/v1/inter.woff2');

  assert.equal(online.kept.size, 2);
});

test('a newer worker deletes the pages kept by older ones', async () => {
  const online = worker({ older: ['ronsm-pages-v0'] });

  await online.activate();

  assert.ok(![...online.names].includes('ronsm-pages-v0'));
});
