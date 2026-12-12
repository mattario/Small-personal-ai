export function now(): string {
  return new Date().toISOString()
}

export function id(): string {
  return globalThis.crypto?.randomUUID?.() ??
    `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}`
}
