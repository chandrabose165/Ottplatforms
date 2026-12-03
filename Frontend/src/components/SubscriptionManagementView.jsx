import { useCallback, useEffect, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import {
  clearPendingCheckout,
  formatPaymentStateLabel,
  loadPendingCheckout,
  paymentStateBadgeClass,
  resolveUiPaymentState,
} from '../utils/paymentState.js'
import SubscriptionPlans from './SubscriptionPlans.jsx'

function formatDate(val) {
  if (!val) return '—'
  const d = typeof val === 'number' ? new Date(val) : new Date(val)
  return Number.isNaN(d.getTime()) ? '—' : d.toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  })
}

export default function SubscriptionManagementView({
  plans = [],
  subscription,
  onSubscriptionUpdated,
  onSelectMedia,
}) {
  const [management, setManagement] = useState(null)
  const [payments, setPayments] = useState([])
  const [purchases, setPurchases] = useState([])
  const [loading, setLoading] = useState(() => Boolean(getAuthToken()))
  const [cancelling, setCancelling] = useState(false)
  const [showPlans, setShowPlans] = useState(false)
  const [plansDismissed, setPlansDismissed] = useState(false)
  const [actionMessage, setActionMessage] = useState('')
  const [actionError, setActionError] = useState('')
  const [pendingRecovery, setPendingRecovery] = useState(null)
  const [expandedRefundsTx, setExpandedRefundsTx] = useState(null)
  const [refundsByTx, setRefundsByTx] = useState({})

  const loadAll = useCallback(async () => {
    if (!getAuthToken()) {
      setLoading(false)
      return
    }
    try {
      const [mgr, payHist, mediaPurch] = await Promise.all([
        cineflickApi.getSubscriptionManagement().catch(() => null),
        cineflickApi.getPaymentHistory().catch(() => []),
        cineflickApi.getUserPurchases().catch(() => []),
      ])
      if (mgr) setManagement(mgr)
      if (Array.isArray(payHist)) setPayments(payHist)
      if (Array.isArray(mediaPurch)) setPurchases(mediaPurch)
    } finally {
      setLoading(false)
    }
  }, [])

  // Recover in-flight payment session across browser page refreshes
  useEffect(() => {
    if (!getAuthToken()) return undefined
    const pending = loadPendingCheckout()
    if (!pending?.transactionId) return undefined
    let cancelled = false
    cineflickApi.getPaymentStatus(pending.transactionId)
      .then((res) => {
        if (cancelled) return
        const uiState = resolveUiPaymentState(res)
        if (uiState === 'SUCCESS' || uiState === 'CAPTURED') {
          clearPendingCheckout()
          setPendingRecovery(null)
          setActionMessage(`Recovered payment ${pending.transactionId}: verified and active.`)
          loadAll()
          onSubscriptionUpdated?.()
        } else if (uiState === 'FAILED' || uiState === 'REFUNDED') {
          clearPendingCheckout()
          setPendingRecovery(null)
        } else {
          setPendingRecovery({ ...pending, status: res?.status || 'PENDING', message: res?.message })
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [loadAll, onSubscriptionUpdated])

  useEffect(() => {
    if (!getAuthToken()) return undefined
    let cancelled = false
    Promise.all([
      cineflickApi.getSubscriptionManagement().catch(() => null),
      cineflickApi.getPaymentHistory().catch(() => []),
      cineflickApi.getUserPurchases().catch(() => []),
    ])
      .then(([mgr, payHist, mediaPurch]) => {
        if (cancelled) return
        if (mgr) setManagement(mgr)
        if (Array.isArray(payHist)) setPayments(payHist)
        if (Array.isArray(mediaPurch)) setPurchases(mediaPurch)
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => { cancelled = true }
  }, [subscription?.id, subscription?.status, subscription?.expiresAt])

  async function handleCancelSubscription(atPeriodEnd = true) {
    const confirmMsg = atPeriodEnd
      ? 'Cancel auto-renewal? You will keep access until the end of your paid billing period.'
      : 'Cancel immediately? Access will end right away.'
    if (!window.confirm(confirmMsg)) {
      return
    }
    setCancelling(true)
    setActionError('')
    setActionMessage('')
    try {
      const updated = await cineflickApi.cancelSubscription(atPeriodEnd)
      setActionMessage(
        updated?.cancelAtPeriodEnd
          ? `Auto-renewal cancelled. Your plan remains active until ${formatDate(updated.expiresAt)}.`
          : 'Subscription cancelled immediately.',
      )
      await loadAll()
      onSubscriptionUpdated?.()
    } catch (err) {
      setActionError(err?.message || 'Unable to cancel subscription.')
    } finally {
      setCancelling(false)
    }
  }

  async function handleCheckPendingTransaction(txId) {
    setActionError('')
    try {
      const res = await cineflickApi.getPaymentStatus(txId)
      const uiState = resolveUiPaymentState(res)
      if (uiState === 'SUCCESS' || uiState === 'CAPTURED') {
        clearPendingCheckout()
        setPendingRecovery(null)
        setActionMessage(`Payment ${txId} verified and activated!`)
        await loadAll()
        onSubscriptionUpdated?.()
      } else if (uiState === 'FAILED') {
        clearPendingCheckout()
        setPendingRecovery(null)
        setActionError(res?.message || `Payment ${txId} failed.`)
        await loadAll()
      } else {
        setActionMessage(`Transaction ${txId} status: ${formatPaymentStateLabel(uiState)}`)
      }
    } catch (err) {
      setActionError(err?.message || 'Unable to check payment status.')
    }
  }

  async function toggleRefundDetails(txId) {
    if (expandedRefundsTx === txId) {
      setExpandedRefundsTx(null)
      return
    }
    setExpandedRefundsTx(txId)
    try {
      const list = await cineflickApi.getTransactionRefunds(txId)
      setRefundsByTx((prev) => ({ ...prev, [txId]: Array.isArray(list) ? list : [] }))
    } catch {
      setRefundsByTx((prev) => ({ ...prev, [txId]: [] }))
    }
  }

  const current = management?.current || subscription
  const entitled = management ? management.entitled : Boolean(subscription?.active)
  const graceActive = Boolean(management?.gracePeriodActive)
  const history = management?.history || []

  return (
    <div className="space-y-8">
      {pendingRecovery && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-amber-500/30 bg-amber-500/10 px-4 py-3 text-xs text-amber-200">
          <div>
            <p className="font-bold">Pending Checkout Detected ({pendingRecovery.transactionId})</p>
            <p className="mt-0.5 text-[11px] text-amber-200/80">
              Status: {formatPaymentStateLabel(pendingRecovery.status)} — Verify to check if Razorpay has captured your payment.
            </p>
          </div>
          <button
            className="rounded-lg bg-amber-500 px-3 py-1.5 text-[11px] font-bold text-slate-950 hover:bg-amber-400"
            onClick={() => handleCheckPendingTransaction(pendingRecovery.transactionId)}
            type="button"
          >
            Check Payment Status
          </button>
        </div>
      )}

      {/* Current Subscription Card */}
      <section className="rounded-3xl border border-white/10 bg-gradient-to-br from-[#10162b] via-[#0e1220] to-[#0a0c14] p-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <p className="text-[10px] font-bold uppercase tracking-[0.2em] text-blue-400">
              My Subscription
            </p>
            <div className="mt-2 flex flex-wrap items-center gap-3">
              <h2 className="text-2xl font-black text-white">
                {current ? `${current.name} Plan` : 'Free Tier'}
              </h2>
              <span className={`rounded-full border px-3 py-0.5 text-[10px] font-bold uppercase ${
                current ? paymentStateBadgeClass(current.status || (entitled ? 'ACTIVE' : 'EXPIRED')) : 'border-white/15 bg-white/5 text-slate-300'
              }`}>
                {current ? (current.status || (entitled ? 'ACTIVE' : 'EXPIRED')) : 'FREE'}
              </span>
            </div>
            <p className="mt-1.5 text-xs text-slate-400">
              {entitled
                ? `${current?.quality || ''} · ${current?.devices || ''} · ${current?.billingCycle || 'MONTHLY'} billing`
                : 'Subscribe to unlock all premium movies, series, and ad-free HD/4K streaming.'}
            </p>
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              className="rounded-xl bg-blue-600 px-4 py-2.5 text-xs font-bold text-white transition hover:bg-blue-500"
              onClick={() => {
                setPlansDismissed(false)
                setShowPlans((v) => !v)
              }}
              type="button"
            >
              {current && entitled ? (showPlans ? 'Hide Plans' : 'Upgrade / Downgrade Plan') : 'Choose a Plan'}
            </button>
            {current && entitled && current.autoRenew && !current.cancelAtPeriodEnd && (
              <>
                <button
                  className="rounded-xl border border-red-500/30 px-4 py-2.5 text-xs font-semibold text-red-300 transition hover:bg-red-500/10 disabled:opacity-50"
                  disabled={cancelling}
                  onClick={() => handleCancelSubscription(true)}
                  type="button"
                >
                  {cancelling ? 'Cancelling...' : 'Cancel Auto-Renewal'}
                </button>
                <button
                  className="rounded-xl border border-white/15 px-3 py-2.5 text-xs font-semibold text-slate-300 transition hover:bg-white/[0.05] disabled:opacity-50"
                  disabled={cancelling}
                  onClick={() => handleCancelSubscription(false)}
                  type="button"
                >
                  Cancel Now
                </button>
              </>
            )}
          </div>
        </div>

        {graceActive && (
          <div className="mt-4 rounded-xl border border-amber-500/30 bg-amber-500/10 px-4 py-3 text-xs text-amber-200">
            Renewal payment failed. You are in a grace period until{' '}
            <strong>{formatDate(current?.gracePeriodEndsAt)}</strong>. Update your payment or resubscribe to avoid interruption.
          </div>
        )}

        {actionMessage && (
          <div className="mt-4 rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-3 text-xs text-emerald-200">
            {actionMessage}
          </div>
        )}
        {actionError && (
          <div className="mt-4 rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-3 text-xs text-red-200">
            {actionError}
          </div>
        )}

        {current && (
          <div className="mt-6 grid gap-3 sm:grid-cols-4">
            <div className="rounded-2xl border border-white/[0.07] bg-white/[0.03] p-3.5">
              <p className="text-[10px] uppercase tracking-wider text-slate-500">Price</p>
              <p className="mt-1 text-sm font-bold text-white">
                {current.price}{current.period || ''}
              </p>
            </div>
            <div className="rounded-2xl border border-white/[0.07] bg-white/[0.03] p-3.5">
              <p className="text-[10px] uppercase tracking-wider text-slate-500">Auto-Renewal</p>
              <p className="mt-1 text-sm font-bold text-white">
                {current.autoRenew && !current.cancelAtPeriodEnd ? 'Enabled' : 'Disabled'}
              </p>
            </div>
            <div className="rounded-2xl border border-white/[0.07] bg-white/[0.03] p-3.5">
              <p className="text-[10px] uppercase tracking-wider text-slate-500">
                {current.cancelAtPeriodEnd ? 'Access Ends On' : 'Next Billing / Expiry'}
              </p>
              <p className="mt-1 text-sm font-bold text-white">
                {formatDate(current.nextBillingAt || current.expiresAt)}
              </p>
            </div>
            <div className="rounded-2xl border border-white/[0.07] bg-white/[0.03] p-3.5">
              <p className="text-[10px] uppercase tracking-wider text-slate-500">Payment Method</p>
              <p className="mt-1 text-sm font-bold text-white">
                {current.paymentMethod || 'Razorpay'}
              </p>
            </div>
          </div>
        )}
      </section>

      <SubscriptionPlans
        open={showPlans || (!entitled && !plansDismissed)}
        onClose={() => {
          setShowPlans(false)
          setPlansDismissed(true)
        }}
        activeSubscription={entitled ? current : null}
        onSubscriptionVerified={() => {
          setShowPlans(false)
          loadAll()
          onSubscriptionUpdated?.()
        }}
        plans={plans}
      />

      {/* Purchased & Rented Movies */}
      {purchases.length > 0 && (
        <section className="rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5">
          <h3 className="text-sm font-bold text-white">Purchased &amp; Rented Movies</h3>
          <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {purchases.map((p) => (
              <div
                className="flex items-center justify-between gap-3 rounded-xl border border-white/[0.07] bg-white/[0.02] p-3.5"
                key={p.id}
              >
                <div className="min-w-0">
                  <p className="truncate text-xs font-bold text-white">{p.mediaTitle}</p>
                  <p className="mt-1 text-[10px] text-slate-400">
                    {p.purchaseType === 'RENT' ? `Rental · Expires ${formatDate(p.expiresAt)}` : 'Purchased · Lifetime'} · {p.amountDisplay}
                  </p>
                </div>
                {p.active && onSelectMedia && (
                  <button
                    className="shrink-0 rounded-lg bg-blue-600 px-3 py-1.5 text-[10px] font-bold text-white hover:bg-blue-500"
                    onClick={() => onSelectMedia({ id: p.mediaId, title: p.mediaTitle })}
                    type="button"
                  >
                    Watch
                  </button>
                )}
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Payment History */}
      <section className="rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5">
        <div className="mb-3 flex items-center justify-between">
          <div>
            <h3 className="text-sm font-bold text-white">Payment History</h3>
            <p className="text-[11px] text-slate-500">All verified Razorpay orders, renewals, and refunds.</p>
          </div>
          <button
            className="rounded-lg border border-white/10 px-3 py-1.5 text-[11px] font-semibold text-slate-300 hover:text-white"
            onClick={loadAll}
            type="button"
          >
            Refresh
          </button>
        </div>
        {loading ? (
          <p className="py-6 text-center text-xs text-slate-500">Loading payment records...</p>
        ) : payments.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[700px] text-left text-xs">
              <thead className="border-b border-white/[0.08] text-[10px] uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="py-2.5 pr-3">Transaction</th>
                  <th className="py-2.5 pr-3">Item / Plan</th>
                  <th className="py-2.5 pr-3">Method</th>
                  <th className="py-2.5 pr-3">Amount</th>
                  <th className="py-2.5 pr-3">Status</th>
                  <th className="py-2.5 pr-3">Date</th>
                  <th className="py-2.5 text-right">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.05]">
                {payments.map((tx) => {
                  const canPoll = ['CREATED', 'PENDING', 'PROCESSING', 'AUTHORIZED'].includes(String(tx.status || '').toUpperCase())
                  const hasRefundInfo = tx.refundedAmountPaise > 0 || tx.status === 'REFUNDED' || tx.status === 'PARTIALLY_REFUNDED'
                  return (
                    <tr key={tx.id}>
                      <td className="py-3 pr-3">
                        <p className="font-mono text-[11px] text-white">{tx.id}</p>
                        {tx.razorpayPaymentId && (
                          <p className="font-mono text-[10px] text-slate-500">{tx.razorpayPaymentId}</p>
                        )}
                      </td>
                      <td className="py-3 pr-3">
                        <p className="font-semibold text-slate-200">{tx.plan}</p>
                        <p className="text-[10px] text-slate-500">{tx.paymentType} · {tx.billingCycle}{tx.mode ? ` · ${tx.mode}` : ''}</p>
                      </td>
                      <td className="py-3 pr-3 text-slate-300">{tx.paymentMethod}</td>
                      <td className="py-3 pr-3">
                        <span className="font-bold text-white">{tx.amount}</span>
                        {tx.refundedAmountPaise > 0 && (
                          <p className="text-[10px] text-amber-300">
                            Refunded: ₹{(tx.refundedAmountPaise / 100).toFixed(tx.refundedAmountPaise % 100 ? 2 : 0)}
                          </p>
                        )}
                      </td>
                      <td className="py-3 pr-3">
                        <span className={`inline-block rounded-full border px-2 py-0.5 text-[10px] font-bold ${paymentStateBadgeClass(tx.status)}`}>
                          {formatPaymentStateLabel(tx.status)}
                        </span>
                        {tx.failureReason && (
                          <p className="mt-1 max-w-[200px] truncate text-[10px] text-red-300" title={tx.failureReason}>
                            {tx.failureReason}
                          </p>
                        )}
                      </td>
                      <td className="py-3 pr-3 text-slate-400">{tx.date}</td>
                      <td className="py-3 text-right">
                        {canPoll && (
                          <button
                            className="rounded-lg border border-amber-500/30 px-2.5 py-1 text-[10px] font-semibold text-amber-200 hover:bg-amber-500/10"
                            onClick={() => handleCheckPendingTransaction(tx.id)}
                            type="button"
                          >
                            Verify
                          </button>
                        )}
                        {hasRefundInfo && (
                          <button
                            className="ml-1.5 rounded-lg border border-white/15 px-2.5 py-1 text-[10px] font-semibold text-slate-300 hover:bg-white/[0.05]"
                            onClick={() => toggleRefundDetails(tx.id)}
                            type="button"
                          >
                            {expandedRefundsTx === tx.id ? 'Hide Refunds' : 'Refunds'}
                          </button>
                        )}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>

            {expandedRefundsTx && (
              <div className="mt-3 rounded-xl border border-white/[0.08] bg-white/[0.02] p-3.5">
                <p className="text-[11px] font-bold text-white">Refund History · {expandedRefundsTx}</p>
                {(refundsByTx[expandedRefundsTx] || []).length > 0 ? (
                  <div className="mt-2 space-y-1.5 text-[11px]">
                    {refundsByTx[expandedRefundsTx].map((rf) => (
                      <div className="flex flex-wrap items-center justify-between gap-2 text-slate-300" key={rf.id}>
                        <span className="font-mono">{rf.razorpayRefundId || rf.id} · {rf.refundType} · {rf.amountDisplay}</span>
                        <span className={`rounded-full border px-2 py-0.5 text-[10px] font-bold ${paymentStateBadgeClass(rf.status)}`}>
                          {rf.status}
                        </span>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="mt-1 text-[11px] text-slate-500">No individual refund items recorded.</p>
                )}
              </div>
            )}
          </div>
        ) : (
          <p className="py-6 text-center text-xs text-slate-500">No payments recorded yet.</p>
        )}
      </section>

      {/* Subscription History */}
      {history.length > 0 && (
        <section className="rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5">
          <h3 className="mb-3 text-sm font-bold text-white">Subscription History</h3>
          <div className="space-y-2">
            {history.map((h) => (
              <div
                className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-white/[0.06] bg-white/[0.02] px-4 py-3 text-xs"
                key={h.id}
              >
                <div>
                  <p className="font-semibold text-white">
                    {h.planName} ({h.billingCycle}) · {h.amount}
                  </p>
                  <p className="mt-0.5 text-[10px] text-slate-400">{h.note || 'Subscription update'}</p>
                </div>
                <div className="flex items-center gap-3">
                  <span className={`rounded-full border px-2.5 py-0.5 text-[10px] font-bold ${paymentStateBadgeClass(h.status)}`}>
                    {h.status}
                  </span>
                  <span className="text-[10px] text-slate-500">{formatDate(h.createdAt)}</span>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  )
}
