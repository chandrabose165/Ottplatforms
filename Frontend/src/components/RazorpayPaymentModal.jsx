import { useCallback, useEffect, useRef, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import {
  clearPendingCheckout,
  formatPaymentStateLabel,
  generateIdempotencyKey,
  paymentStateBadgeClass,
  resolveUiPaymentState,
  savePendingCheckout,
} from '../utils/paymentState.js'
import { openRazorpayCheckout } from '../utils/razorpayCheckout.js'
import Icon from './Icon.jsx'

function resolvePlanPriceDisplay(plan, billingCycle) {
  if (!plan) return ''
  if (billingCycle === 'QUARTERLY' && plan.quarterlyPriceAmount) return `₹${plan.quarterlyPriceAmount}`
  if (billingCycle === 'YEARLY' && plan.yearlyPriceAmount) return `₹${plan.yearlyPriceAmount}`
  return plan.price || `₹${plan.priceAmount}`
}

function cycleSuffix(billingCycle) {
  if (billingCycle === 'QUARTERLY') return '/quarter'
  if (billingCycle === 'YEARLY') return '/year'
  return '/month'
}

export default function RazorpayPaymentModal(props) {
  if (!props.open) return null
  const modalKey = `${props.mode || 'SUBSCRIPTION'}:${props.plan?.id || ''}:${props.billingCycle || 'MONTHLY'}:${props.media?.id || ''}`
  return <RazorpayPaymentModalBody key={modalKey} {...props} />
}

function RazorpayPaymentModalBody({
  mode = 'SUBSCRIPTION', // 'SUBSCRIPTION' | 'MOVIE_PURCHASE' | 'MOVIE_RENTAL'
  plan,
  billingCycle = 'MONTHLY',
  changeTiming = 'IMMEDIATE',
  media,
  activeSubscription,
  onClose,
  onVerified,
}) {
  const [stage, setStage] = useState('LAUNCHING') // REVIEW | LAUNCHING | PROCESSING | PENDING | AUTHORIZED | SUCCESS | FAILED
  const [paymentConfig, setPaymentConfig] = useState(null)
  const [session, setSession] = useState(null)
  const [result, setResult] = useState(null)
  const [errorMsg, setErrorMsg] = useState('')
  const [busy, setBusy] = useState(false)

  const submitLockRef = useRef(false)
  const hasAutoLaunchedRef = useRef(false)
  const settledRef = useRef(false)
  const idempotencyKeyRef = useRef(generateIdempotencyKey('chk'))
  const inFlightSessionRef = useRef(null)

  const onVerifiedRef = useRef(onVerified)
  useEffect(() => {
    onVerifiedRef.current = onVerified
  }, [onVerified])

  useEffect(() => {
    let cancelled = false
    cineflickApi.getPaymentConfig()
      .then((cfg) => {
        if (!cancelled) setPaymentConfig(cfg)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  // Bounded auto-polling when a payment is in PENDING or AUTHORIZED state
  useEffect(() => {
    if ((stage !== 'PENDING' && stage !== 'AUTHORIZED') || !session?.transactionId) {
      return undefined
    }
    let cancelled = false
    let attempts = 0
    const timer = setInterval(async () => {
      attempts += 1
      if (attempts > 8 || cancelled) {
        clearInterval(timer)
        return
      }
      try {
        const latest = await cineflickApi.getPaymentStatus(session.transactionId)
        if (cancelled) return
        setResult(latest)
        const nextState = resolveUiPaymentState(latest)
        if (nextState === 'SUCCESS') {
          settledRef.current = true
          clearPendingCheckout()
          setStage('SUCCESS')
          onVerifiedRef.current?.(latest)
          clearInterval(timer)
        } else if (nextState === 'CAPTURED') {
          settledRef.current = true
          setStage('CAPTURED')
          onVerifiedRef.current?.(latest)
          clearInterval(timer)
        } else if (nextState === 'AUTHORIZED') {
          settledRef.current = true
          setStage('AUTHORIZED')
        } else if (nextState === 'FAILED') {
          clearPendingCheckout()
          setStage('FAILED')
          setErrorMsg(latest?.message || 'Payment failed.')
          clearInterval(timer)
        }
      } catch {
        // Keep polling gracefully on transient network hiccup
      }
    }, 4000)
    return () => {
      cancelled = true
      clearInterval(timer)
    }
  }, [stage, session?.transactionId])

  const isSubscription = mode === 'SUBSCRIPTION'
  const isRent = mode === 'MOVIE_RENTAL'
  const isCycleEndSchedule = isSubscription && changeTiming === 'CYCLE_END'
  const planId = plan?.id
  const planName = plan?.name
  const mediaId = media?.id
  const mediaTitle = media?.title
  const titleText = isSubscription
    ? `${activeSubscription?.active && activeSubscription?.id !== planId ? (isCycleEndSchedule ? 'Schedule Switch to' : 'Switch to') : 'Subscribe to'} ${planName || ''}`
    : `${isRent ? 'Rent' : 'Buy'} ${mediaTitle || ''}`
  const priceDisplay = isSubscription
    ? `${resolvePlanPriceDisplay(plan, billingCycle)}${cycleSuffix(billingCycle)}`
    : `₹${isRent ? media?.rentalPrice : media?.purchasePrice}`

  const launchCheckout = useCallback(async (isCancelled = () => false) => {
    if (submitLockRef.current) return
    if (!getAuthToken()) {
      setStage('FAILED')
      setErrorMsg('Please sign in to complete payment.')
      return
    }

    submitLockRef.current = true
    const activeKey = idempotencyKeyRef.current
    try {
      let sessionPromise = inFlightSessionRef.current?.key === activeKey
        ? inFlightSessionRef.current.promise
        : null
      if (!sessionPromise) {
        sessionPromise = isCycleEndSchedule
          ? cineflickApi.changeSubscriptionPlan({
              planId,
              billingCycle,
              timing: 'CYCLE_END',
              idempotencyKey: activeKey,
            }, activeKey)
          : isSubscription
            ? cineflickApi.createSubscriptionCheckout({
                planId,
                billingCycle,
                idempotencyKey: activeKey,
              }, activeKey)
            : cineflickApi.createPaymentOrder({
                type: mode,
                mediaId,
                idempotencyKey: activeKey,
              }, activeKey)
        inFlightSessionRef.current = { key: activeKey, promise: sessionPromise }
      }

      const createdSession = await sessionPromise
      if (isCancelled()) {
        submitLockRef.current = false
        return
      }
      setSession(createdSession)

      if (createdSession.flowType === 'SCHEDULED' && createdSession.status === 'CHANGE_SCHEDULED') {
        settledRef.current = true
        submitLockRef.current = false
        setBusy(false)
        setResult({
          status: 'SUCCESS',
          verified: true,
          entitlementActive: true,
          message: createdSession.description || 'Plan change scheduled for the end of your current billing cycle.',
        })
        setStage('SUCCESS')
        onVerifiedRef.current?.(createdSession)
        return
      }

      const checkoutTitle = isSubscription
        ? `Subscribe to ${planName || 'Subscription'}`
        : `${isRent ? 'Rent' : 'Buy'} ${mediaTitle || ''}`.trim()

      savePendingCheckout({
        transactionId: createdSession.transactionId,
        mode,
        title: checkoutTitle,
      })
      setStage('LAUNCHING')

      await openRazorpayCheckout(createdSession, {
        onSuccess: async (rzpResponse) => {
          setBusy(true)
          setStage('PROCESSING')
          try {
            const verifiedRes = await cineflickApi.verifyPayment({
              transactionId: createdSession.transactionId,
              razorpayOrderId: rzpResponse.razorpay_order_id || createdSession.razorpayOrderId,
              razorpaySubscriptionId: rzpResponse.razorpay_subscription_id || createdSession.razorpaySubscriptionId,
              razorpayPaymentId: rzpResponse.razorpay_payment_id,
              razorpaySignature: rzpResponse.razorpay_signature,
            })
            setResult(verifiedRes)
            const uiState = resolveUiPaymentState(verifiedRes)
            if (uiState === 'SUCCESS') {
              settledRef.current = true
              clearPendingCheckout()
              setStage('SUCCESS')
              onVerifiedRef.current?.(verifiedRes)
            } else if (uiState === 'CAPTURED') {
              settledRef.current = true
              clearPendingCheckout()
              setStage('CAPTURED')
              onVerifiedRef.current?.(verifiedRes)
            } else if (uiState === 'AUTHORIZED') {
              settledRef.current = true
              setStage('AUTHORIZED')
            } else if (uiState === 'PENDING' || uiState === 'PROCESSING') {
              settledRef.current = true
              setStage('PENDING')
            } else {
              clearPendingCheckout()
              idempotencyKeyRef.current = generateIdempotencyKey('chk')
              inFlightSessionRef.current = null
              setStage('FAILED')
              setErrorMsg(verifiedRes?.message || 'Payment verification failed.')
            }
          } catch (verifyErr) {
            // Preserve pending checkout pointer so user/background reconciliation can check status if network dropped
            setStage('FAILED')
            setErrorMsg(verifyErr?.message || 'Unable to verify payment signature.')
          } finally {
            submitLockRef.current = false
            setBusy(false)
          }
        },
        onFailure: async (failInfo) => {
          submitLockRef.current = false
          setBusy(false)
          clearPendingCheckout()
          idempotencyKeyRef.current = generateIdempotencyKey('chk')
          inFlightSessionRef.current = null
          setStage('FAILED')
          setErrorMsg(failInfo?.message || 'Payment was declined by your bank or UPI app.')
          cineflickApi.markPaymentFailed({
            transactionId: createdSession.transactionId,
            razorpayPaymentId: failInfo?.paymentId || undefined,
            reason: failInfo?.message || 'Payment failed at Razorpay Checkout',
          }).catch(() => {})
        },
        onDismiss: () => {
          submitLockRef.current = false
          setBusy(false)
          setStage('REVIEW')
          setErrorMsg('Checkout window closed before payment completion. No charge was activated.')
        },
      })
    } catch (err) {
      if (inFlightSessionRef.current?.key === activeKey) {
        inFlightSessionRef.current = null
      }
      if (isCancelled()) {
        submitLockRef.current = false
        return
      }
      submitLockRef.current = false
      setBusy(false)
      setStage('FAILED')
      setErrorMsg(err?.message || 'Unable to initialize Razorpay checkout.')
    }
  }, [billingCycle, isCycleEndSchedule, isRent, isSubscription, mediaId, mediaTitle, mode, planId, planName])

  useEffect(() => {
    let cancelled = false
    Promise.resolve().then(() => {
      if (!cancelled && !hasAutoLaunchedRef.current && !settledRef.current) {
        hasAutoLaunchedRef.current = true
        launchCheckout(() => cancelled)
      }
    })
    return () => {
      cancelled = true
      if (!settledRef.current) {
        submitLockRef.current = false
      }
    }
  }, [launchCheckout])

  function startCheckout() {
    if (submitLockRef.current || busy || settledRef.current) return
    setErrorMsg('')
    setStage('LAUNCHING')
    launchCheckout()
  }

  async function refreshPendingStatus() {
    if (!session?.transactionId || busy) return
    setBusy(true)
    setErrorMsg('')
    try {
      const latest = await cineflickApi.getPaymentStatus(session.transactionId)
      setResult(latest)
      const uiState = resolveUiPaymentState(latest)
      if (uiState === 'SUCCESS') {
        settledRef.current = true
        clearPendingCheckout()
        setStage('SUCCESS')
        onVerifiedRef.current?.(latest)
      } else if (uiState === 'CAPTURED') {
        settledRef.current = true
        clearPendingCheckout()
        setStage('CAPTURED')
        onVerifiedRef.current?.(latest)
      } else if (uiState === 'AUTHORIZED') {
        settledRef.current = true
        setStage('AUTHORIZED')
      } else if (uiState === 'FAILED') {
        clearPendingCheckout()
        idempotencyKeyRef.current = generateIdempotencyKey('chk')
        setStage('FAILED')
        setErrorMsg(latest?.message || 'Payment failed.')
      }
    } catch (err) {
      setErrorMsg(err?.message || 'Unable to check payment status.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div
      aria-modal="true"
      className="fixed inset-0 z-50 grid place-items-center overflow-y-auto bg-black/80 p-4 backdrop-blur-sm"
      onClick={() => { if (!busy && stage !== 'PROCESSING' && stage !== 'LAUNCHING') onClose?.() }}
      role="dialog"
    >
      <div
        className="w-full max-w-md rounded-3xl border border-white/10 bg-[#0e1222] p-6 text-white shadow-2xl shadow-black/80"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <span className="text-[10px] font-bold uppercase tracking-[0.2em] text-blue-400">
                Razorpay Secure Checkout
              </span>
              {paymentConfig?.mode && paymentConfig.mode !== 'UNCONFIGURED' && (
                <span className={`rounded-full px-2 py-0.5 text-[9px] font-bold uppercase ${
                  paymentConfig.mode === 'TEST'
                    ? 'bg-amber-500/20 text-amber-300'
                    : 'bg-emerald-500/20 text-emerald-300'
                }`}>
                  {paymentConfig.mode === 'TEST' ? 'Test Mode' : 'Live'}
                </span>
              )}
              {stage !== 'REVIEW' && (
                <span className={`rounded-full border px-2 py-0.5 text-[9px] font-bold uppercase ${paymentStateBadgeClass(stage)}`}>
                  {formatPaymentStateLabel(stage)}
                </span>
              )}
            </div>
            <h3 className="mt-1.5 text-xl font-black text-white">{titleText}</h3>
          </div>
          {!busy && stage !== 'PROCESSING' && stage !== 'LAUNCHING' && (
            <button
              aria-label="Close checkout"
              className="grid h-8 w-8 place-items-center rounded-full bg-white/10 text-slate-300 hover:text-white"
              onClick={onClose}
              type="button"
            >
              <Icon name="close" className="h-4 w-4" />
            </button>
          )}
        </div>

        {stage === 'REVIEW' && (
          <div className="mt-5 space-y-4">
            <div className="rounded-2xl border border-white/10 bg-white/[0.04] p-4">
              <div className="flex items-baseline justify-between gap-2">
                <span className="text-xs font-semibold text-slate-300">
                  {isSubscription ? `${plan?.name} (${billingCycle})` : (isRent ? `${media?.rentalHours || 48}-hour rental` : 'Lifetime digital ownership')}
                </span>
                <span className="text-xl font-black text-white">{priceDisplay}</span>
              </div>
              {isSubscription && (
                <p className="mt-2 text-[11px] text-slate-400">
                  {plan?.quality} · {plan?.devices} · {isCycleEndSchedule ? 'Takes effect at next billing date.' : `Auto-renews ${billingCycle.toLowerCase()}, cancel anytime.`}
                </p>
              )}
            </div>

            {paymentConfig && !paymentConfig.configured && (
              <div className="rounded-xl border border-amber-500/30 bg-amber-500/10 p-3 text-xs text-amber-200">
                Razorpay API keys (`RAZORPAY_KEY_ID` &amp; `RAZORPAY_KEY_SECRET`) are not configured on the backend yet.
              </div>
            )}

            {errorMsg && (
              <div className="rounded-xl border border-red-500/30 bg-red-500/10 p-3 text-xs text-red-200">
                {errorMsg}
              </div>
            )}

            <div className="flex gap-3 pt-1">
              <button
                className="flex-1 rounded-xl border border-white/15 py-3 text-xs font-semibold text-slate-300 hover:bg-white/[0.05]"
                onClick={onClose}
                type="button"
              >
                Cancel
              </button>
              <button
                className="flex-1 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 py-3 text-xs font-bold text-white shadow-lg shadow-blue-900/40 transition hover:from-blue-500 hover:to-indigo-500 disabled:opacity-50"
                disabled={busy}
                onClick={startCheckout}
                type="button"
              >
                {isCycleEndSchedule ? 'Schedule Switch' : `Open QR & Pay ${priceDisplay}`}
              </button>
            </div>
          </div>
        )}

        {(stage === 'LAUNCHING' || stage === 'PROCESSING') && (
          <div className="my-8 flex flex-col items-center text-center">
            <div className="h-12 w-12 animate-spin rounded-full border-4 border-blue-500/20 border-t-blue-500" />
            <p className="mt-4 text-sm font-bold text-white">
              {stage === 'LAUNCHING' ? 'Opening Razorpay Checkout...' : 'Processing & Verifying Payment...'}
            </p>
            <p className="mt-1 text-xs text-slate-400">
              {stage === 'PROCESSING'
                ? 'Confirming Razorpay signature, amount, currency, and captured state.'
                : 'Complete the payment inside the Razorpay window.'}
            </p>
          </div>
        )}

        {(stage === 'PENDING' || stage === 'AUTHORIZED') && (
          <div className="mt-5 space-y-4 text-center">
            <div className="mx-auto grid h-12 w-12 place-items-center rounded-full bg-amber-500/20 text-amber-300">
              <Icon name="clock" className="h-6 w-6" />
            </div>
            <div>
              <h4 className="text-base font-bold text-white">
                {stage === 'AUTHORIZED' ? 'Payment Authorized (Awaiting Capture)' : 'Payment Pending Confirmation'}
              </h4>
              <p className="mt-1 text-xs text-slate-400">
                Status: <strong className="text-amber-300">{result?.status || stage}</strong>.{' '}
                {stage === 'AUTHORIZED'
                  ? 'Your payment is authorized, not captured yet. Access activates automatically once Razorpay captures it.'
                  : 'Waiting for final confirmation from Razorpay.'}
              </p>
              {session?.transactionId && (
                <p className="mt-2 font-mono text-[10px] text-slate-500">Tx: {session.transactionId}</p>
              )}
            </div>
            {errorMsg && <p className="text-xs text-red-300">{errorMsg}</p>}
            <div className="flex gap-3">
              <button
                className="flex-1 rounded-xl border border-white/15 py-2.5 text-xs font-semibold text-slate-300 hover:bg-white/[0.05]"
                onClick={onClose}
                type="button"
              >
                Close
              </button>
              <button
                className="flex-1 rounded-xl bg-amber-500 py-2.5 text-xs font-bold text-slate-950 hover:bg-amber-400 disabled:opacity-50"
                disabled={busy}
                onClick={refreshPendingStatus}
                type="button"
              >
                {busy ? 'Checking...' : 'Check Status'}
              </button>
            </div>
          </div>
        )}

        {(stage === 'SUCCESS' || stage === 'CAPTURED') && (
          <div className="mt-5 space-y-4 text-center">
            <div className="mx-auto grid h-14 w-14 place-items-center rounded-full bg-emerald-500/20 text-emerald-300">
              <Icon name="check" className="h-7 w-7" />
            </div>
            <div>
              <h4 className="text-lg font-black text-white">
                {stage === 'SUCCESS' ? 'Payment Verified & Active' : 'Payment Captured'}
              </h4>
              <p className="mt-1 text-xs text-slate-400">
                {result?.message || 'Your access is confirmed by the backend.'}
              </p>
              {result?.razorpayPaymentId && (
                <p className="mt-2 font-mono text-[10px] text-slate-500">
                  Payment ID: {result.razorpayPaymentId}
                </p>
              )}
            </div>
            <button
              className="w-full rounded-xl bg-blue-600 py-3 text-xs font-bold text-white hover:bg-blue-500"
              onClick={onClose}
              type="button"
            >
              Start Watching
            </button>
          </div>
        )}

        {stage === 'FAILED' && (
          <div className="mt-5 space-y-4 text-center">
            <div className="mx-auto grid h-12 w-12 place-items-center rounded-full bg-red-500/20 text-red-300">
              <Icon name="close" className="h-6 w-6" />
            </div>
            <div>
              <h4 className="text-base font-bold text-white">Payment Not Completed</h4>
              <p className="mt-1 text-xs text-red-200">{errorMsg || 'Payment failed.'}</p>
            </div>
            <div className="flex gap-3">
              {session?.transactionId && (
                <button
                  className="flex-1 rounded-xl border border-amber-500/30 py-2.5 text-xs font-semibold text-amber-200 hover:bg-amber-500/10"
                  disabled={busy}
                  onClick={refreshPendingStatus}
                  type="button"
                >
                  {busy ? 'Checking...' : 'Check Status'}
                </button>
              )}
              <button
                className="flex-1 rounded-xl border border-white/15 py-2.5 text-xs font-semibold text-slate-300 hover:bg-white/[0.05]"
                onClick={onClose}
                type="button"
              >
                Cancel
              </button>
              <button
                className="flex-1 rounded-xl bg-blue-600 py-2.5 text-xs font-bold text-white hover:bg-blue-500"
                onClick={startCheckout}
                type="button"
              >
                Try Again
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}
