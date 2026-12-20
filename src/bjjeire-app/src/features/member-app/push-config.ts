/** The public VAPID key from `/config.json`. The private key never reaches the browser. */
let publicKey = ''

export function pushPublicKey(): string {
  return publicKey
}

export function applyPushConfig(key: string): void {
  publicKey = key
}

export function resetPushConfig(): void {
  publicKey = ''
}

/**
 * The keys a phone posts. `PushSubscription.toJSON()` already emits unpadded
 * base64url, which is what the sender URL-decodes. Standard base64 (`btoa`)
 * puts `+` and `/` in a real key, and the push is then refused.
 */
export function subscriptionKeys(subscription: {
  toJSON: () => { keys?: Record<string, string> }
}): { p256dh: string; auth: string } | null {
  const keys = subscription.toJSON().keys
  const p256dh = keys?.p256dh
  const auth = keys?.auth
  if (!p256dh || !auth) {
    return null
  }
  return { p256dh, auth }
}

/** The browser's applicationServerKey is the URL-safe base64 public key, decoded. */
export function urlBase64ToBytes(value: string): Uint8Array<ArrayBuffer> {
  const padded = `${value}${'='.repeat((4 - (value.length % 4)) % 4)}`
  const base64 = padded.replace(/-/gu, '+').replace(/_/gu, '/')
  const raw = atob(base64)
  const buffer = new ArrayBuffer(raw.length)
  const bytes = new Uint8Array(buffer)
  for (let index = 0; index < raw.length; index += 1) {
    bytes[index] = raw.charCodeAt(index)
  }
  return bytes
}
