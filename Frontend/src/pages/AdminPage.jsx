import { useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import AdminPanel from '../components/AdminPanel.jsx'
import Icon from '../components/Icon.jsx'

const demoCredentials = {
  email: 'cineflix@gmail.com',
  password: 'cineflick123',
}

function AdminPage({ isAdmin, user, checkingSession, onAdminLogin, onLogout, onBack }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [loginError, setLoginError] = useState('')
  const [loginLoading, setLoginLoading] = useState(false)
  const [copyStatus, setCopyStatus] = useState('')

  async function copyDemoCredential(label, value) {
    if (!navigator.clipboard?.writeText) {
      setCopyStatus('Clipboard access is unavailable in this browser.')
      return
    }

    try {
      await navigator.clipboard.writeText(value)
      setCopyStatus(`${label} copied.`)
    } catch (error) {
      setCopyStatus(`Could not copy ${label.toLowerCase()}: ${error?.message || 'clipboard access denied.'}`)
    }
  }

  async function handleLogin(event) {
    event.preventDefault()
    setLoginError('')
    setLoginLoading(true)
    try {
      const authSession = await cineflickApi.login({ email: email.trim(), password })
      if (authSession?.user?.role?.toUpperCase() !== 'ADMIN') {
        setLoginError('This account does not have administrator access.')
        return
      }
      onAdminLogin(authSession)
    } catch (error) {
      setLoginError(error?.message || 'Unable to sign in. Check your email and password.')
    } finally {
      setLoginLoading(false)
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
        {isAdmin && (
          <div className="flex items-center gap-3">
            <span className="hidden text-xs text-slate-400 sm:inline">{user?.email}</span>
            <button
              className="rounded-lg border border-white/10 px-3 py-2 text-xs font-semibold text-slate-300 transition hover:border-white/25 hover:text-white"
              onClick={onLogout}
              type="button"
            >
              Sign out
            </button>
          </div>
        )}
      </header>
      {isAdmin ? (
        <main className="mx-auto max-w-[1400px] pt-8 sm:pt-12">
          <p className="text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">
            Administration
          </p>
          <h1 className="mb-6 mt-2 text-3xl font-black tracking-tight sm:text-4xl">
            Management workspace
          </h1>
          <AdminPanel currentUserId={user?.id} />
        </main>
      ) : checkingSession ? (
        <main className="mx-auto max-w-md pt-24 text-center">
          <p className="text-sm text-slate-400">Checking saved administrator session...</p>
        </main>
      ) : (
        <main className="mx-auto max-w-md pt-12 sm:pt-20">
          <p className="text-center text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">
            Restricted access
          </p>
          <h1 className="mt-2 text-center text-3xl font-black tracking-tight">
            Administrator sign in
          </h1>
          <p className="mt-2 text-center text-xs text-slate-500">
            Sign in with an administrator account to open the management workspace.
          </p>
          <form
            className="mt-8 space-y-4 rounded-2xl border border-white/[0.08] bg-midnight-900 p-6"
            onSubmit={handleLogin}
          >
            <label className="grid gap-2 text-xs font-semibold text-slate-400">
              Email address
              <input
                autoComplete="username"
                className="h-11 rounded-xl border border-white/10 bg-white/[0.04] px-3 text-sm text-white outline-none focus:border-red-500/60"
                onChange={(event) => setEmail(event.target.value)}
                required
                type="email"
                value={email}
              />
            </label>
            <label className="grid gap-2 text-xs font-semibold text-slate-400">
              Password
              <input
                autoComplete="current-password"
                className="h-11 rounded-xl border border-white/10 bg-white/[0.04] px-3 text-sm text-white outline-none focus:border-red-500/60"
                onChange={(event) => setPassword(event.target.value)}
                required
                type="password"
                value={password}
              />
            </label>
            {loginError && (
              <p className="rounded-xl border border-red-500/20 bg-red-500/[0.08] p-3 text-xs text-red-200" role="alert">
                {loginError}
              </p>
            )}
            <button
              className="h-11 w-full rounded-xl bg-red-600 text-sm font-bold text-white transition hover:bg-red-500 disabled:cursor-not-allowed disabled:opacity-60"
              disabled={loginLoading}
              type="submit"
            >
              {loginLoading ? 'Signing in...' : 'Sign in to admin'}
            </button>
          </form>
          <section className="mt-4 rounded-2xl border border-white/[0.08] bg-white/[0.03] p-5">
            <h2 className="text-sm font-bold text-white">Demo credentials</h2>
            <p className="mt-1 text-[11px] text-slate-400">
              Sample values only; these are not valid sign-in credentials.
            </p>
            <div className="mt-4 space-y-3">
              {[
                ['Email', demoCredentials.email],
                ['Password', demoCredentials.password],
              ].map(([label, value]) => (
                <div className="flex items-center gap-3" key={label}>
                  <div className="min-w-0 flex-1">
                    <p className="text-[10px] font-semibold text-slate-500">{label}</p>
                    <p className="mt-1 break-all font-mono text-xs text-slate-200">{value}</p>
                  </div>
                  <button
                    aria-label={`Copy demo ${label.toLowerCase()}`}
                    className="rounded-lg border border-white/10 px-3 py-2 text-[10px] font-semibold text-slate-300 transition hover:border-white/25 hover:text-white"
                    onClick={() => copyDemoCredential(label, value)}
                    type="button"
                  >
                    Copy
                  </button>
                </div>
              ))}
            </div>
            {copyStatus && (
              <p
                className="mt-3 text-[10px] text-slate-400"
                role={copyStatus.startsWith('Could not') || copyStatus.startsWith('Clipboard') ? 'alert' : 'status'}
              >
                {copyStatus}
              </p>
            )}
          </section>
        </main>
      )}
    </div>
  )
}

export default AdminPage
