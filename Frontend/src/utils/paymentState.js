export const PAYMENT_STATES = [
  'PENDING',
  'PROCESSING',
  'SUCCESS',
  'FAILED',
  'AUTHORIZED',
  'CAPTURED',
  'REFUNDED',
  'PARTIALLY_REFUNDED',
]

export const PENDING_CHECKOUT_STORAGE_KEY = 'cineflick.pendingCheckout'

export function generateIdempotencyKey(prefix = 'cf') {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `${prefix}_${crypto.randomUUID()}`
  }
  const rand = Math.random().toString(36).slice(2, 10)
  return `${prefix}_${Date.now()}_${rand}`
}

export function resolveUiPaymentState(res) {
  if (!res) return 'PENDING'
  const raw = String(res.status || '').toUpperCase()
  if (raw === 'REFUNDED') return 'REFUNDED'
  if (raw === 'PARTIALLY_REFUNDED') return 'PARTIALLY_REFUNDED'
  if (raw === 'FAILED') return 'FAILED'
  if (raw === 'AUTHORIZED') return 'AUTHORIZED'
  if (raw === 'PROCESSING') return 'PROCESSING'
  if (raw === 'CAPTURED') {
    // Only mark SUCCESS when backend verifies payment AND confirms active entitlement
    return res.verified && res.entitlementActive ? 'SUCCESS' : 'CAPTURED'
  }
  if (raw === 'SUCCESS') {
    return res.verified && res.entitlementActive ? 'SUCCESS' : 'PENDING'
  }
  return 'PENDING'
}

export function formatPaymentStateLabel(state) {
  const up = String(state || 'PENDING').toUpperCase()
  switch (up) {
    case 'SUCCESS':
      return 'SUCCESS · CAPTURED'
    case 'CAPTURED':
      return 'CAPTURED'
    case 'AUTHORIZED':
      return 'AUTHORIZED (AWAITING CAPTURE)'
    case 'PROCESSING':
      return 'PROCESSING'
    case 'PARTIALLY_REFUNDED':
      return 'PARTIALLY_REFUNDED'
    case 'REFUNDED':
      return 'REFUNDED'
    case 'FAILED':
      return 'FAILED'
    default:
      return 'PENDING'
  }
}

export function paymentStateBadgeClass(state) {
  const up = String(state || '').toUpperCase()
  if (up === 'SUCCESS' || up === 'CAPTURED' || up === 'ACTIVE' || up === 'PAID' || up === 'RENEWED' || up === 'UPGRADED' || up === 'PROCESSED') {
    return 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
  }
  if (up === 'PROCESSING' || up === 'PENDING' || up === 'AUTHORIZED' || up === 'CREATED' || up === 'PAST_DUE') {
    return 'bg-amber-500/20 text-amber-300 border-amber-500/30'
  }
  if (up === 'PARTIALLY_REFUNDED' || up === 'REFUNDED' || up === 'CANCELLED' || up === 'DOWNGRADED' || up === 'COMPLETED') {
    return 'bg-slate-500/20 text-slate-300 border-slate-500/30'
  }
  return 'bg-red-500/20 text-red-300 border-red-500/30'
}

export function shouldShowPremiumAccess(entitlement) {
  return Boolean(entitlement && entitlement.entitled === true)
}

function getSafeStorage(storageOverride) {
  if (storageOverride) return storageOverride
  if (typeof window !== 'undefined' && window.sessionStorage) {
    return window.sessionStorage
  }
  return null
}

export function savePendingCheckout(entry, storageOverride) {
  const storage = getSafeStorage(storageOverride)
  if (!storage || !entry?.transactionId) return
  try {
    storage.setItem(PENDING_CHECKOUT_STORAGE_KEY, JSON.stringify({
      ...entry,
      savedAt: entry.savedAt || Date.now(),
    }))
  } catch {
    // Ignore storage quota errors
  }
}

export function loadPendingCheckout(storageOverride) {
  const storage = getSafeStorage(storageOverride)
  if (!storage) return null
  try {
    const raw = storage.getItem(PENDING_CHECKOUT_STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (!parsed || !parsed.transactionId) return null
    // Expire client recovery pointer after 24h
    if (parsed.savedAt && Date.now() - Number(parsed.savedAt) > 24 * 60 * 60 * 1000) {
      storage.removeItem(PENDING_CHECKOUT_STORAGE_KEY)
      return null
    }
    return parsed
  } catch {
    return null
  }
}

export function clearPendingCheckout(storageOverride) {
  const storage = getSafeStorage(storageOverride)
  if (!storage) return
  try {
    storage.removeItem(PENDING_CHECKOUT_STORAGE_KEY)
  } catch {
    // Ignore
  }
}
