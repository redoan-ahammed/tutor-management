/**
 * Tutor PWA — Service Worker v11
 *
 * index.html     → Network First + Offline Cache
 * api/save.php   → Offline Queue (IndexedDB) — duplicate merge করে
 * api/load.php   → Network Only
 * Fonts          → Stale-While-Revalidate
 * Icons/manifest → Cache First
 * Notifications  → SW-based daily alarm (app বন্ধ থাকলেও কাজ করে)
 */

const CACHE_VERSION   = 'tutor-v14';
const FONT_CACHE      = 'tutor-fonts-v2';
const OFFLINE_DB_NAME = 'tutor-offline-queue';
const NOTIF_DB_NAME   = 'tutor-notif-store';
const SYNC_TAG        = 'tutor-save-sync';
const NOTIF_SYNC_TAG  = 'tutor-notif-check';

const PRECACHE_ASSETS = [
  './index.html',
  './manifest.json',
  './icon-192.png',
  './icon-512.png',
];

const NEVER_CACHE_GET = [
  /api\/load\.php/i,
  /\/data\/.*\.json/i,
  /[?&]_=\d+/,
  /[?&]since=\d+/,
  /[?&]keyTs=/,
];

const FONT_DOMAINS = ['fonts.googleapis.com', 'fonts.gstatic.com'];

// index.html সবসময় এই ONE canonical URL-এ cache হবে ও match হবে।
// bug fix: আগে request URL অনুযায়ী আলাদা key তে (যেমন "/" আর "/index.html")
// cache হচ্ছিল, ফলে offline fallback সবসময় install-time-এর পুরনো কপি খুঁজে
// পেত, রানটাইমে আপডেট হওয়া latest কপি না।
function canonicalHTMLRequest() {
  return new Request(new URL('./index.html', self.registration.scope).href, { cache: 'no-store' });
}

// ============================================================
// IndexedDB helpers
// ============================================================
function openQueueDB() {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(OFFLINE_DB_NAME, 1);
    req.onupgradeneeded = e => {
      const db = e.target.result;
      if (!db.objectStoreNames.contains('queue')) {
        db.createObjectStore('queue', { keyPath: 'id', autoIncrement: true });
      }
    };
    req.onsuccess = e => resolve(e.target.result);
    req.onerror   = e => reject(e.target.error);
  });
}

function dbGetAll(db) {
  return new Promise((resolve, reject) => {
    const tx  = db.transaction('queue', 'readonly');
    const req = tx.objectStore('queue').getAll();
    req.onsuccess = e => resolve(e.target.result || []);
    req.onerror   = e => reject(e.target.error);
  });
}

function dbClear(db) {
  return new Promise((resolve, reject) => {
    const tx  = db.transaction('queue', 'readwrite');
    const req = tx.objectStore('queue').clear();
    req.onsuccess = () => resolve();
    req.onerror   = e => reject(e.target.error);
  });
}

function dbPut(db, item) {
  return new Promise((resolve, reject) => {
    const tx    = db.transaction('queue', 'readwrite');
    const store = tx.objectStore('queue');
    // পুরনো সব মুছে শুধু latest রাখো (single device — merge করো)
    store.clear();
    const req = store.add(item);
    req.onsuccess = () => resolve();
    req.onerror   = e => reject(e.target.error);
  });
}

// ============================================================
// Notification DB helpers — settings ও last-sent track করি
// ============================================================
function openNotifDB() {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(NOTIF_DB_NAME, 1);
    req.onupgradeneeded = e => {
      const db = e.target.result;
      if (!db.objectStoreNames.contains('settings')) {
        db.createObjectStore('settings', { keyPath: 'key' });
      }
    };
    req.onsuccess = e => resolve(e.target.result);
    req.onerror   = e => reject(e.target.error);
  });
}

async function notifDbGet(key) {
  try {
    const db = await openNotifDB();
    return new Promise((resolve) => {
      const req = db.transaction('settings','readonly').objectStore('settings').get(key);
      req.onsuccess = e => { db.close(); resolve(e.target.result ? e.target.result.value : null); };
      req.onerror   = () => { db.close(); resolve(null); };
    });
  } catch(_) { return null; }
}

async function notifDbSet(key, value) {
  try {
    const db = await openNotifDB();
    return new Promise((resolve) => {
      const req = db.transaction('settings','readwrite').objectStore('settings').put({ key, value });
      req.onsuccess = () => { db.close(); resolve(); };
      req.onerror   = () => { db.close(); resolve(); };
    });
  } catch(_) {}
}

