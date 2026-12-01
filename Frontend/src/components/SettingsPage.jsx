import { useState } from 'react'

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
    id: 'notifications',
    title: 'Recommendations and updates',
    description: 'Get updates about new releases and picks for you.',
  },
  {
    id: 'dataSaver',
    title: 'Data saver',
    description: 'Use less data when streaming on mobile networks.',
  },
]

function SettingsPage() {
  const [preferences, setPreferences] = useState(initialPreferences)

  function togglePreference(id) {
    setPreferences((current) => ({ ...current, [id]: !current[id] }))
  }

  return (
    <div className="grid gap-5 lg:grid-cols-[minmax(0,0.8fr)_minmax(0,1.2fr)]">
      <section className="h-fit rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5 sm:p-6">
        <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-slate-500">
          Your profile
        </p>
        <div className="mt-5 flex items-center gap-4">
          <div className="grid h-14 w-14 place-items-center rounded-full bg-gradient-to-br from-blue-500 to-violet-600 text-lg font-bold text-white">
            V
          </div>
          <div>
            <h2 className="text-base font-bold text-white">Varisa Chandrabose</h2>
            <p className="mt-1 text-xs text-slate-400">varisa@gmail.com</p>
          </div>
        </div>
        <div className="mt-6 flex items-center justify-between rounded-xl border border-blue-400/15 bg-blue-500/[0.08] px-4 py-3">
          <div>
            <p className="text-xs font-semibold text-white">Premium plan</p>
            <p className="mt-1 text-[10px] text-slate-400">Your subscription is active</p>
          </div>
          <span className="rounded-full bg-blue-500/20 px-2.5 py-1 text-[9px] font-bold text-blue-300">
            PREMIUM
          </span>
        </div>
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
                aria-checked={preferences[item.id]}
                aria-label={item.title}
                className={`relative h-6 w-11 shrink-0 rounded-full transition ${
                  preferences[item.id] ? 'bg-blue-500' : 'bg-slate-700'
                }`}
                onClick={() => togglePreference(item.id)}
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
    </div>
  )
}

export default SettingsPage
