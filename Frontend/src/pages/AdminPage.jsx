import { useEffect, useState } from 'react'
import { cineflickApi, getAuthToken, setAuthToken } from '../api/cineflickApi.js'
import AdminPanel from '../components/AdminPanel.jsx'
import Icon from '../components/Icon.jsx'

function AdminPage({ onBack }) {
  const [checking, setChecking] = useState(() => Boolean(getAuthToken()))
  const [adminUser, setAdminUser] = useState(null)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    const token = getAuthToken()
    if (!token) {
      return undefined
    }
    let cancelled = false
    cineflickApi.me()
      .then((res) => {
        if (cancelled) return
        if (res?.user?.role?.toUpperCase() === 'ADMIN') {
          setAdminUser(res.user)
        }
      })
      .catch(() => {})
      .finally(() => {
        if (!cancelled) setChecking(false)
      })
    return () => { cancelled = true }
  }, [])

  async function handleAdminLogin(e) {
    e.preventDefault()
    setError('')
    setSubmitting(true)
    try {
      const res = await cineflickApi.login({ email: email.trim(), password })
      if (!res?.user || res.user.role?.toUpperCase() !== 'ADMIN') {
        setError('This account does not have Administrator permissions.')
        setSubmitting(false)
        return
      }
      setAuthToken(res.token)
      setAdminUser(res.user)
    } catch (err) {
      setError(err?.message || 'Invalid credentials')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="min-h-screen bg-midnight-950 px-5 pb-12 text-white sm:px-8">
      <header className="mx-auto flex h-16 max-w-[1400px] items-center justify-between border-b border-white/[0.07]">
        <button
          className="flex items-center gap-2 text-sm font-semibold text-slate-300 transition hover:text-white"
          onClick={onBack}
          type="button"
        >
          <Icon name="chevronLeft" className="h-4 w-4" />
          Back to Cineflick
        </button>
        {adminUser && (
          <span className="text-xs text-slate-400">
            Signed in as <strong className="text-white">{adminUser.email}</strong>
          </span>
        )}
      </header>
      <main className="mx-auto max-w-[1400px] pt-8 sm:pt-12">
        <p className="text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">
          Administration
        </p>
        <h1 className="mb-6 mt-2 text-3xl font-black tracking-tight sm:text-4xl">
          Management workspace
        </h1>

        {checking ? (
          <div className="rounded-2xl border border-white/[0.08] bg-midnight-900 p-8 text-center text-sm text-slate-400">
            Verifying administrator session...
          </div>
        ) : adminUser ? (
          <AdminPanel />
        ) : (
          <div className="mx-auto max-w-md rounded-2xl border border-white/[0.08] bg-midnight-900 p-6 shadow-2xl sm:p-8">
            <h2 className="text-lg font-bold text-white">Administrator Sign In</h2>
            <p className="mt-1 text-xs text-slate-400">
              Only admin accounts can upload movies, manage audio/subtitle tracks, or modify content.
            </p>
            {error && (
              <p className="mt-4 rounded-xl border border-red-500/30 bg-red-500/10 px-3 py-2 text-xs text-red-300">
                {error}
              </p>
            )}
            <form className="mt-5 space-y-4" onSubmit={handleAdminLogin}>
              <label className="grid gap-1.5 text-xs font-semibold text-slate-300">
                Admin email
                <input
                  className="h-11 rounded-xl border border-white/10 bg-white/[0.04] px-3 text-sm text-white outline-none focus:border-red-500/60"
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="admin@example.com"
                  required
                  type="email"
                  value={email}
                />
              </label>
              <label className="grid gap-1.5 text-xs font-semibold text-slate-300">
                Password
                <input
                  className="h-11 rounded-xl border border-white/10 bg-white/[0.04] px-3 text-sm text-white outline-none focus:border-red-500/60"
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter admin password"
                  required
                  type="password"
                  value={password}
                />
              </label>
              <button
                className="w-full rounded-xl bg-red-600 py-3 text-sm font-bold text-white transition hover:bg-red-500 disabled:opacity-60"
                disabled={submitting}
                type="submit"
              >
                {submitting ? 'Signing in...' : 'Sign in to Admin Workspace'}
              </button>
            </form>
          </div>
        )}
      </main>
    </div>
  )
}

export default AdminPage
