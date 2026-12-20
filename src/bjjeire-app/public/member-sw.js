/* Members' app shell (spec 010 slice S8). Hand-rolled: it does not share the kiosk cache.
 * Paths stay in step with features/member-app/sw-policy.ts.
 * Reads ask the network first and keep a copy only for when the phone is offline.
 * The cache name is versioned so activate drops a previous shell. */
const SHELL = [
  '/',
  '/m',
  '/m/timetable',
  '/m/bookings',
  '/m/membership',
  '/m/progress',
  '/m/settings',
  '/manifest.webmanifest',
]
const MEMBER_READS = [
  '/api/v1/timetable',
  '/api/v1/me/booking',
  '/api/v1/me/membership',
  '/api/v1/me/progress',
]
const CACHE = 'member-app-shell-v2'

self.addEventListener('install', event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL)))
  self.skipWaiting()
})

self.addEventListener('activate', event => {
  event.waitUntil(
    caches
      .keys()
      .then(names =>
        Promise.all(
          names
            .filter(name => name.startsWith('member-app-') && name !== CACHE)
            .map(name => caches.delete(name))
        )
      )
      .then(() => self.clients.claim())
  )
})

function refusesCache(pathname) {
  return pathname.includes('/admin')
}

function isMemberRead(pathname) {
  return MEMBER_READS.some(
    prefix => pathname === prefix || pathname.startsWith(`${prefix}/`)
  )
}

self.addEventListener('fetch', event => {
  const request = event.request
  if (request.method !== 'GET') {
    return
  }
  const { pathname } = new URL(request.url)
  if (refusesCache(pathname)) {
    return
  }
  if (isMemberRead(pathname)) {
    event.respondWith(networkThenCache(request))
    return
  }
  if (SHELL.includes(pathname)) {
    event.respondWith(networkThenCache(request))
  }
})

async function networkThenCache(request) {
  const cache = await caches.open(CACHE)
  try {
    const response = await fetch(request)
    if (response.ok) {
      await cache.put(request, response.clone())
    }
    return response
  } catch (failure) {
    const cached = await cache.match(request)
    if (cached) {
      return cached
    }
    throw failure
  }
}

self.addEventListener('push', event => {
  const payload = { title: 'Notice', body: '' }
  if (event.data) {
    try {
      const parsed = event.data.json()
      if (typeof parsed.title === 'string') {
        payload.title = parsed.title
      }
      if (typeof parsed.body === 'string') {
        payload.body = parsed.body
      }
    } catch {
      /* A push that is not JSON still shows the plain notice. */
    }
  }
  event.waitUntil(
    self.registration.showNotification(payload.title, { body: payload.body })
  )
})

self.addEventListener('notificationclick', event => {
  event.notification.close()
  event.waitUntil(self.clients.openWindow('/m'))
})