// SW থেকে notification পাঠাই (app বন্ধ থাকলেও কাজ করে)
async function swSendNotification(title, body, tag) {
  try {
    const perm = await self.registration.pushManager ? null : null; // push নেই
    await self.registration.showNotification(title, {
      body,
      icon: './icon-192.png',
      badge: './icon-192.png',
      tag: tag || 'tutor-daily',
      requireInteraction: false,
    });
  } catch(e) {
    console.warn('[SW Notif]', e);
  }
}

// Bangladesh time helper (UTC+6)
function getBDHour() {
  const d = new Date();
  const utc = d.getTime() + d.getTimezoneOffset() * 60000;
  const bd = new Date(utc + 6 * 3600000);
  return { h: bd.getHours(), m: bd.getMinutes(), dayStr: bd.toISOString().slice(0, 10) };
}

// Notification check — প্রতিটা periodicSync বা manual trigger এ
async function checkAndSendNotifications() {
  try {
    const cfg = await notifDbGet('config');
    if (!cfg || !cfg.enabled) return;

    const { h, m, dayStr } = getBDHour();
    const nowMin = h * 60 + m;

    // সকালের নোটিফিকেশন
    if (cfg.morning !== false) {
      const [mh, mm] = (cfg.morningTime || '08:00').split(':').map(Number);
      const target = mh * 60 + mm;
      const lastM  = await notifDbGet('lastMorning');
      if (Math.abs(nowMin - target) <= 15 && lastM !== dayStr) {
        const slots = cfg.todaySlots || [];
        const body  = slots.length === 0
          ? 'আজকে কোনো ক্লাস নির্ধারিত নেই।'
          : slots.map(s => `• ${s.name}${s.subject ? ' — ' + s.subject : ''}${s.time ? ' (' + s.time + ')' : ''}`).join('\n');
        await swSendNotification('📚 আজকের ক্লাস রুটিন', body, 'tutor-morning');
        await notifDbSet('lastMorning', dayStr);
      }
    }

    // সন্ধ্যার নোটিফিকেশন
    if (cfg.evening !== false) {
      const [eh, em] = (cfg.eveningTime || '22:00').split(':').map(Number);
      const etarget  = eh * 60 + em;
      const lastE    = await notifDbGet('lastEvening');
      if (Math.abs(nowMin - etarget) <= 15 && lastE !== dayStr) {
        await swSendNotification('✅ হাজিরা ইনপুট রিমাইন্ডার', 'আজকের হাজিরা এখনো ইনপুট করা হয়নি। এখনই ইনপুট করুন।', 'tutor-evening');
        await notifDbSet('lastEvening', dayStr);
      }
    }
  } catch(e) {
    console.warn('[SW] notif check error:', e);
  }
}

// ============================================================
// INSTALL
// ============================================================
self.addEventListener('install', event => {
  event.waitUntil(
    caches.open(CACHE_VERSION)
      .then(cache => cache.addAll(PRECACHE_ASSETS))
      .then(() => self.skipWaiting())
  );
});

// ============================================================
// ACTIVATE
// ============================================================
self.addEventListener('activate', event => {
  event.waitUntil(
    caches.keys()
      .then(keys => Promise.all(
        keys.filter(k => k !== CACHE_VERSION && k !== FONT_CACHE)
            .map(k => caches.delete(k))
      ))
      .then(() => self.clients.claim())
  );
});

// ============================================================
// FETCH
// ============================================================
self.addEventListener('fetch', event => {
  const req = event.request;
  const url = new URL(req.url);

  // POST to api/save.php — offline queue handle
  if (req.method === 'POST' && /api\/save\.php/i.test(req.url)) {
    event.respondWith(handleSaveRequest(req));
    return;
  }

  // Non-GET — pass through
  if (req.method !== 'GET') return;

  // API GET — Network Only
  if (NEVER_CACHE_GET.some(p => p.test(req.url))) {
    event.respondWith(networkOnly(req));
    return;
  }

  // Google Fonts — Stale While Revalidate
  if (FONT_DOMAINS.some(d => url.hostname === d)) {
    event.respondWith(staleWhileRevalidate(req, FONT_CACHE));
    return;
  }

  // index.html — Network First, offline এ cache
  if (url.pathname === '/' || url.pathname.endsWith('/') ||
      url.pathname.endsWith('index.html')) {
    event.respondWith(networkFirstHTML(req));
    return;
  }

  // Same origin (icons, manifest) — Cache First
  if (url.origin === self.location.origin) {
    event.respondWith(cacheFirst(req));
    return;
  }

  event.respondWith(networkFirst(req));
});

