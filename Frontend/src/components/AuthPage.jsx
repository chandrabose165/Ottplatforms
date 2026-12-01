import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import LoginForm from './LoginForm.jsx'
import RegisterForm from './RegisterForm.jsx'
import Icon from './Icon.jsx'

/* Cinematic background images (Unsplash – free) */
const BG_IMAGES = [
  'https://images.unsplash.com/photo-1446776811953-b23d57bd21aa?auto=format&fit=crop&w=1920&q=85',
  'https://images.unsplash.com/photo-1536440136628-849c177e76a1?auto=format&fit=crop&w=1920&q=85',
  'https://images.unsplash.com/photo-1509347528160-9a9e33742cdb?auto=format&fit=crop&w=1920&q=85',
  'https://images.unsplash.com/photo-1419242902214-272b3f66ee7a?auto=format&fit=crop&w=1920&q=85',
]

/* Floating particle dots */
function Particles() {
  const dots = Array.from({ length: 24 }, (_, i) => i)
  return (
    <div className="pointer-events-none absolute inset-0 overflow-hidden">
      {dots.map((i) => (
        <span
          key={i}
          className="absolute rounded-full bg-blue-400/30"
          style={{
            width: `${(i * 3) % 5 + 2}px`,
            height: `${(i * 7) % 4 + 3}px`,
            left: `${(i * 4.1 + 3) % 100}%`,
            top: `${(i * 7.3 + 5) % 100}%`,
            animation: `float-up ${8 + (i % 6)}s ease-in-out ${i * 0.4}s infinite`,
            opacity: 0.4 + (i % 5) * 0.1,
          }}
        />
      ))}
    </div>
  )
}

function BrandLockup({ size = 'default' }) {
  const large = size === 'large'

  return (
    <div aria-label="Cineflick" className="flex items-center gap-3">
      <span className={`grid place-items-center rounded-xl bg-gradient-to-br from-red-500 to-orange-500 shadow-lg shadow-red-950/40 ${large ? 'h-12 w-12' : 'h-10 w-10'}`}>
        <Icon name="play" className={`${large ? 'h-5 w-5' : 'h-4 w-4'} ml-0.5 fill-white text-white`} />
      </span>
      <span className={`font-black tracking-tight text-white ${large ? 'text-2xl' : 'text-xl'}`}>
        Cine<span className="text-red-500">flick</span>
      </span>
    </div>
  )
}

