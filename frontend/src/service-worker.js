// The service worker (SRS 13, A-39): the pages, scripts and styles a student opened are kept in the browser, so My
// Downloads and the copies kept on the device open without a connection. Each is read from the network first, so an
// online student always gets the newest page. API calls, changes and signed file links are never kept.
// Tested in test/service-worker.test.js. A classic script, at the site's root so it serves every page.

const CACHE = 'ronsm-pages-v1';
const CDNS = ['https://cdn.tailwindcss.com', 'https://fonts.googleapis.com', 'https://fonts.gstatic.com'];

function kept(request) {
  if (request.method !== 'GET') return false;
  const url = new URL(request.url);
  if (url.origin === self.location.origin) return !url.pathname.startsWith('/api/');
  return CDNS.includes(url.origin);
}

async function networkFirst(request) {
  const cache = await caches.open(CACHE);
  try {
    const response = await fetch(request);
    // A script from a CDN loaded without CORS answers opaquely (status 0); it can still be kept.
    if (response.ok || response.type === 'opaque') await cache.put(request, response.clone());
    return response;
  } catch (error) {
    const found = await caches.match(request);
    if (found) return found;
    return new Response('There is no internet connection, and this page was not opened on this device before.', {
      status: 503, headers: { 'Content-Type': 'text/plain; charset=utf-8' },
    });
  }
}

self.addEventListener('install', () => self.skipWaiting());

self.addEventListener('activate', event => {
  event.waitUntil((async () => {
    const names = await caches.keys();
    await Promise.all(names.filter(name => name !== CACHE).map(name => caches.delete(name)));
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', event => {
  if (kept(event.request)) event.respondWith(networkFirst(event.request));
});
