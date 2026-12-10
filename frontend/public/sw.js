/*
 * Service worker de AccessMap (PWA).
 * - Guarda la "carcasa" de la app para que abra sin conexión.
 * - Páginas: primero la red; sin conexión, la copia guardada de index.html.
 * - /assets/ (archivos con hash): primero la caché.
 * - Datos de la API (GET públicos): primero la red; sin conexión, la última respuesta guardada.
 * Las peticiones con token (Authorization) y las que no son GET nunca se guardan.
 * Funciona bajo cualquier ruta de publicación (p. ej. /accessmap/): todo es relativo a su scope.
 */
const VERSION = 'v1';
const SHELL_CACHE = `accessmap-shell-${VERSION}`;
const DATA_CACHE = `accessmap-data-${VERSION}`;
const SHELL = ['./', './index.html', './logo.svg', './icon-maskable.svg', './manifest.webmanifest'];

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(SHELL_CACHE).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => ![SHELL_CACHE, DATA_CACHE].includes(k)).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

async function networkFirst(request, cacheName, fallbackUrl) {
  const cache = await caches.open(cacheName);
  try {
    const response = await fetch(request);
    if (response.ok) cache.put(request, response.clone());
    return response;
  } catch (err) {
    const cached = await cache.match(request) || (fallbackUrl && await caches.match(fallbackUrl));
    if (cached) return cached;
    throw err;
  }
}

async function cacheFirst(request) {
  const cached = await caches.match(request);
  if (cached) return cached;
  const response = await fetch(request);
  if (response.ok) (await caches.open(SHELL_CACHE)).put(request, response.clone());
  return response;
}

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET' || request.headers.has('Authorization')) return;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return; // mosaicos del mapa y otros dominios: los maneja el navegador

  if (request.mode === 'navigate') {
    event.respondWith(networkFirst(request, SHELL_CACHE, new URL('./index.html', self.registration.scope).href));
  } else if (url.pathname.includes('/assets/')) {
    event.respondWith(cacheFirst(request));
  } else {
    event.respondWith(networkFirst(request, DATA_CACHE));
  }
});