function AuthPage({ onLogin, onBack, onModeChange, initialMode = 'login' }) {
  const [mode, setMode] = useState(initialMode) // 'login' | 'register'
  const [bgIndex, setBgIndex] = useState(0)
  const [showProfiles, setShowProfiles] = useState(false)
  const [authSession, setAuthSession] = useState(null)
  const [selectedProfile, setSelectedProfile] = useState('Person')
  const [customProfiles, setCustomProfiles] = useState([])
  const [showAddProfile, setShowAddProfile] = useState(false)
  const [newProfileName, setNewProfileName] = useState('')
  const [selectedAvatar, setSelectedAvatar] = useState('🦊')
  const [profileError, setProfileError] = useState('')
  const [legalModal, setLegalModal] = useState(null)

  async function openLegalPage(slug, fallbackTitle) {
    try {
      const page = await cineflickApi.getSupportPage(slug)
      setLegalModal(page)
    } catch {
      setLegalModal({ title: fallbackTitle, summary: `Cineflick ${fallbackTitle}`, sections: [] })
    }
  }

  /* Cycle backgrounds every 5 s */
  useEffect(() => {
    const id = setInterval(
      () => setBgIndex((n) => (n + 1) % BG_IMAGES.length),
      5000,
    )
    return () => clearInterval(id)
  }, [])

  function handleAuthenticated(authData) {
    setAuthSession(authData || null)
    if (Array.isArray(authData?.profiles)) {
      const defaults = new Set(['Person', 'Family', 'Kid'])
      setCustomProfiles(authData.profiles.filter((p) => !defaults.has(p.id)))
    }
    setShowProfiles(true)
  }

  function changeMode(nextMode) {
    setMode(nextMode)
    onModeChange?.(nextMode)
  }

  if (showProfiles) {
    const profiles = [
      {
        id: 'Person',
        label: 'Personal',
        description: 'Your own recommendations',
        icon: 'user',
        accent: 'from-red-500/30 to-orange-500/20',
      },
      {
        id: 'Family',
        label: 'Family',
        description: 'A shared household profile',
        icon: 'grid',
        accent: 'from-orange-500/30 to-red-500/20',
      },
      {
        id: 'Kid',
        label: 'Kids',
        description: 'Safe, kid-friendly entertainment',
        icon: 'kids',
        accent: 'from-amber-500/30 to-orange-500/20',
      },
      ...customProfiles,
    ]
    const avatars = ['🦊', '🐼', '🐯', '🐸', '🦄', '🐨', '🚀', '🌟']

    async function addProfile(event) {
      event.preventDefault()
      const name = newProfileName.trim()
      if (!name) {
        setProfileError('Enter a nickname for this profile.')
        return
      }

      try {
        const created = await cineflickApi.createProfile({ label: name, avatar: selectedAvatar })
        setCustomProfiles((current) => [...current, created])
        setSelectedProfile(created.id)
      } catch {
        const profile = {
          id: `custom-${Date.now()}`,
          label: name,
          description: 'Your personal profile',
          avatar: selectedAvatar,
          accent: 'from-red-500/30 to-orange-500/20',
        }
        setCustomProfiles((current) => [...current, profile])
        setSelectedProfile(profile.id)
      }
      setNewProfileName('')
      setProfileError('')
      setShowAddProfile(false)
    }

    return (
      <div className="auth-root relative min-h-screen overflow-hidden bg-midnight-950">
        {BG_IMAGES.map((src, i) => (
          <div
            key={src}
            className={`absolute inset-0 bg-cover bg-center transition-opacity duration-[2000ms] ${
              i === bgIndex ? 'opacity-100' : 'opacity-0'
            }`}
            style={{
              backgroundImage: `url("${src}")`,
              animation: i === bgIndex ? 'ken-burns 12s ease-in-out forwards' : 'none',
            }}
          />
        ))}
        <div className="absolute inset-0 bg-black/75" />
        <div className="absolute inset-0 bg-gradient-to-b from-midnight-950/30 via-midnight-950/70 to-midnight-950" />
        <Particles />

        <main className="relative z-10 flex min-h-screen flex-col items-center px-5 py-8 sm:px-8">
          <BrandLockup />

          <div className="my-auto w-full max-w-5xl py-10 text-center">
            <p className="mb-3 text-xs font-bold uppercase tracking-[0.35em] text-blue-300">
              Choose your profile
            </p>
            <h1 className="text-3xl font-black tracking-tight text-white sm:text-5xl">
              Who is watching?
            </h1>
            <p className="mt-3 text-sm text-slate-400">
              Pick an experience tailored to you.
            </p>

            <div className="mx-auto mt-8 grid w-full max-w-5xl gap-4 sm:grid-cols-2 lg:grid-cols-4">
              {profiles.map((profile) => {
                const isSelected = selectedProfile === profile.id
                return (
                  <button
                    key={profile.id}
                    type="button"
                    aria-pressed={isSelected}
                    onClick={() => setSelectedProfile(profile.id)}
                    className={`group relative overflow-hidden rounded-3xl border p-5 text-left transition-all duration-300 sm:p-6 ${
                      isSelected
                        ? 'scale-[1.02] border-blue-400 bg-white/[0.12] shadow-xl shadow-blue-950/40'
                        : 'border-white/10 bg-white/[0.05] hover:-translate-y-1 hover:border-white/25 hover:bg-white/[0.08]'
                    }`}
                  >
                    <div className={`absolute inset-0 bg-gradient-to-br ${profile.accent} opacity-60`} />
                    <div className="relative">
                      <div className={`grid h-20 w-20 place-items-center rounded-full border transition sm:h-24 sm:w-24 ${
                        isSelected
                          ? 'border-blue-300/60 bg-blue-500/30 text-white'
                          : 'border-white/10 bg-black/20 text-slate-300 group-hover:text-white'
                      }`}>
                        {profile.avatar ? (
                          <span aria-hidden="true" className="text-4xl sm:text-5xl">{profile.avatar}</span>
                        ) : (
                          <Icon name={profile.icon} className="h-10 w-10 sm:h-12 sm:w-12" />
                        )}
                      </div>
                      <div className="mt-5 flex items-center justify-between">
                        <h2 className="text-lg font-black text-white">{profile.label}</h2>
                        {isSelected && (
                          <span className="grid h-6 w-6 place-items-center rounded-full bg-blue-500 text-white">
                            <Icon name="check" className="h-3.5 w-3.5" />
                          </span>
                        )}
                      </div>
                      <p className="mt-1 text-xs leading-5 text-slate-400">{profile.description}</p>
                    </div>
                  </button>
                )
              })}
              <button
                className="group flex min-h-56 flex-col items-center justify-center rounded-3xl border border-dashed border-white/20 bg-black/20 p-5 text-center transition hover:border-red-400/70 hover:bg-red-500/10 sm:p-6"
                onClick={() => {
                  setProfileError('')
                  setShowAddProfile(true)
                }}
                type="button"
              >
                <span className="grid h-20 w-20 place-items-center rounded-full border border-white/15 bg-white/[0.05] text-slate-300 transition group-hover:border-red-400/50 group-hover:bg-red-500/15 group-hover:text-white sm:h-24 sm:w-24">
                  <Icon name="plus" className="h-9 w-9" />
                </span>
                <span className="mt-5 text-lg font-black text-white">Add account</span>
                <span className="mt-1 text-xs leading-5 text-slate-400">Create a profile with a nickname and avatar</span>
              </button>
            </div>

            <button
              type="button"
              onClick={() => onLogin(selectedProfile, authSession)}
              className="mt-8 h-12 w-full rounded-xl bg-blue-500 px-8 text-sm font-bold text-white shadow-lg shadow-blue-900/40 transition hover:bg-blue-400 active:scale-[0.99] sm:w-auto sm:min-w-52"
            >
              Continue to Cineflick
            </button>
          </div>
        </main>

        {showAddProfile && (
          <div
            aria-label="Add account"
            aria-modal="true"
            className="fixed inset-0 z-30 grid place-items-center overflow-y-auto bg-black/75 p-4 backdrop-blur-sm"
            onClick={() => setShowAddProfile(false)}
            role="dialog"
          >
            <form
              className="w-full max-w-md rounded-3xl border border-white/10 bg-[#111116] p-6 text-left shadow-2xl sm:p-8"
              onClick={(event) => event.stopPropagation()}
              onSubmit={addProfile}
            >
              <p className="text-[10px] font-bold uppercase tracking-[0.22em] text-red-400">New profile</p>
              <h2 className="mt-2 text-2xl font-black text-white">Who’s watching?</h2>
              <p className="mt-2 text-sm text-slate-400">Choose a nickname and an avatar for this account.</p>

              <label className="mt-6 block text-xs font-semibold text-slate-300" htmlFor="profile-nickname">
                Nickname
              </label>
              <input
                autoFocus
                className="mt-2 h-11 w-full rounded-xl border border-white/10 bg-white/[0.05] px-4 text-sm text-white outline-none transition placeholder:text-slate-500 focus:border-red-400/70"
                id="profile-nickname"
                maxLength={24}
                onChange={(event) => {
                  setNewProfileName(event.target.value)
                  setProfileError('')
                }}
                placeholder="Enter a nickname"
                value={newProfileName}
              />
              {profileError && <p className="mt-2 text-xs text-red-400">{profileError}</p>}

              <p className="mt-5 text-xs font-semibold text-slate-300">Choose an avatar</p>
              <div className="mt-3 grid grid-cols-4 gap-2">
                {avatars.map((avatar) => (
                  <button
                    aria-label={`Choose ${avatar} avatar`}
                    aria-pressed={selectedAvatar === avatar}
                    className={`grid aspect-square place-items-center rounded-xl border text-3xl transition ${
                      selectedAvatar === avatar
                        ? 'border-red-400 bg-red-500/15'
                        : 'border-white/10 bg-white/[0.04] hover:border-white/30'
                    }`}
                    key={avatar}
                    onClick={() => setSelectedAvatar(avatar)}
                    type="button"
                  >
                    {avatar}
                  </button>
                ))}
              </div>

              <div className="mt-6 flex gap-3">
                <button
                  className="flex-1 rounded-xl border border-white/10 py-3 text-sm font-semibold text-slate-300 transition hover:bg-white/[0.05]"
                  onClick={() => setShowAddProfile(false)}
                  type="button"
                >
                  Cancel
                </button>
                <button
                  className="flex-1 rounded-xl bg-red-600 py-3 text-sm font-bold text-white transition hover:bg-red-500"
                  type="submit"
                >
                  Add profile
                </button>
              </div>
            </form>
          </div>
        )}

        <style>{`
          @keyframes ken-burns {
            0% { transform: scale(1) translate(0); }
            100% { transform: scale(1.1) translate(-12px, -8px); }
          }
          @keyframes float-up {
            0%, 100% { transform: translateY(0); opacity: 0.3; }
            50% { transform: translateY(-40px); opacity: 0.7; }
          }
        `}</style>
      </div>
    )
  }

  return (
    <div className="auth-root relative min-h-screen overflow-hidden bg-midnight-950">
      <button
        className="absolute right-5 top-5 z-20 rounded-full border border-white/15 bg-black/30 px-4 py-2 text-xs font-semibold text-slate-300 backdrop-blur transition hover:border-white/30 hover:text-white sm:right-8 sm:top-7"
        onClick={onBack}
        type="button"
      >
        Back to home
      </button>

      {/* ── Animated Background Slideshow ── */}
      {BG_IMAGES.map((src, i) => (
        <div
          key={src}
          className={`absolute inset-0 bg-cover bg-center transition-opacity duration-[2000ms] ${
            i === bgIndex ? 'opacity-100' : 'opacity-0'
          }`}
          style={{
            backgroundImage: `url("${src}")`,
            animation: i === bgIndex ? 'ken-burns 12s ease-in-out forwards' : 'none',
          }}
        />
      ))}

      {/* Dark gradient overlays */}
      <div className="absolute inset-0 bg-gradient-to-r from-black/90 via-black/60 to-black/40" />
      <div className="absolute inset-0 bg-gradient-to-t from-black/95 via-transparent to-black/30" />

      {/* Blue vignette glow */}
      <div className="absolute bottom-0 left-0 h-64 w-64 rounded-full bg-blue-600/20 blur-[80px]" />
      <div className="absolute right-0 top-0 h-72 w-72 rounded-full bg-violet-600/15 blur-[90px]" />

      {/* Floating particles */}
      <Particles />

      {/* ── Main Layout ── */}
      <div className="relative z-10 flex min-h-screen">

        {/* Left branding panel */}
        <div className="hidden flex-col justify-between p-14 lg:flex lg:w-1/2">
          {/* Logo */}
          <div className="flex items-center">
            <BrandLockup size="large" />
          </div>

          {/* Centre tagline */}
          <div className="max-w-[460px]">
            <div className="mb-4 inline-flex items-center gap-2 rounded-full border border-blue-500/40 bg-blue-500/10 px-4 py-2">
              <span className="h-2 w-2 animate-pulse rounded-full bg-blue-400" />
              <span className="text-xs font-semibold text-blue-300">Stream More. Feel More.</span>
            </div>
            <h1 className="text-5xl font-black leading-tight tracking-tight text-white xl:text-6xl">
              Your Ultimate<br />
              <span className="bg-gradient-to-r from-blue-400 to-violet-400 bg-clip-text text-transparent">
                Entertainment
              </span>
              <br />Partner.
            </h1>
            <p className="mt-5 text-base leading-7 text-slate-400">
              Movies, Series, Live TV, Sports & more — all in one place.
              AI-powered recommendations tailored just for you.
            </p>

            {/* Feature pills */}
            <div className="mt-8 flex flex-wrap gap-3">
              {[
                { icon: 'zap', label: 'AI Recommendations' },
                { icon: 'download', label: 'Offline Downloads' },
                { icon: 'tv', label: '4K Streaming' },
                { icon: 'shield', label: 'Family Safe' },
              ].map((f) => (
                <div
                  key={f.label}
                  className="flex items-center gap-2 rounded-full border border-white/10 bg-white/[0.05] px-4 py-2 backdrop-blur"
                >
                  <Icon name={f.icon} className="h-3.5 w-3.5 text-blue-400" />
                  <span className="text-xs font-medium text-slate-300">{f.label}</span>
                </div>
              ))}
            </div>
          </div>

          {/* Bottom trust badges */}
          <div className="flex items-center gap-6">
            {[
              { value: '50M+', label: 'Users' },
              { value: '10K+', label: 'Titles' },
              { value: '50+', label: 'Languages' },
            ].map((s) => (
              <div key={s.label}>
                <p className="text-xl font-black text-white">{s.value}</p>
                <p className="text-xs text-slate-500">{s.label}</p>
              </div>
            ))}
          </div>
        </div>

        {/* Right form panel */}
        <div className="flex w-full items-center justify-center px-5 py-12 sm:px-10 lg:w-1/2 lg:px-16">
          <div className="w-full max-w-[420px]">

            {/* Mobile logo */}
            <div className="mb-8 flex items-center lg:hidden">
              <BrandLockup />
            </div>

            {/* Glass card */}
            <div className="overflow-hidden rounded-3xl border border-white/[0.1] bg-white/[0.05] shadow-2xl shadow-black/50 backdrop-blur-2xl">

              {/* Tab switcher */}
              <div className="flex border-b border-white/[0.08]">
                {['login', 'register'].map((m) => (
                  <button
                    key={m}
                    onClick={() => changeMode(m)}
                    className={`flex-1 py-4 text-sm font-bold capitalize tracking-wide transition-all ${
                      mode === m
                        ? 'border-b-2 border-blue-500 text-white'
                        : 'text-slate-500 hover:text-slate-300'
                    }`}
                  >
                    {m === 'login' ? 'Sign In' : 'Sign Up'}
                  </button>
                ))}
              </div>

              {/* Form area */}
              <div className="p-7 sm:p-9">
                {mode === 'login' ? (
                  <LoginForm onLogin={handleAuthenticated} onSwitch={() => changeMode('register')} />
                ) : (
                  <RegisterForm onLogin={handleAuthenticated} onSwitch={() => changeMode('login')} />
                )}
              </div>
            </div>

            {/* Footer note */}
            <p className="mt-6 text-center text-xs text-slate-600">
              By continuing you agree to our{' '}
              <button className="text-slate-400 transition hover:text-blue-400" onClick={() => openLegalPage('terms-of-service', 'Terms of Service')} type="button">
                Terms of Service
              </button>
              {' & '}
              <button className="text-slate-400 transition hover:text-blue-400" onClick={() => openLegalPage('privacy-policy', 'Privacy Policy')} type="button">
                Privacy Policy
              </button>
            </p>
          </div>
        </div>
      </div>

      {legalModal && (
        <div
          aria-modal="true"
          className="fixed inset-0 z-50 grid place-items-center bg-black/75 p-4 backdrop-blur-sm"
          onClick={() => setLegalModal(null)}
          role="dialog"
        >
          <div className="w-full max-w-md rounded-2xl border border-white/10 bg-[#111116] p-6 shadow-2xl" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 className="text-lg font-bold text-white">{legalModal.title}</h2>
                <p className="mt-1 text-xs text-slate-400">{legalModal.summary}</p>
              </div>
              <button className="text-slate-400 hover:text-white" onClick={() => setLegalModal(null)} type="button">
                <Icon name="close" className="h-4 w-4" />
              </button>
            </div>
            <ul className="mt-4 space-y-2 text-xs text-slate-300">
              {(legalModal.sections || []).map((s) => (
                <li className="rounded-lg border border-white/[0.06] bg-white/[0.03] px-3 py-2" key={s}>{s}</li>
              ))}
            </ul>
          </div>
        </div>
      )}

      {/* CSS keyframes injected via style tag */}
      <style>{`
        @keyframes ken-burns {
          0%   { transform: scale(1)    translateX(0px)   translateY(0px); }
          25%  { transform: scale(1.06) translateX(-12px) translateY(-6px); }
          50%  { transform: scale(1.1)  translateX(-24px) translateY(-12px); }
          75%  { transform: scale(1.06) translateX(-12px) translateY(-6px); }
          100% { transform: scale(1)    translateX(0px)   translateY(0px); }
        }
        @keyframes float-up {
          0%, 100% { transform: translateY(0px) scale(1);   opacity: 0.3; }
          50%       { transform: translateY(-40px) scale(1.3); opacity: 0.7; }
        }
      `}</style>
    </div>
  )
}

export default AuthPage
