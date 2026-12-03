import { useEffect, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import Icon from './Icon.jsx'

export function AccountProfilesView({ activeProfile, onSelectProfile, onProfileDeleted }) {
  const [profiles, setProfiles] = useState([])
  const [loadError, setLoadError] = useState('')
  const [showAddProfile, setShowAddProfile] = useState(false)
  const [profileName, setProfileName] = useState('')
  const [profileAvatar, setProfileAvatar] = useState('🦊')
  const [profileError, setProfileError] = useState('')
  const [savingProfile, setSavingProfile] = useState(false)
  const [profileToDelete, setProfileToDelete] = useState(null)
  const [deleteError, setDeleteError] = useState('')
  const [deletingProfile, setDeletingProfile] = useState(false)
  const avatars = ['🦊', '🐼', '🐯', '🐸', '🦄', '🐨', '🚀', '🌟']

  useEffect(() => {
    let cancelled = false
    cineflickApi.getProfiles()
      .then((res) => {
        if (!cancelled && Array.isArray(res)) {
          setProfiles(res.filter((profile) => profile.id?.toLowerCase() !== 'family'))
        }
      })
      .catch((error) => {
        if (!cancelled) setLoadError(error?.message || 'Unable to load account profiles.')
      })
    return () => { cancelled = true }
  }, [])

  async function addProfile(event) {
    event.preventDefault()
    const label = profileName.trim()
    if (!label) {
      setProfileError('Enter a profile name.')
      return
    }

    setSavingProfile(true)
    setProfileError('')
    try {
      const profile = await cineflickApi.createProfile({ label, avatar: profileAvatar })
      if (!profile?.id) throw new Error('The server did not return the new profile.')
      setProfiles((current) => [...current.filter((item) => item.id !== profile.id), profile])
      setProfileName('')
      setProfileAvatar('🦊')
      setShowAddProfile(false)
    } catch (error) {
      setProfileError(error?.message || 'Unable to create profile.')
    } finally {
      setSavingProfile(false)
    }
  }

  async function removeProfile() {
    if (!profileToDelete) return
    setDeletingProfile(true)
    setDeleteError('')
    try {
      await cineflickApi.deleteProfile(profileToDelete.id)
      setProfiles((current) => current.filter((profile) => profile.id !== profileToDelete.id))
      if (activeProfile === profileToDelete.id) onProfileDeleted?.(profileToDelete.id)
      setProfileToDelete(null)
    } catch (error) {
      setDeleteError(error?.message || 'Unable to remove this profile.')
    } finally {
      setDeletingProfile(false)
    }
  }

  return (
    <section className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-white">Profiles</h2>
          <p className="mt-1 text-sm text-slate-400">Choose which profile to use across Cineflick.</p>
        </div>
        <button
          className="rounded-xl bg-red-600 px-4 py-2 text-xs font-bold text-white transition hover:bg-red-500"
          onClick={() => {
            setProfileError('')
            setShowAddProfile(true)
          }}
          type="button"
        >
          Add custom profile
        </button>
      </div>
      {loadError && <p className="text-sm text-red-300" role="alert">{loadError}</p>}
      {profiles.length > 0 ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {profiles.map((profile) => {
            const isActive = activeProfile === profile.id
            return (
              <article
                className={`flex items-center gap-3 rounded-2xl border p-4 transition ${
                  isActive ? 'border-red-500/60 bg-red-500/10' : 'border-white/10 bg-white/[0.03]'
                }`}
                key={profile.id}
              >
                <button
                  aria-pressed={isActive}
                  className="flex min-w-0 flex-1 items-center gap-4 rounded-xl p-1 text-left transition hover:bg-white/[0.04]"
                  onClick={() => onSelectProfile?.(profile.id)}
                  type="button"
                >
                  <span className="grid h-14 w-14 shrink-0 place-items-center rounded-full bg-white/10 text-2xl text-white">
                    {profile.avatar || <Icon className="h-6 w-6" name={profile.icon || 'user'} />}
                  </span>
                  <span className="min-w-0">
                    <span className="block truncate text-base font-bold text-white">{profile.label}</span>
                    <span className="mt-1 block text-xs text-slate-400">
                      {isActive ? 'Current profile' : profile.description || 'Personal profile'}
                    </span>
                  </span>
                </button>
                {!profile.defaultProfile && (
                  <button
                    aria-label={`Remove ${profile.label} profile`}
                    className="shrink-0 rounded-lg border border-red-500/25 px-2.5 py-2 text-[11px] font-semibold text-red-300 transition hover:border-red-400/50 hover:bg-red-500/10 hover:text-red-200"
                    onClick={() => {
                      setDeleteError('')
                      setProfileToDelete(profile)
                    }}
                    type="button"
                  >
                    Remove
                  </button>
                )}
              </article>
            )
          })}
        </div>
      ) : !loadError ? (
        <p className="rounded-2xl border border-white/10 bg-white/[0.03] p-5 text-sm text-slate-400">
          No profiles are available for this account.
        </p>
      ) : null}

      {showAddProfile && (
        <div
          aria-label="Add custom profile"
          aria-modal="true"
          className="fixed inset-0 z-50 grid place-items-center overflow-y-auto bg-black/75 p-4 backdrop-blur-sm"
          onClick={() => setShowAddProfile(false)}
          role="dialog"
        >
          <form
            className="w-full max-w-md space-y-5 rounded-3xl border border-white/10 bg-[#111116] p-6 shadow-2xl sm:p-8"
            onClick={(event) => event.stopPropagation()}
            onSubmit={addProfile}
          >
            <div>
              <p className="text-[10px] font-bold uppercase tracking-[0.22em] text-red-400">Account profile</p>
              <h3 className="mt-2 text-2xl font-black text-white">Add custom profile</h3>
            </div>
            <label className="block text-xs font-semibold text-slate-300" htmlFor="custom-profile-name">
              Profile name
              <input
                autoFocus
                className="mt-2 h-11 w-full rounded-xl border border-white/10 bg-white/[0.05] px-4 text-sm text-white outline-none transition placeholder:text-slate-500 focus:border-red-400/70"
                id="custom-profile-name"
                maxLength={24}
                onChange={(event) => {
                  setProfileName(event.target.value)
                  setProfileError('')
                }}
                placeholder="Enter a name"
                value={profileName}
              />
            </label>
            <fieldset>
              <legend className="text-xs font-semibold text-slate-300">Choose an avatar</legend>
              <div className="mt-3 grid grid-cols-4 gap-2">
                {avatars.map((avatar) => (
                  <button
                    aria-label={`Choose ${avatar} avatar`}
                    aria-pressed={profileAvatar === avatar}
                    className={`grid aspect-square place-items-center rounded-xl border text-3xl transition ${
                      profileAvatar === avatar
                        ? 'border-red-400 bg-red-500/15'
                        : 'border-white/10 bg-white/[0.04] hover:border-white/30'
                    }`}
                    key={avatar}
                    onClick={() => setProfileAvatar(avatar)}
                    type="button"
                  >
                    {avatar}
                  </button>
                ))}
              </div>
            </fieldset>
            {profileError && <p className="text-xs text-red-300" role="alert">{profileError}</p>}
            <div className="flex gap-3">
              <button
                className="flex-1 rounded-xl border border-white/10 py-3 text-sm font-semibold text-slate-300 transition hover:bg-white/[0.05]"
                disabled={savingProfile}
                onClick={() => setShowAddProfile(false)}
                type="button"
              >
                Cancel
              </button>
              <button
                className="flex-1 rounded-xl bg-red-600 py-3 text-sm font-bold text-white transition hover:bg-red-500 disabled:cursor-not-allowed disabled:opacity-60"
                disabled={savingProfile}
                type="submit"
              >
                {savingProfile ? 'Creating…' : 'Create profile'}
              </button>
            </div>
          </form>
        </div>
      )}

      {profileToDelete && (
        <div
          aria-label="Confirm profile removal"
          aria-modal="true"
          className="fixed inset-0 z-50 grid place-items-center bg-black/75 p-4 backdrop-blur-sm"
          onClick={() => {
            if (!deletingProfile) setProfileToDelete(null)
          }}
          role="dialog"
        >
          <div
            className="w-full max-w-md rounded-3xl border border-white/10 bg-[#111116] p-6 shadow-2xl sm:p-8"
            onClick={(event) => event.stopPropagation()}
          >
            <p className="text-[10px] font-bold uppercase tracking-[0.22em] text-red-400">Remove profile</p>
            <h3 className="mt-2 text-2xl font-black text-white">Remove {profileToDelete.label}?</h3>
            <p className="mt-2 text-sm leading-6 text-slate-400">
              This custom profile will be removed from your account.
            </p>
            {deleteError && <p className="mt-3 text-xs text-red-300" role="alert">{deleteError}</p>}
            <div className="mt-6 flex gap-3">
              <button
                className="flex-1 rounded-xl border border-white/10 py-3 text-sm font-semibold text-slate-300 transition hover:bg-white/[0.05]"
                disabled={deletingProfile}
                onClick={() => setProfileToDelete(null)}
                type="button"
              >
                Cancel
              </button>
              <button
                className="flex-1 rounded-xl bg-red-600 py-3 text-sm font-bold text-white transition hover:bg-red-500 disabled:cursor-not-allowed disabled:opacity-60"
                disabled={deletingProfile}
                onClick={removeProfile}
                type="button"
              >
                {deletingProfile ? 'Removing…' : 'Remove profile'}
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  )
}

export function WatchHistoryView({ profileId, onSelect }) {
  const [items, setItems] = useState([])

  useEffect(() => {
    if (!getAuthToken()) return undefined
    let cancelled = false
    cineflickApi.getHistory(profileId)
      .then((res) => {
        if (!cancelled && Array.isArray(res)) setItems(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [profileId])

  async function removeItem(mediaId) {
    setItems((prev) => prev.filter((item) => item.media?.id !== mediaId))
    cineflickApi.removeHistoryItem(mediaId, profileId).catch(() => {})
  }

  async function clearAll() {
    setItems([])
    cineflickApi.clearHistory(profileId).catch(() => {})
  }

  return (
    <section className="space-y-4">
      <div className="flex items-center justify-between">
        <p className="text-xs text-slate-400">Recently watched titles on this profile.</p>
        {items.length > 0 && (
          <button
            className="rounded-lg border border-red-500/30 px-3 py-1.5 text-xs font-semibold text-red-300 hover:bg-red-500/10"
            onClick={clearAll}
            type="button"
          >
            Clear History
          </button>
        )}
      </div>

      {items.length > 0 ? (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {items.map((entry) => entry.media && (
            <article
              className="flex items-center gap-3 rounded-2xl border border-white/[0.08] bg-white/[0.03] p-3"
              key={entry.media.id}
            >
              <img
                alt={entry.media.title}
                className="h-20 w-14 shrink-0 cursor-pointer rounded-lg object-cover"
                onClick={() => onSelect?.(entry.media)}
                src={entry.media.image}
              />
              <div className="min-w-0 flex-1">
                <button
                  className="truncate text-left text-sm font-bold text-white hover:text-blue-400"
                  onClick={() => onSelect?.(entry.media)}
                  type="button"
                >
                  {entry.media.title}
                </button>
                <p className="mt-1 text-[11px] text-slate-400">
                  {entry.watchCount} plays · {entry.progress}% watched
                </p>
                <button
                  className="mt-2 text-[11px] font-semibold text-red-300 hover:text-red-200"
                  onClick={() => removeItem(entry.media.id)}
                  type="button"
                >
                  Remove
                </button>
              </div>
            </article>
          ))}
        </div>
      ) : (
        <div className="grid min-h-48 place-items-center rounded-2xl border border-dashed border-white/10 text-sm text-slate-500">
          No watch history recorded yet. Play a movie or show to see it here.
        </div>
      )}
    </section>
  )
}

export function DownloadsView({ onSelect }) {
  const [downloads, setDownloads] = useState([])

  useEffect(() => {
    if (!getAuthToken()) return undefined
    let cancelled = false
    cineflickApi.getDownloads()
      .then((res) => {
        if (!cancelled && Array.isArray(res)) setDownloads(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  async function removeDownload(mediaId) {
    setDownloads((prev) => prev.filter((item) => item.mediaId !== mediaId))
    cineflickApi.removeDownload(mediaId).catch(() => {})
  }

  return (
    <section>
      {downloads.length > 0 ? (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {downloads.map((d) => (
            <article
              className="flex items-center gap-3 rounded-2xl border border-white/[0.08] bg-white/[0.03] p-3"
              key={d.id || d.mediaId}
            >
              {d.media?.image && (
                <img
                  alt={d.media.title}
                  className="h-20 w-14 shrink-0 cursor-pointer rounded-lg object-cover"
                  onClick={() => onSelect?.(d.media)}
                  src={d.media.image}
                />
              )}
              <div className="min-w-0 flex-1">
                <button
                  className="truncate text-left text-sm font-bold text-white hover:text-blue-400"
                  onClick={() => d.media && onSelect?.(d.media)}
                  type="button"
                >
                  {d.media?.title || d.mediaId}
                </button>
                <p className="mt-1 text-[11px] text-slate-400">
                  {d.quality} · {d.sizeLabel} · {d.status}
                </p>
                <button
                  className="mt-2 text-[11px] font-semibold text-red-300 hover:text-red-200"
                  onClick={() => removeDownload(d.mediaId)}
                  type="button"
                >
                  Delete Download
                </button>
              </div>
            </article>
          ))}
        </div>
      ) : (
        <div className="grid min-h-48 place-items-center rounded-2xl border border-dashed border-white/10 text-sm text-slate-500">
          No offline downloads yet. Click the download button on any title to save it here.
        </div>
      )}
    </section>
  )
}

export function ParentalControlsView() {
  const [controls, setControls] = useState({
    pinEnabled: false,
    pinCode: '1234',
    maxAgeRating: 'UA 16+',
    kidsModeLocked: false,
    restrictedGenres: [],
  })
  const [serverPinLocked, setServerPinLocked] = useState(false)
  const [currentPin, setCurrentPin] = useState('')
  const [saved, setSaved] = useState(false)
  const [saveError, setSaveError] = useState('')

  useEffect(() => {
    if (!getAuthToken()) return undefined
    let cancelled = false
    cineflickApi.getParentalControls()
      .then((res) => {
        if (!cancelled && res) {
          setControls((prev) => ({ ...prev, ...res }))
          setServerPinLocked(Boolean(res.pinEnabled))
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  async function saveControls(e) {
    e.preventDefault()
    setSaved(false)
    setSaveError('')
    try {
      const updated = await cineflickApi.updateParentalControls({
        ...controls,
        currentPin: serverPinLocked ? currentPin : undefined,
      })
      if (updated) {
        setControls((prev) => ({ ...prev, ...updated }))
        setServerPinLocked(Boolean(updated.pinEnabled))
        setCurrentPin('')
        setSaved(true)
      }
    } catch (err) {
      setSaveError(err?.message || 'Unable to update parental controls')
    }
  }

  return (
    <form className="max-w-xl space-y-4 rounded-2xl border border-white/[0.08] bg-white/[0.03] p-6" onSubmit={saveControls}>
      <label className="flex cursor-pointer items-center justify-between gap-4">
        <span>
          <span className="block text-sm font-semibold text-white">Require 4-digit PIN</span>
          <span className="mt-1 block text-xs text-slate-500">Protect mature titles and profile switches.</span>
        </span>
        <input
          checked={controls.pinEnabled}
          className="h-4 w-4 accent-blue-500"
          onChange={(e) => { setControls((p) => ({ ...p, pinEnabled: e.target.checked })); setSaved(false) }}
          type="checkbox"
        />
      </label>

      {serverPinLocked && (
        <label className="block text-xs font-semibold text-amber-300">
          Current PIN (required to update locked settings)
          <input
            className="mt-1.5 h-10 w-full rounded-xl border border-amber-500/30 bg-white/[0.05] px-3 text-sm text-white outline-none"
            maxLength={6}
            onChange={(e) => { setCurrentPin(e.target.value); setSaved(false) }}
            placeholder="Enter current PIN"
            required
            type="password"
            value={currentPin}
          />
        </label>
      )}

      {controls.pinEnabled && (
        <label className="block text-xs font-semibold text-slate-300">
          PIN Code
          <input
            className="mt-1.5 h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-sm text-white outline-none"
            maxLength={6}
            onChange={(e) => { setControls((p) => ({ ...p, pinCode: e.target.value })); setSaved(false) }}
            value={controls.pinCode}
          />
        </label>
      )}

      <label className="block text-xs font-semibold text-slate-300">
        Maximum Maturity Rating
        <select
          className="mt-1.5 h-10 w-full rounded-xl border border-white/10 bg-[#1b1b22] px-3 text-xs text-white outline-none"
          onChange={(e) => { setControls((p) => ({ ...p, maxAgeRating: e.target.value })); setSaved(false) }}
          value={controls.maxAgeRating}
        >
          {['U', 'UA 7+', 'UA 13+', 'UA 16+', 'A'].map((opt) => (
            <option key={opt} value={opt}>{opt}</option>
          ))}
        </select>
      </label>

      <label className="flex cursor-pointer items-center justify-between gap-4">
        <span>
          <span className="block text-sm font-semibold text-white">Lock Kids Mode</span>
          <span className="mt-1 block text-xs text-slate-500">Keep child profiles restricted to Kids Zone.</span>
        </span>
        <input
          checked={controls.kidsModeLocked}
          className="h-4 w-4 accent-blue-500"
          onChange={(e) => { setControls((p) => ({ ...p, kidsModeLocked: e.target.checked })); setSaved(false) }}
          type="checkbox"
        />
      </label>

      <div className="flex items-center gap-3 pt-2">
        <button className="rounded-xl bg-blue-500 px-5 py-2.5 text-xs font-bold text-white hover:bg-blue-400" type="submit">
          Save Parental Controls
        </button>
        {saved && <span className="text-xs text-green-400">Saved</span>}
        {saveError && <span className="text-xs text-red-400">{saveError}</span>}
      </div>
    </form>
  )
}

export function HelpSupportView() {
  const [faqs, setFaqs] = useState([])
  const [tickets, setTickets] = useState([])
  const [form, setForm] = useState({ category: 'Playback', subject: '', message: '' })
  const [submitted, setSubmitted] = useState(false)

  useEffect(() => {
    let cancelled = false
    cineflickApi.getFaq()
      .then((res) => { if (!cancelled && Array.isArray(res)) setFaqs(res) })
      .catch(() => {})
    if (getAuthToken()) {
      cineflickApi.getSupportTickets()
        .then((res) => { if (!cancelled && Array.isArray(res)) setTickets(res) })
        .catch(() => {})
    }
    return () => { cancelled = true }
  }, [])

  async function submitTicket(e) {
    e.preventDefault()
    if (!form.subject.trim() || !form.message.trim()) return
    try {
      const created = await cineflickApi.submitSupportTicket(form)
      if (created) setTickets((prev) => [created, ...prev])
      setForm({ category: 'Playback', subject: '', message: '' })
      setSubmitted(true)
    } catch {
      // ignore if offline
    }
  }

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <section className="space-y-3">
        <h2 className="text-sm font-bold text-white">Frequently Asked Questions</h2>
        {faqs.map((faq) => (
          <article className="rounded-2xl border border-white/[0.08] bg-white/[0.03] p-4" key={faq.id}>
            <h3 className="flex items-center gap-2 text-xs font-bold text-white">
              <Icon name="info" className="h-3.5 w-3.5 text-blue-400" />
              {faq.question}
            </h3>
            <p className="mt-1.5 text-xs leading-5 text-slate-400">{faq.answer}</p>
          </article>
        ))}
      </section>

      <section className="space-y-4">
        <form className="space-y-3 rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5" onSubmit={submitTicket}>
          <h2 className="text-sm font-bold text-white">Contact Support</h2>
          <select
            className="h-10 w-full rounded-xl border border-white/10 bg-[#1b1b22] px-3 text-xs text-white outline-none"
            onChange={(e) => setForm((p) => ({ ...p, category: e.target.value }))}
            value={form.category}
          >
            {['Playback', 'Billing', 'Account', 'General'].map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>
          <input
            className="h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-xs text-white outline-none"
            onChange={(e) => { setForm((p) => ({ ...p, subject: e.target.value })); setSubmitted(false) }}
            placeholder="Subject"
            required
            value={form.subject}
          />
          <textarea
            className="min-h-24 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 py-2 text-xs text-white outline-none"
            onChange={(e) => { setForm((p) => ({ ...p, message: e.target.value })); setSubmitted(false) }}
            placeholder="Describe your issue..."
            required
            value={form.message}
          />
          <div className="flex items-center gap-3">
            <button className="rounded-xl bg-blue-500 px-5 py-2.5 text-xs font-bold text-white hover:bg-blue-400" type="submit">
              Submit Ticket
            </button>
            {submitted && <span className="text-xs text-green-400">Ticket submitted</span>}
          </div>
        </form>

        {tickets.length > 0 && (
          <div className="space-y-2">
            <h3 className="text-xs font-bold text-slate-400">Your Support Tickets</h3>
            {tickets.map((t) => (
              <div className="flex items-center justify-between rounded-xl border border-white/[0.07] bg-white/[0.02] px-4 py-3 text-xs" key={t.id}>
                <div>
                  <p className="font-semibold text-white">{t.subject}</p>
                  <p className="text-[11px] text-slate-500">{t.category}</p>
                </div>
                <span className="rounded-full bg-blue-500/20 px-2.5 py-0.5 text-[10px] font-bold text-blue-300">
                  {t.status}
                </span>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  )
}
