"use strict";
const CACHE_PREFIX = "zion-exams-";
const SHELL_CACHE = CACHE_PREFIX + "shell-v15";
const SCOPE_URL = self.registration.scope;
const APP_URL = new URL("./", SCOPE_URL).href;
const ICON_URL = new URL("icons/zion-mark.svg", SCOPE_URL).href;

self.addEventListener("install", event => {
  event.waitUntil((async () => {
    const cache = await caches.open(SHELL_CACHE);
    await cache.addAll([APP_URL, ICON_URL]);
  })());
});

self.addEventListener("activate", event => {
  event.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(keys.filter(key => key.startsWith(CACHE_PREFIX) && key !== SHELL_CACHE).map(key => caches.delete(key)));
    await self.clients.claim();
  })());
});

self.addEventListener("message", event => {
  if (event.data && event.data.type === "SKIP_WAITING") self.skipWaiting();
});

self.addEventListener("fetch", event => {
  const request = event.request;
  if (request.method !== "GET") return;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin || url.search) return;

  if (request.mode === "navigate") {
    // Stale-while-revalidate: return the cached app shell immediately, while
    // refreshing the cached HTML in the background for the next visit.
    const update = (async () => {
      try {
        const response = await fetch(request);
        if (response && response.ok) {
          const cache = await caches.open(SHELL_CACHE);
          await cache.put(request, response.clone());
          if (request.url !== APP_URL) await cache.put(APP_URL, response.clone());
        }
        return response && response.ok ? response : null;
      } catch (_) { return null; }
    })();
    event.waitUntil(update.then(() => undefined));
    event.respondWith((async () => {
      const cache = await caches.open(SHELL_CACHE);
      const cached = (await cache.match(request)) || (await cache.match(APP_URL));
      if (cached) return cached;
      return (await update) || new Response("ZION EXAMS is offline. Reconnect to the internet and reload.", {
        status: 503, headers: { "Content-Type": "text/plain; charset=utf-8" }
      });
    })());
    return;
  }

  if (url.href === ICON_URL) {
    event.respondWith((async () => {
      const cache = await caches.open(SHELL_CACHE);
      return (await cache.match(request)) || fetch(request);
    })());
  }
});