// ============================================================
// Save handler — online: direct, offline: queue
// ============================================================
async function handleSaveRequest(req) {
  const body = await req.text();
  const saveUrl = req.url;
  const headers = { 'Content-Type': 'application/json; charset=utf-8' };

  // Actual network check (navigator.onLine SW context এ reliable না)
  let online = false;
  try {
    const probe = await Promise.race([
      fetch(saveUrl, { method: 'POST', headers, body, cache: 'no-store' }),
      new Promise((_, rej) => setTimeout(() => rej(new Error('timeout')), 5000)),
    ]);
    if (probe.ok) {
      // Online — queue clear করো (পুরনো pending থাকলে)
      try {
        const db = await openQueueDB();
        const items = await dbGetAll(db);
        if (items.length > 0) await dbClear(db);
        db.close();
      } catch(_) {}
      broadcastToClients({ type: 'SYNC_COMPLETE' });
      return probe;
    }
    online = true; // server error কিন্তু net আছে
    throw new Error('HTTP ' + probe.status);
  } catch(e) {
    if (online) {
      // Server error — সাধারণ error response
      return new Response(
        JSON.stringify({ success: false, error: e.message }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );
    }
    // Network error / timeout — queue করো
    await enqueuePayload(saveUrl, body);
    try { await self.registration.sync.register(SYNC_TAG); } catch(_) {}
    broadcastToClients({ type: 'SAVE_QUEUED' });
    return new Response(
      JSON.stringify({ success: true, offline: true, queued: true }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  }
}

// ============================================================
// Queue — latest payload মাত্র একটাই রাখো (merge করো)
// Single device তাই intermediate saves দরকার নেই
// ============================================================
async function enqueuePayload(url, body) {
  try {
    // নতুন payload পুরনোর সাথে merge করো
    const db = await openQueueDB();
    const existing = await dbGetAll(db);

    let mergedBody = body;
    if (existing.length > 0) {
      try {
        const oldData = JSON.parse(existing[0].body);
        const newData = JSON.parse(body);
        // নতুন data-তে যা আছে তা রাখো, বাকি পুরনো থেকে নাও
        const merged = Object.assign({}, oldData, newData);
        // _keyTs merge — প্রতিটা key এর সর্বোচ্চ timestamp রাখো
        const oldKts = oldData._keyTs || {};
        const newKts = newData._keyTs || {};
        const mergedKts = {};
        const allKeys = new Set([...Object.keys(oldKts), ...Object.keys(newKts)]);
        allKeys.forEach(k => {
          mergedKts[k] = Math.max(oldKts[k] || 0, newKts[k] || 0);
        });
        merged._keyTs = mergedKts;
        merged._updatedAt = Math.max(oldData._updatedAt || 0, newData._updatedAt || 0);
        mergedBody = JSON.stringify(merged);
      } catch(_) {
        mergedBody = body; // merge fail হলে latest রাখো
      }
    }

    await dbPut(db, { ts: Date.now(), url, body: mergedBody });
    db.close();
  } catch(e) {
    console.warn('[SW] enqueue failed:', e);
  }
}

// ============================================================
// Background Sync
// ============================================================
self.addEventListener('sync', event => {
  if (event.tag === SYNC_TAG) {
    event.waitUntil(flushQueue());
  }
  if (event.tag === NOTIF_SYNC_TAG) {
    event.waitUntil(checkAndSendNotifications());
  }
});

async function flushQueue() {
  try {
    const db    = await openQueueDB();
    const items = await dbGetAll(db);
    if (items.length === 0) { db.close(); return; }

    const item = items[0]; // সবসময় একটাই থাকে (merged)
    try {
      const res = await fetch(item.url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json; charset=utf-8' },
        body: item.body,
        cache: 'no-store',
      });
      if (res.ok) {
        await dbClear(db);
        db.close();
        broadcastToClients({ type: 'SYNC_COMPLETE' });
      } else {
        db.close();
        try { await self.registration.sync.register(SYNC_TAG); } catch(_) {}
      }
    } catch(e) {
      db.close();
      try { await self.registration.sync.register(SYNC_TAG); } catch(_) {}
    }
  } catch(e) {
    console.warn('[SW] flushQueue error:', e);
  }
}

// ============================================================
// Broadcast to clients
// ============================================================
function broadcastToClients(msg) {
  self.clients.matchAll({ type: 'window' }).then(clients => {
    clients.forEach(c => c.postMessage(msg));
  });
}

// ============================================================
// Fetch Strategies
// ============================================================

async function networkOnly(req) {
  try {
    return await fetch(new Request(req, { cache: 'no-store' }));
  } catch {
    return new Response(
      JSON.stringify({ success: false, error: 'offline' }),
      { status: 503, headers: { 'Content-Type': 'application/json' } }
    );
  }
}

async function networkFirstHTML(req) {
  const canonical = canonicalHTMLRequest();
  try {
    const fresh = await fetch(new Request(req, { cache: 'no-cache' }));
    if (fresh.ok) {
      const cache = await caches.open(CACHE_VERSION);
      // req যেই URL-ই হোক ("/", "/index.html", ইত্যাদি) — সবসময় একই
      // canonical key-তে latest ভার্সন সেভ করো, যাতে offline fallback
      // সবসময় সবচেয়ে নতুন কপি পায়।
      cache.put(canonical, fresh.clone());
    }
    return fresh;
  } catch {
    const cached = await caches.match(canonical) || await caches.match(req);
    return cached || new Response('অফলাইন — Cache নেই', { status: 503 });
  }
}

async function cacheFirst(req) {
  const cached = await caches.match(req);
  if (cached) return cached;
  try {
    const fresh = await fetch(req);
    if (fresh.ok) {
      const cache = await caches.open(CACHE_VERSION);
      cache.put(req, fresh.clone());
    }
    return fresh;
  } catch {
    return await caches.match(canonicalHTMLRequest()) || new Response('Offline', { status: 503 });
  }
}

async function networkFirst(req) {
  try {
    const fresh = await fetch(req);
    if (fresh.ok) {
      const cache = await caches.open(CACHE_VERSION);
      cache.put(req, fresh.clone());
    }
    return fresh;
  } catch {
    return await caches.match(req) || await caches.match(canonicalHTMLRequest());
  }
}

async function staleWhileRevalidate(req, cacheName) {
  const cache  = await caches.open(cacheName);
  const cached = await cache.match(req);
  const revalidate = fetch(req).then(fresh => {
    if (fresh.ok) cache.put(req, fresh.clone());
    return fresh;
  }).catch(() => null);
  return cached || await revalidate;
}

// ============================================================
// Messages
// ============================================================
self.addEventListener('message', event => {
  if (event.data === 'SKIP_WAITING') { self.skipWaiting(); return; }
  if (event.data === 'GET_VERSION' && event.ports[0]) {
    event.ports[0].postMessage({ version: CACHE_VERSION });
    return;
  }
  if (event.data === 'FLUSH_QUEUE') { flushQueue(); return; }
  if (event.data === 'GET_QUEUE_COUNT' && event.ports[0]) {
    openQueueDB()
      .then(db => dbGetAll(db).then(items => { db.close(); return items.length; }))
      .then(count => event.ports[0].postMessage({ count }))
      .catch(() => event.ports[0].postMessage({ count: 0 }));
  }
  // Notification config সেভ করো (app থেকে পাঠানো)
  if (event.data && event.data.type === 'SET_NOTIF_CONFIG') {
    notifDbSet('config', event.data.config);
    // পরবর্তী sync এ চেক করবে; এখনই একবার চেক করি (app খোলা থাকলে)
    checkAndSendNotifications();
    return;
  }
  // Test notification এখনই পাঠাও
  if (event.data && event.data.type === 'TEST_NOTIF') {
    const cfg = event.data.config || {};
    const slots = cfg.todaySlots || [];
    const body = slots.length === 0
      ? 'আজকে কোনো ক্লাস নির্ধারিত নেই।'
      : slots.map(s => `• ${s.name}${s.subject ? ' — ' + s.subject : ''}`).join('\n');
    swSendNotification('📚 আজকের ক্লাস (পরীক্ষা)', body, 'tutor-test');
    setTimeout(() => swSendNotification('✅ হাজিরা রিমাইন্ডার (পরীক্ষা)', 'আজকের হাজিরা ইনপুট করুন।', 'tutor-test2'), 3000);
    return;
  }
  // Manual notification check (app থেকে trigger)
  if (event.data === 'CHECK_NOTIF') {
    checkAndSendNotifications();
    return;
  }
});

// ============================================================
// Notification click — অ্যাপ খুলে দাও
// ============================================================
self.addEventListener('notificationclick', event => {
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(clients => {
      if (clients.length > 0) {
        clients[0].focus();
      } else {
        self.clients.openWindow('./');
      }
    })
  );
});

// ============================================================
// Periodic Sync (Chrome Android PWA এ কাজ করে)
// ============================================================
self.addEventListener('periodicsync', event => {
  if (event.tag === 'tutor-notif-periodic') {
    event.waitUntil(checkAndSendNotifications());
  }
});
