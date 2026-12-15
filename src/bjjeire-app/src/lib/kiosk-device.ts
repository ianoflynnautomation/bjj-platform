/**
 * The paired tablet's token and the check-ins it keeps while offline (spec 010, #9223).
 * The token stays in this IndexedDB database, never in localStorage.
 */

const DB_NAME = 'bjjeire-kiosk'
const DB_VERSION = 1
const DEVICE = 'device'
const QUEUE = 'queue'
const RULES = 'rules'
const TOKEN_KEY = 'token'
const RULES_KEY = 'today'

export interface QueuedCheckIn {
  opId: string
  code: string
  sessionId?: string
  at: string
}

let memoryToken: string | null = null

/** The tablet token, from memory after the first read. Null when this browser is not paired. */
export async function getKioskToken(): Promise<string | null> {
  if (memoryToken !== null) {
    return memoryToken
  }
  const stored = await read<string>(DEVICE, TOKEN_KEY)
  memoryToken = stored ?? null
  return memoryToken
}

/** Remembers a device token for this browser. Tests call this before rendering the kiosk. */
export async function saveDeviceToken(token: string): Promise<void> {
  memoryToken = token
  await write(DEVICE, TOKEN_KEY, token)
}

/** Drops the in-memory token and the database. Tests call this between runs. */
export async function resetKioskDevice(): Promise<void> {
  memoryToken = null
  await new Promise<void>((resolve, reject) => {
    const request = indexedDB.deleteDatabase(DB_NAME)
    request.onsuccess = (): void => resolve()
    request.onerror = (): void => reject(rejection(request.error))
    request.onblocked = (): void => resolve()
  })
}

export async function enqueueCheckIn(item: QueuedCheckIn): Promise<void> {
  await write(QUEUE, item.opId, item)
}

export async function readQueue(): Promise<QueuedCheckIn[]> {
  const db = await openDb()
  try {
    const tx = db.transaction(QUEUE, 'readonly')
    const done = transactionDone(tx)
    const rows = await requestToPromise(
      tx.objectStore(QUEUE).getAll() as IDBRequest<QueuedCheckIn[]>
    )
    await done
    return rows
  } finally {
    db.close()
  }
}

export async function removeQueued(opIds: string[]): Promise<void> {
  if (opIds.length === 0) {
    return
  }
  const db = await openDb()
  try {
    const tx = db.transaction(QUEUE, 'readwrite')
    const done = transactionDone(tx)
    const store = tx.objectStore(QUEUE)
    for (const opId of opIds) {
      store.delete(opId)
    }
    await done
  } finally {
    db.close()
  }
}

export async function saveKioskRules(rules: unknown): Promise<void> {
  await write(RULES, RULES_KEY, rules)
}

export async function loadKioskRules(): Promise<unknown> {
  const stored = await read<unknown>(RULES, RULES_KEY)
  return stored ?? null
}

/** A client attempt id. Time-ordered, so a retried sync stays idempotent. */
export function newOpId(): string {
  const bytes = new Uint8Array(16)
  crypto.getRandomValues(bytes)
  const ms = BigInt(Date.now())
  bytes[0] = Number((ms >> 40n) & 0xffn)
  bytes[1] = Number((ms >> 32n) & 0xffn)
  bytes[2] = Number((ms >> 24n) & 0xffn)
  bytes[3] = Number((ms >> 16n) & 0xffn)
  bytes[4] = Number((ms >> 8n) & 0xffn)
  bytes[5] = Number(ms & 0xffn)
  bytes[6] = (bytes[6] & 0x0f) | 0x70
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  const hex = [...bytes]
    .map(byte => byte.toString(16).padStart(2, '0'))
    .join('')
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`
}

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, DB_VERSION)
    request.onupgradeneeded = (): void => {
      const db = request.result
      if (!db.objectStoreNames.contains(DEVICE)) {
        db.createObjectStore(DEVICE)
      }
      if (!db.objectStoreNames.contains(QUEUE)) {
        db.createObjectStore(QUEUE)
      }
      if (!db.objectStoreNames.contains(RULES)) {
        db.createObjectStore(RULES)
      }
    }
    request.onsuccess = (): void => resolve(request.result)
    request.onerror = (): void => reject(rejection(request.error))
  })
}

async function read<T>(storeName: string, key: string): Promise<T | undefined> {
  const db = await openDb()
  try {
    const tx = db.transaction(storeName, 'readonly')
    const done = transactionDone(tx)
    const value = await requestToPromise(
      tx.objectStore(storeName).get(key) as IDBRequest<T | undefined>
    )
    await done
    return value
  } finally {
    db.close()
  }
}

async function write(
  storeName: string,
  key: string,
  value: unknown
): Promise<void> {
  const db = await openDb()
  try {
    const tx = db.transaction(storeName, 'readwrite')
    const done = transactionDone(tx)
    tx.objectStore(storeName).put(value, key)
    await done
  } finally {
    db.close()
  }
}

function transactionDone(tx: IDBTransaction): Promise<void> {
  return new Promise((resolve, reject) => {
    tx.oncomplete = (): void => resolve()
    tx.onerror = (): void => reject(rejection(tx.error))
    tx.onabort = (): void => reject(rejection(tx.error))
  })
}

function requestToPromise<T>(request: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    request.onsuccess = (): void => resolve(request.result)
    request.onerror = (): void => reject(rejection(request.error))
  })
}

function rejection(cause: DOMException | null): Error {
  return cause instanceof Error ? cause : new Error('The tablet store failed')
}
