const CACHE_PREFIX = `bani-for-all:${self.registration.scope}:`;
const CACHE = CACHE_PREFIX + '__BANI_BUILD_VERSION__';
const shell = [
  './', './app.js', './corpus.js', './search-worker.js', './style.css',
  './manifest.webmanifest', './assets/icon.svg', './assets/icon-192.png',
  './assets/icon-512.png', './assets/apple-touch-icon.png', './assets/gurmukhi.ttf',
  './assets/bead_tick.wav', './assets/bead_tick_high.wav', './data/catalog.json',
  './data/shabados.lock.json', './LICENSE', './NOTICE.md',
  './licenses/MIT-ShabadOS-database.txt', './licenses/MIT-ShabadOS-gurmukhi.txt',
  './licenses/OFL-NotoSansGurmukhi.txt',
];

self.addEventListener('install', event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(shell)));
});

self.addEventListener('activate', event => {
  event.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(keys.filter(key => key.startsWith(CACHE_PREFIX) && key !== CACHE)
      .map(key => caches.delete(key)));
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', event => {
  const { request } = event;
  const url = new URL(request.url);
  if (request.method !== 'GET' || !url.href.startsWith(self.registration.scope)) return;
  event.respondWith((async () => {
    const cache = await caches.open(CACHE);
    if (request.mode === 'navigate' && (url.pathname === new URL(self.registration.scope).pathname ||
        url.pathname === new URL('index.html', self.registration.scope).pathname)) {
      return (await cache.match('./')) || fetch(request);
    }
    const data = url.pathname.endsWith('.json') && url.pathname.includes('/data/');
    const saved = await cache.match(request);
    if (saved) return saved;
    const response = await fetch(request);
    if (data && response.ok) {
      try { await cache.put(request, response.clone()); } catch { /* Reading still works with a full cache. */ }
    }
    return response;
  })());
});
