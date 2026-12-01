import { useEffect, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import SubscriptionPlans from './SubscriptionPlans.jsx'

const initialPreferences = {
  autoplay: true,
  notifications: true,
  dataSaver: false,
}

const preferenceItems = [
  {
    id: 'autoplay',
    title: 'Autoplay previews',
    description: 'Play previews automatically while browsing.',
  },
  {
    id: 'autoplayNextEpisode',
    title: 'Autoplay next episode',
    description: 'Automatically play the next episode when the current episode ends.',
  },
  {
    id: 'notifications',
    title: 'Email notifications',
    description: 'Receive account, billing, new-release, and recommendation updates.',
  },
  {
    id: 'dataSaver',
    title: 'Data saver',
    description: 'Use less data when streaming on mobile networks.',
  },
]

function SettingsPage({
  user,
  subscription,
  plans,
  autoplayNextEpisode,
  preferences: initialPrefs,
  onPreferencesChange,
  onAutoplayNextEpisodeChange,
  onSubscribe,
}) {
  const [localPreferences, setLocalPreferences] = useState(initialPrefs || initialPreferences)
  const [showPlans, setShowPlans] = useState(false)
  const preferences = initialPrefs || localPreferences
  const displayName = user?.name || 'Varisa Chandrabose'
  const displayEmail = user?.email || 'varisa@gmail.com'
  const avatarInitial = displayName.trim().charAt(0).toUpperCase() || 'V'
  const planName = subscription?.name || user?.membership || user?.plan || 'FREE'
  const isActiveSub = Boolean(subscription) || (planName && planName.toUpperCase() !== 'FREE')
  const expiryTimestamp = Number(subscription?.expiresAt)
  const expiryDate = Number.isFinite(expiryTimestamp) && expiryTimestamp > 0
    ? new Date(expiryTimestamp).toLocaleDateString()
    : null

  useEffect(() => {
    if (!getAuthToken()) return undefined
    let cancelled = false
    cineflickApi.getPreferences()
      .then((res) => {
        if (!cancelled && res) {
          setLocalPreferences(res)
          onPreferencesChange?.(res)
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [onPreferencesChange])

  function togglePreference(id) {
    const next = { ...preferences, [id]: !preferences[id] }
    setLocalPreferences(next)
    onPreferencesChange?.(next)
    if (getAuthToken()) {
      cineflickApi.updatePreferences(next).catch(() => {})
    }
  }

  return (
    <div className="grid gap-5 lg:grid-cols-[minmax(0,0.8fr)_minmax(0,1.2fr)]">
      <section className="h-fit rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5 sm:p-6">
        <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-slate-500">
          Your profile
        </p>
        <div className="mt-5 flex items-center gap-4">
          <div className="grid h-14 w-14 place-items-center rounded-full bg-gradient-to-br from-blue-500 to-violet-600 text-lg font-bold text-white">
            {avatarInitial}
          </div>
          <div>
            <h2 className="text-base font-bold text-white">{displayName}</h2>
            <p className="mt-1 text-xs text-slate-400">{displayEmail}</p>
          </div>
        </div>
        <div className="mt-6 flex items-center justify-between rounded-xl border border-blue-400/15 bg-blue-500/[0.08] px-4 py-3">
          <div>
            <p className="text-xs font-semibold text-white">{planName} plan</p>
            <p className="mt-1 text-[10px] text-slate-400">
              {isActiveSub ? 'Your subscription is active' : 'Upgrade anytime for full access'}
            </p>
          </div>
          <span className="rounded-full bg-blue-500/20 px-2.5 py-1 text-[9px] font-bold text-blue-300">
            {planName.toUpperCase()}
          </span>
        </div>
        {isActiveSub ? (
          <div className="mt-4 rounded-xl border border-white/[0.07] px-4 py-3">
            <p className="text-xs font-semibold text-white">Subscription details</p>
            {subscription?.price && (
              <p className="mt-2 text-[10px] text-slate-400">
                Price: {subscription.price}{subscription.period || ''}
              </p>
            )}
            {subscription?.paymentMethod && (
              <p className="mt-1 text-[10px] text-slate-400">
                Payment method: {subscription.paymentMethod}
              </p>
            )}
            {expiryDate && (
              <p className="mt-1 text-[10px] text-slate-400">
                Renews or expires: {expiryDate}
              </p>
            )}
          </div>
        ) : (
          <button
            className="mt-4 w-full rounded-xl bg-blue-500 px-4 py-3 text-xs font-bold text-white transition hover:bg-blue-400"
            onClick={() => setShowPlans(true)}
            type="button"
          >
            View subscription plans
          </button>
        )}
      </section>

      <section className="rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5 sm:p-6">
        <div className="mb-2">
          <h2 className="text-sm font-bold text-white">Viewing preferences</h2>
          <p className="mt-1 text-[11px] text-slate-500">
            Personalize how Cineflick works for you.
          </p>
        </div>
        <div className="divide-y divide-white/[0.06]">
          {preferenceItems.map((item) => (
            <div className="flex items-center justify-between gap-5 py-4" key={item.id}>
              <div>
                <p className="text-xs font-semibold text-slate-200">{item.title}</p>
                <p className="mt-1 text-[10px] leading-5 text-slate-500">{item.description}</p>
              </div>
              <button
                aria-checked={item.id === 'autoplayNextEpisode' ? autoplayNextEpisode : preferences[item.id]}
                aria-label={item.title}
                className={`relative h-6 w-11 shrink-0 rounded-full transition ${
                  preferences[item.id] ? 'bg-blue-500' : 'bg-slate-700'
                }`}
                onClick={() => item.id === 'autoplayNextEpisode'
                  ? onAutoplayNextEpisodeChange?.(!autoplayNextEpisode)
                  : togglePreference(item.id)}
                role="switch"
                type="button"
              >
                <span
                  className={`absolute top-1 h-4 w-4 rounded-full bg-white transition-all ${
                    preferences[item.id] ? 'left-6' : 'left-1'
                  }`}
                />
              </button>
            </div>
          ))}
        </div>
      </section>
      {!isActiveSub && showPlans && (
        <div className="lg:col-span-2">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-sm font-bold text-white">Choose a subscription</h2>
            <button
              className="rounded-lg border border-white/10 px-3 py-2 text-[11px] font-semibold text-slate-300 transition hover:border-white/25 hover:text-white"
              onClick={() => setShowPlans(false)}
              type="button"
            >
              Close
            </button>
          </div>
          <SubscriptionPlans plans={plans} activeSubscription={subscription} onSubscribe={onSubscribe} />
        </div>
      )}
    </div>
  )
}

export default SettingsPage
