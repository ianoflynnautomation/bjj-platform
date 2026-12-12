// Passkeys through the browser (spec 007 FR-003). The API sends WebAuthn options
// in their JSON form and takes the credential back in that form; these convert
// between that and `navigator.credentials`, base64url on the wire.

type Json = Record<string, unknown>

function fromBase64Url(value: string): ArrayBuffer {
  const base64 = value.replaceAll('-', '+').replaceAll('_', '/')
  const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4)
  const binary = atob(padded)
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) {
    bytes[index] = binary.codePointAt(index) ?? 0
  }
  return bytes.buffer
}

function toBase64Url(buffer: ArrayBuffer | null | undefined): string | null {
  if (!buffer) {
    return null
  }
  let binary = ''
  for (const byte of new Uint8Array(buffer)) {
    binary += String.fromCodePoint(byte)
  }
  return btoa(binary)
    .replaceAll('+', '-')
    .replaceAll('/', '_')
    .replace(/=+$/u, '')
}

function descriptors(value: unknown): PublicKeyCredentialDescriptor[] {
  if (!Array.isArray(value)) {
    return []
  }
  return value.map((descriptor: Json) => ({
    type: 'public-key',
    id: fromBase64Url(String(descriptor.id)),
    ...(Array.isArray(descriptor.transports)
      ? { transports: descriptor.transports as AuthenticatorTransport[] }
      : {}),
  }))
}

/** Whether this browser can use passkeys at all. */
export function passkeysSupported(): boolean {
  return (
    typeof globalThis.PublicKeyCredential === 'function' &&
    typeof navigator.credentials?.create === 'function'
  )
}

/** Creates a passkey from registration options, and returns the credential in its JSON form. */
export async function createPasskey(options: Json): Promise<Json> {
  const user = options.user as Json
  const credential = (await navigator.credentials.create({
    publicKey: {
      ...(options as unknown as PublicKeyCredentialCreationOptions),
      challenge: fromBase64Url(String(options.challenge)),
      user: {
        id: fromBase64Url(String(user.id)),
        name: String(user.name),
        displayName: String(user.displayName),
      },
      excludeCredentials: descriptors(options.excludeCredentials),
    },
  })) as PublicKeyCredential | null
  if (credential === null) {
    throw new Error('No passkey was created')
  }
  const response = credential.response as AuthenticatorAttestationResponse
  return {
    id: credential.id,
    rawId: toBase64Url(credential.rawId),
    type: credential.type,
    authenticatorAttachment: credential.authenticatorAttachment ?? undefined,
    clientExtensionResults: credential.getClientExtensionResults(),
    response: {
      clientDataJSON: toBase64Url(response.clientDataJSON),
      attestationObject: toBase64Url(response.attestationObject),
      transports:
        typeof response.getTransports === 'function'
          ? response.getTransports()
          : [],
    },
  }
}

/** Signs in with a passkey this device holds, and returns the assertion in its JSON form. */
export async function getPasskey(options: Json): Promise<Json> {
  const credential = (await navigator.credentials.get({
    publicKey: {
      ...(options as unknown as PublicKeyCredentialRequestOptions),
      challenge: fromBase64Url(String(options.challenge)),
      allowCredentials: descriptors(options.allowCredentials),
    },
  })) as PublicKeyCredential | null
  if (credential === null) {
    throw new Error('No passkey was chosen')
  }
  const response = credential.response as AuthenticatorAssertionResponse
  return {
    id: credential.id,
    rawId: toBase64Url(credential.rawId),
    type: credential.type,
    authenticatorAttachment: credential.authenticatorAttachment ?? undefined,
    clientExtensionResults: credential.getClientExtensionResults(),
    response: {
      clientDataJSON: toBase64Url(response.clientDataJSON),
      authenticatorData: toBase64Url(response.authenticatorData),
      signature: toBase64Url(response.signature),
      userHandle: toBase64Url(response.userHandle),
    },
  }
}
