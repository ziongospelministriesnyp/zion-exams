"use strict";

importScripts("./firebase-config.js");

// Do not make Firebase CDN access a prerequisite for the PWA shell/offline mode.
// Firebase is loaded only after the Web app ID has been configured.
if (self.ZION_FIREBASE_CONFIG &&
    self.ZION_FIREBASE_CONFIG.appId &&
    !String(self.ZION_FIREBASE_CONFIG.appId).includes("PASTE_")) {
  try {
    importScripts("https://www.gstatic.com/firebasejs/10.14.1/firebase-app-compat.js");
    importScripts("https://www.gstatic.com/firebasejs/10.14.1/firebase-messaging-compat.js");
    firebase.initializeApp(self.ZION_FIREBASE_CONFIG);
    const messaging = firebase.messaging();
    messaging.onBackgroundMessage(payload => {
      const data = payload && payload.data ? payload.data : {};
      const title = data.title || "ZION EXAMS";
      const body = data.body || "You have a new announcement.";
      return self.registration.showNotification(title, {
        body: body,
        icon: new URL("icons/zion-mark.svg", self.registration.scope).href,
        badge: new URL("icons/zion-mark.svg", self.registration.scope).href,
        data: { url: new URL("./", self.registration.scope).href },
        tag: "zion-exams-announcement",
        renotify: true
      });
    });
  } catch (error) {
    console.warn("ZION Web Push could not initialize:", error);
  }
}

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
    event.respondWith((async () => {
      const cache = await caches.open(SHELL_CACHE);
      try {
        const response = await fetch(request);
        if (response && response.ok) cache.put(request, response.clone()).catch(() => {});
        return response;
      } catch (_) {
        return (await cache.match(request)) || (await cache.match(APP_URL)) ||
          new Response("ZION EXAMS is offline. Reconnect to the internet and reload.", {
            status: 503, headers: { "Content-Type": "text/plain; charset=utf-8" }
          });
      }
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

self.addEventListener("notificationclick", event => {
  event.notification.close();
  const target = event.notification.data && event.notification.data.url
    ? event.notification.data.url
    : APP_URL;
  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
    for (const client of windows) {
      if (client.url.startsWith(APP_URL) && "focus" in client) {
        await client.focus();
        return;
      }
    }
    if (self.clients.openWindow) await self.clients.openWindow(target);
  })());
});
