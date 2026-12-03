import { useMemo, useState } from 'react'
import Icon from './Icon.jsx'
import RazorpayPaymentModal from './RazorpayPaymentModal.jsx'

function priceForCycle(plan, cycle) {
  if (cycle === 'QUARTERLY' && plan.quarterlyPriceAmount) {
    return { amount: plan.quarterlyPriceAmount, display: `₹${plan.quarterlyPriceAmount}`, suffix: '/quarter' }
  }
  if (cycle === 'YEARLY' && plan.yearlyPriceAmount) {
    return { amount: plan.yearlyPriceAmount, display: `₹${plan.yearlyPriceAmount}`, suffix: '/year' }
  }
  return {
    amount: plan.priceAmount,
    display: plan.price || `₹${plan.priceAmount}`,
    suffix: plan.period || '/month',
  }
}

export default function SubscriptionPlans({
  plans = [],
  activeSubscription,
  onSubscribe,
  onSubscriptionVerified,
  open = true,
  onClose,
}) {
  const planList = useMemo(() => (Array.isArray(plans) ? plans : []), [plans])
  const [billingCycle, setBillingCycle] = useState('MONTHLY')
  const [selectedPlanId, setSelectedPlanId] = useState(null)
  const [checkoutPlan, setCheckoutPlan] = useState(null)
  const [changeTiming, setChangeTiming] = useState('IMMEDIATE')

  const availableCycles = useMemo(() => {
    const list = [{ id: 'MONTHLY', label: 'Monthly' }]
    if (planList.some((p) => Number(p.quarterlyPriceAmount) > 0)) {
      list.push({ id: 'QUARTERLY', label: 'Quarterly' })
    }
    if (planList.some((p) => Number(p.yearlyPriceAmount) > 0)) {
      list.push({ id: 'YEARLY', label: 'Yearly', badge: 'Save More' })
    }
    return list
  }, [planList])

  const effectiveCycle = availableCycles.some((c) => c.id === billingCycle) ? billingCycle : 'MONTHLY'

  const activeIndex = planList.findIndex((p) => p.id === activeSubscription?.id)

  function actionLabel(plan, idx) {
    if (activeSubscription?.active && activeSubscription?.id === plan.id && activeSubscription?.billingCycle === effectiveCycle) {
      return 'Current Plan'
    }
    if (activeSubscription?.active && activeIndex >= 0) {
      return idx > activeIndex ? 'Upgrade Plan' : 'Switch Plan'
    }
    return 'Subscribe Now'
  }

  if (!open) return null

  return (
    <div
      aria-modal="true"
      className="fixed inset-0 z-[70] grid place-items-center overflow-y-auto bg-black/80 p-3 backdrop-blur-md sm:p-6"
      onClick={() => onClose?.()}
      role="dialog"
    >
      <section
        className="relative my-auto max-h-[92vh] w-full max-w-6xl overflow-y-auto rounded-3xl border border-white/10 bg-[#090c18] p-5 shadow-2xl shadow-black/90 sm:p-8"
        onClick={(event) => event.stopPropagation()}
      >
        {onClose && (
          <button
            aria-label="Close subscription plans"
            className="absolute right-4 top-4 z-10 grid h-9 w-9 place-items-center rounded-full border border-white/10 bg-white/[0.07] text-lg text-slate-300 transition hover:bg-white/15 hover:text-white"
            onClick={onClose}
            type="button"
          >
            ×
          </button>
        )}
        <div className="space-y-8">
      <div className="flex flex-col items-center justify-between gap-4 text-center sm:flex-row sm:text-left">
        <div>
          <div className="flex items-center justify-center gap-2 sm:justify-start">
            <Icon name="crown" className="h-5 w-5 text-blue-400" />
            <h2 className="text-xl font-black text-white">Subscription Plans</h2>
          </div>
          <p className="mt-1 text-xs text-slate-400">
            Compare plans and subscribe securely via Razorpay UPI, Cards, Netbanking &amp; Wallets.
          </p>
        </div>

        {availableCycles.length > 1 && (
          <div className="mr-8 inline-flex rounded-full border border-white/10 bg-white/[0.04] p-1 sm:mr-12">
            {availableCycles.map((cycle) => (
              <button
                className={`flex items-center gap-1.5 rounded-full px-4 py-1.5 text-xs font-bold transition ${
                  effectiveCycle === cycle.id
                    ? 'bg-blue-600 text-white shadow'
                    : 'text-slate-400 hover:text-white'
                }`}
                key={cycle.id}
                onClick={() => setBillingCycle(cycle.id)}
                type="button"
              >
                {cycle.label}
                {cycle.badge && (
                  <span className="rounded-full bg-emerald-500/20 px-1.5 py-0.5 text-[9px] text-emerald-300">
                    {cycle.badge}
                  </span>
                )}
              </button>
            ))}
          </div>
        )}
      </div>

      {planList.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-white/10 p-8 text-center text-xs text-slate-500">
          Loading subscription plans from server...
        </div>
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            {planList.map((plan, idx) => {
              const cyclePrice = priceForCycle(plan, effectiveCycle)
              const isCurrent = activeSubscription?.active
                && activeSubscription?.id === plan.id
                && (!activeSubscription?.billingCycle || activeSubscription.billingCycle === effectiveCycle)
              const isSelected = selectedPlanId === null
                ? Boolean(plan.highlight)
                : selectedPlanId === plan.id
              return (
                <div
                  key={plan.id}
                  className={`relative flex cursor-pointer flex-col overflow-hidden rounded-2xl border p-6 transition-all hover:-translate-y-1 ${
                    isCurrent
                      ? 'border-emerald-500/60 bg-gradient-to-b from-emerald-600/20 to-slate-900/40'
                      : isSelected
                        ? 'border-blue-500/60 bg-gradient-to-b from-blue-600/30 to-blue-900/20 shadow-lg shadow-blue-900/30'
                        : 'border-white/[0.08] bg-white/[0.03]'
                  }`}
                  onClick={() => setSelectedPlanId(plan.id)}
                >
                  {(isCurrent || plan.badge) && (
                    <div className="absolute right-4 top-4">
                      <span className={`rounded-full px-2.5 py-1 text-[9px] font-bold uppercase tracking-widest text-white shadow-md ${
                        isCurrent ? 'bg-emerald-600' : 'bg-blue-500'
                      }`}>
                        {isCurrent ? 'Active' : plan.badge}
                      </span>
                    </div>
                  )}

                  <p className={`text-sm font-semibold ${isSelected ? 'text-blue-300' : 'text-slate-400'}`}>
                    {plan.name}
                  </p>
                  <div className="mt-3 flex items-end gap-1">
                    <span className="text-3xl font-black text-white">{cyclePrice.display}</span>
                    <span className="mb-1 text-xs text-slate-400">{cyclePrice.suffix}</span>
                  </div>
                  <p className="mt-1 text-[11px] text-slate-400">
                    {plan.quality} · {plan.devices}
                  </p>

                  <div className="my-4 h-px bg-white/[0.07]" />

                  <ul className="flex-1 space-y-2">
                    {(plan.features || []).map((f) => (
                      <li key={f} className="flex items-center gap-2 text-xs text-slate-300">
                        <Icon name="check" className={`h-3.5 w-3.5 shrink-0 ${isSelected ? 'text-blue-400' : 'text-green-400'}`} />
                        {f}
                      </li>
                    ))}
                  </ul>

                  <button
                    disabled={isCurrent}
                    onClick={() => {
                      const isDowngrade = activeSubscription?.active && activeIndex >= 0 && idx < activeIndex
                      setChangeTiming(isDowngrade && activeSubscription?.autoRenew ? 'CYCLE_END' : 'IMMEDIATE')
                      setCheckoutPlan(plan)
                    }}
                    type="button"
                    className={`mt-6 w-full rounded-full py-2.5 text-sm font-bold transition active:scale-95 disabled:cursor-default disabled:opacity-60 ${
                      isSelected
                        ? 'bg-blue-500 text-white hover:bg-blue-400'
                        : 'border border-white/15 bg-white/[0.06] text-white hover:bg-white/10'
                    }`}
                  >
                    {actionLabel(plan, idx)}
                  </button>
                </div>
              )
            })}
          </div>

          {/* JioHotstar-style Plan Benefits Comparison */}
          <div className="overflow-x-auto rounded-2xl border border-white/[0.08] bg-white/[0.02] p-5">
            <h3 className="mb-4 text-xs font-bold uppercase tracking-[0.18em] text-slate-400">
              Compare Plan Benefits
            </h3>
            <table className="w-full min-w-[540px] text-left text-xs">
              <thead className="border-b border-white/[0.07] text-slate-400">
                <tr>
                  <th className="py-2.5 pr-4 font-semibold">Feature</th>
                  {planList.map((p) => (
                    <th className="py-2.5 px-3 text-center font-bold text-white" key={p.id}>{p.name}</th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.05] text-slate-300">
                <tr>
                  <td className="py-3 pr-4">All Premium Movies, Series, Live TV &amp; Sports</td>
                  {planList.map((p) => (
                    <td className="py-3 px-3 text-center text-emerald-400" key={p.id}>✓</td>
                  ))}
                </tr>
                <tr>
                  <td className="py-3 pr-4">Max Video Quality</td>
                  {planList.map((p) => (
                    <td className="py-3 px-3 text-center font-semibold text-white" key={p.id}>
                      {p.maxVideoQuality || p.quality}
                    </td>
                  ))}
                </tr>
                <tr>
                  <td className="py-3 pr-4">Simultaneous Screens</td>
                  {planList.map((p) => (
                    <td className="py-3 px-3 text-center font-semibold text-white" key={p.id}>
                      {p.maxScreens || p.devices}
                    </td>
                  ))}
                </tr>
                <tr>
                  <td className="py-3 pr-4">Ad-Free Streaming</td>
                  {planList.map((p) => (
                    <td className="py-3 px-3 text-center" key={p.id}>
                      {p.adsFree ? <span className="text-emerald-400">✓</span> : <span className="text-slate-500">Ads included</span>}
                    </td>
                  ))}
                </tr>
                <tr>
                  <td className="py-3 pr-4">Offline Downloads</td>
                  {planList.map((p) => (
                    <td className="py-3 px-3 text-center" key={p.id}>
                      {p.downloadsAllowed ? <span className="text-emerald-400">✓</span> : <span className="text-slate-500">—</span>}
                    </td>
                  ))}
                </tr>
              </tbody>
            </table>
          </div>
        </>
      )}

      <RazorpayPaymentModal
        activeSubscription={activeSubscription}
        billingCycle={effectiveCycle}
        changeTiming={changeTiming}
        mode="SUBSCRIPTION"
        onClose={() => setCheckoutPlan(null)}
        onVerified={(res) => {
          onSubscriptionVerified?.(res)
          onSubscribe?.(res)
        }}
        open={Boolean(checkoutPlan)}
        plan={checkoutPlan}
      />
        </div>
      </section>
    </div>
  )
}
