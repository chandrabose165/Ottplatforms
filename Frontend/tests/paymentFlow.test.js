import assert from 'node:assert/strict'
import test from 'node:test'
import { cineflickApi, setAuthToken } from '../src/api/cineflickApi.js'
import {
  PAYMENT_STATES,
  clearPendingCheckout,
  formatPaymentStateLabel,
  generateIdempotencyKey,
  loadPendingCheckout,
  paymentStateBadgeClass,
  resolveUiPaymentState,
  savePendingCheckout,
  shouldShowPremiumAccess,
} from '../src/utils/paymentState.js'
import { buildRazorpayOptions } from '../src/utils/razorpayCheckout.js'

function createMemoryStorage() {
  const store = new Map()
  return {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => { store.set(k, String(v)) },
    removeItem: (k) => { store.delete(k) },
  }
}

test('all 8 required payment states have labels and badge styles', () => {
  for (const state of PAYMENT_STATES) {
    assert.ok(formatPaymentStateLabel(state).length > 0)
    assert.ok(paymentStateBadgeClass(state).length > 0)
  }
})

test('payment states never show SUCCESS unless backend confirms verified CAPTURED and active entitlement', () => {
  assert.equal(resolveUiPaymentState({ status: 'CREATED', verified: false, entitlementActive: false }), 'PENDING')
  assert.equal(resolveUiPaymentState({ status: 'PENDING', verified: false, entitlementActive: false }), 'PENDING')
  assert.equal(resolveUiPaymentState({ status: 'PROCESSING', verified: false, entitlementActive: false }), 'PROCESSING')
  assert.equal(resolveUiPaymentState({ status: 'AUTHORIZED', verified: false, entitlementActive: false }), 'AUTHORIZED')
  assert.equal(resolveUiPaymentState({ status: 'CAPTURED', verified: true, entitlementActive: false }), 'CAPTURED')
  assert.equal(resolveUiPaymentState({ status: 'CAPTURED', verified: true, entitlementActive: true }), 'SUCCESS')
  assert.equal(resolveUiPaymentState({ status: 'FAILED', verified: false, entitlementActive: false }), 'FAILED')
  assert.equal(resolveUiPaymentState({ status: 'PARTIALLY_REFUNDED', verified: false, entitlementActive: true }), 'PARTIALLY_REFUNDED')
  assert.equal(resolveUiPaymentState({ status: 'REFUNDED', verified: false, entitlementActive: false }), 'REFUNDED')
})

test('checkout options configuration handles subscription, one-time order, cancellation, and success callback', () => {
  let dismissed = false
  let verifiedPayload = null
  const settledRef = { current: false }

  const subOpts = buildRazorpayOptions({
    keyId: 'rzp_test_123',
    flowType: 'SUBSCRIPTION',
    razorpaySubscriptionId: 'sub_abc',
    transactionId: 'TX-001',
    currency: 'INR',
    customerName: 'Test User',
    customerEmail: 'test@example.com',
    customerContact: '+919876543210',
  }, {
    settledRef,
    onDismiss: () => { dismissed = true },
    onSuccess: (res) => { verifiedPayload = res },
  })
  assert.equal(subOpts.subscription_id, 'sub_abc')
  assert.equal(subOpts.order_id, undefined)
  assert.equal(subOpts.prefill.contact, '+919876543210')
  assert.deepEqual(subOpts.readonly, { contact: true, email: true })
  assert.deepEqual(subOpts.config?.display?.sequence, ['block.upi_qr'])
  assert.ok(subOpts.config?.display?.blocks?.upi_qr?.instruments?.[0]?.flows?.includes('qr'))

  // User closes checkout modal before paying -> onDismiss fires
  subOpts.modal.ondismiss()
  assert.equal(dismissed, true)

  // Payment success marks settled and prevents spurious onDismiss
  dismissed = false
  subOpts.handler({ razorpay_payment_id: 'pay_999', razorpay_signature: 'sig_999' })
  subOpts.modal.ondismiss()
  assert.equal(verifiedPayload.razorpay_payment_id, 'pay_999')
  assert.equal(dismissed, false)

  const orderOpts = buildRazorpayOptions({
    keyId: 'rzp_test_123',
    flowType: 'ORDER',
    razorpayOrderId: 'order_123',
    amountPaise: 19900,
    transactionId: 'TX-002',
    currency: 'INR',
  }, {})
  assert.equal(orderOpts.order_id, 'order_123')
  assert.equal(orderOpts.amount, 19900)
  assert.equal(orderOpts.prefill.contact, undefined)
  assert.equal(orderOpts.readonly, undefined)
})

test('pending payment session persists across page refresh and clears once settled', () => {
  const storage = createMemoryStorage()
  assert.equal(loadPendingCheckout(storage), null)

  savePendingCheckout({ transactionId: 'TX-PENDING-1', mode: 'SUBSCRIPTION', title: 'Premium' }, storage)
  const loaded = loadPendingCheckout(storage)
  assert.equal(loaded.transactionId, 'TX-PENDING-1')
  assert.equal(loaded.mode, 'SUBSCRIPTION')

  clearPendingCheckout(storage)
  assert.equal(loadPendingCheckout(storage), null)
})

test('premium content access relies strictly on backend entitlement confirmation', () => {
  assert.equal(shouldShowPremiumAccess(null), false)
  assert.equal(shouldShowPremiumAccess({ entitled: false, hasActiveSubscription: false }), false)
  assert.equal(shouldShowPremiumAccess({ entitled: true, reason: 'ACTIVE_SUBSCRIPTION' }), true)
  assert.equal(shouldShowPremiumAccess({ entitled: true, reason: 'PURCHASED_OR_RENTED' }), true)
})

test('cineflickApi sends Idempotency-Key header, refreshes subscription/status, and handles network interruptions', async () => {
  const memStorage = createMemoryStorage()
  globalThis.localStorage = memStorage
  setAuthToken('jwt-test-token')

  const originalFetch = globalThis.fetch
  const capturedCalls = []

  try {
    globalThis.fetch = async (url, init) => {
      capturedCalls.push({ url, init })
      if (url.endsWith('/payments/orders')) {
        return new Response(JSON.stringify({ transactionId: 'TX-100', razorpayOrderId: 'order_100', status: 'CREATED' }), { status: 200 })
      }
      if (url.endsWith('/subscriptions/current')) {
        return new Response(JSON.stringify({ id: 'premium', active: true, status: 'ACTIVE' }), { status: 200 })
      }
      if (url.includes('/status')) {
        throw new TypeError('Network interruption')
      }
      return new Response('{}', { status: 200 })
    }

    const key = generateIdempotencyKey('test')
    const order = await cineflickApi.createPaymentOrder({ type: 'MOVIE_PURCHASE', mediaId: 'm1', idempotencyKey: key }, key)
    assert.equal(order.transactionId, 'TX-100')
    assert.equal(capturedCalls[0].init.headers['Idempotency-Key'], key)

    const sub = await cineflickApi.getCurrentSubscription()
    assert.equal(sub.active, true)
    assert.equal(sub.id, 'premium')

    await assert.rejects(() => cineflickApi.getPaymentStatus('TX-100'), /Network interruption/)
  } finally {
    globalThis.fetch = originalFetch
  }
})
