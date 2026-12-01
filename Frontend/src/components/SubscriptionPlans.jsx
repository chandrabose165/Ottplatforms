import { useState } from 'react'
import Icon from './Icon.jsx'
import { subscriptionPlans as defaultPlans } from '../data/catalog.js'

function SubscriptionPlans({ plans = defaultPlans, activeSubscription, onSubscribe }) {
  const planList = plans?.length ? plans : defaultPlans
  const [checkoutPlan, setCheckoutPlan] = useState(null)
  const [paymentMethod, setPaymentMethod] = useState('UPI')

  function confirmSubscribe() {
    if (!checkoutPlan) return
    onSubscribe?.(checkoutPlan, paymentMethod)
    setCheckoutPlan(null)
  }

  return (
    <section className="mb-10">
      <div className="mb-6 text-center">
        <div className="mb-2 flex items-center justify-center gap-2">
          <Icon name="crown" className="h-5 w-5 text-blue-400" />
          <h2 className="text-xl font-black text-white">Subscription Plans</h2>
        </div>
        <p className="text-sm text-slate-500">Choose Your Plan</p>
      </div>

      <div className="grid gap-4 sm:grid-cols-3">
        {planList.map((plan) => (
          <div
            key={plan.id}
            className={`relative overflow-hidden rounded-2xl border p-6 transition-transform hover:-translate-y-1 ${
              plan.highlight
                ? 'border-blue-500/60 bg-gradient-to-b from-blue-600/30 to-blue-900/20 shadow-lg shadow-blue-900/30'
                : 'border-white/[0.08] bg-white/[0.03]'
            }`}
          >
            {plan.badge && (
              <div className="absolute right-4 top-4">
                <span className="rounded-full bg-blue-500 px-2.5 py-1 text-[9px] font-bold uppercase tracking-widest text-white shadow-md">
                  {plan.badge}
                </span>
              </div>
            )}

            <p className={`text-sm font-semibold ${plan.highlight ? 'text-blue-300' : 'text-slate-400'}`}>
              {plan.name}
            </p>
            <div className="mt-3 flex items-end gap-1">
              <span className="text-3xl font-black text-white">{plan.price}</span>
              <span className="mb-1 text-xs text-slate-500">{plan.period}</span>
            </div>

            <div className="my-4 h-px bg-white/[0.07]" />

            <ul className="space-y-2">
              {plan.features.map((f) => (
                <li key={f} className="flex items-center gap-2 text-xs text-slate-400">
                  <Icon name="check" className={`h-3.5 w-3.5 ${plan.highlight ? 'text-blue-400' : 'text-green-400'}`} />
                  {f}
                </li>
              ))}
            </ul>

            <button
              onClick={() => setCheckoutPlan(plan)}
              type="button"
              className={`mt-6 w-full rounded-full py-2.5 text-sm font-bold transition active:scale-95 ${
                plan.highlight
                  ? 'bg-blue-500 text-white hover:bg-blue-400'
                  : 'border border-white/15 bg-white/[0.06] text-white hover:bg-white/10'
              }`}
            >
              {activeSubscription?.id === plan.id ? 'Current Plan' : 'Subscribe'}
            </button>
          </div>
        ))}
      </div>

      {checkoutPlan && (
        <div
          aria-modal="true"
          className="fixed inset-0 z-50 grid place-items-center bg-black/75 p-4 backdrop-blur-sm"
          onClick={() => setCheckoutPlan(null)}
          role="dialog"
        >
          <div
            className="w-full max-w-md rounded-2xl border border-white/10 bg-[#111116] p-6 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <p className="text-[10px] font-bold uppercase tracking-[0.2em] text-blue-400">Subscription Checkout</p>
            <h3 className="mt-2 text-xl font-black text-white">Subscribe to {checkoutPlan.name}</h3>
            <p className="mt-1 text-xs text-slate-400">{checkoutPlan.price}{checkoutPlan.period} · {checkoutPlan.quality} · {checkoutPlan.devices}</p>
            <div className="mt-4 grid grid-cols-3 gap-2">
              {['UPI', 'Card', 'Wallet'].map((method) => (
                <button
                  key={method}
                  onClick={() => setPaymentMethod(method)}
                  type="button"
                  className={`rounded-lg border py-2 text-xs font-semibold transition ${
                    paymentMethod === method
                      ? 'border-blue-500 bg-blue-500/15 text-white'
                      : 'border-white/10 text-slate-400 hover:border-white/25'
                  }`}
                >
                  {method}
                </button>
              ))}
            </div>
            <div className="mt-5 flex gap-3">
              <button
                className="flex-1 rounded-xl border border-white/10 py-2.5 text-xs font-semibold text-slate-300 hover:bg-white/[0.05]"
                onClick={() => setCheckoutPlan(null)}
                type="button"
              >
                Cancel
              </button>
              <button
                className="flex-1 rounded-xl bg-blue-500 py-2.5 text-xs font-bold text-white hover:bg-blue-400"
                onClick={confirmSubscribe}
                type="button"
              >
                Activate {checkoutPlan.price}
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  )
}

export default SubscriptionPlans
