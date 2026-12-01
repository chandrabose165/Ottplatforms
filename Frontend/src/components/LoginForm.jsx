import { useState } from 'react'
import { cineflickApi, setAuthToken } from '../api/cineflickApi.js'
import Icon from './Icon.jsx'

function InputField({ label, name, type = 'text', placeholder, value, onChange, error, icon }) {
  const [show, setShow] = useState(false)
  const isPassword = type === 'password'

  return (
    <div>
      <label className="mb-1.5 block text-xs font-semibold text-slate-400">
        {label}
      </label>
      <div className={`flex items-center gap-2.5 rounded-xl border bg-white/[0.05] px-4 py-3 transition-all focus-within:border-blue-500/70 focus-within:bg-white/[0.08] focus-within:shadow-[0_0_0_3px_rgba(239,68,68,0.2)] ${
        error ? 'border-red-500/60' : 'border-white/[0.1]'
      }`}>
        {icon && <Icon name={icon} className="h-4 w-4 shrink-0 text-slate-500" />}
        <input
          name={name}
          type={isPassword && show ? 'text' : type}
          placeholder={placeholder}
          value={value}
          onChange={onChange}
          autoComplete={isPassword ? 'current-password' : name}
          className="flex-1 bg-transparent text-sm text-white placeholder-slate-600 outline-none"
        />
        {isPassword && (
          <button
            type="button"
            tabIndex={-1}
            onClick={() => setShow((v) => !v)}
            className="text-slate-600 transition hover:text-slate-300"
          >
            <Icon name={show ? 'close' : 'info'} className="h-4 w-4" />
          </button>
        )}
      </div>
      {error && (
        <p className="mt-1.5 flex items-center gap-1 text-[11px] text-red-400">
          <Icon name="info" className="h-3 w-3" />
          {error}
        </p>
      )}
    </div>
  )
}

function LoginForm({ onLogin, onSwitch }) {
  const [form, setForm] = useState({ email: '', password: '' })
  const [errors, setErrors] = useState({})
  const [remember, setRemember] = useState(false)
  const [loading, setLoading] = useState(false)
  const [success, setSuccess] = useState(false)
  const [apiError, setApiError] = useState('')
  const [showReset, setShowReset] = useState(false)
  const [resetForm, setResetForm] = useState({ email: '', code: '', newPassword: '', generatedCode: '', status: '' })

  async function handleForgotSubmit(e) {
    e.preventDefault()
    setApiError('')
    const targetEmail = (resetForm.email || form.email).trim()
    if (!targetEmail) {
      setApiError('Enter your email address to reset password.')
      return
    }
    try {
      const res = await cineflickApi.forgotPassword({ email: targetEmail })
      setResetForm((prev) => ({
        ...prev,
        email: targetEmail,
        generatedCode: res.resetCode || '',
        code: res.resetCode || '',
        status: res.message || 'Reset code generated.',
      }))
    } catch (error) {
      setApiError(error.message || 'Could not generate reset code.')
    }
  }

  async function handleResetPassword(e) {
    e.preventDefault()
    setApiError('')
    try {
      const res = await cineflickApi.resetPassword({
        email: resetForm.email.trim(),
        resetCode: resetForm.code.trim(),
        newPassword: resetForm.newPassword,
      })
      setShowReset(false)
      setForm((prev) => ({ ...prev, email: resetForm.email, password: '' }))
      setResetForm({ email: '', code: '', newPassword: '', generatedCode: '', status: res.message || 'Password updated.' })
    } catch (error) {
      setApiError(error.message || 'Unable to reset password.')
    }
  }

  async function handleSocialLogin(provider) {
    setLoading(true)
    setApiError('')
    try {
      const authData = await cineflickApi.oauthLogin({ provider })
      setAuthToken(authData.token)
      setLoading(false)
      setSuccess(true)
      setTimeout(() => onLogin(authData), 400)
    } catch (error) {
      setLoading(false)
      setApiError(error.message || `Unable to continue with ${provider}.`)
    }
  }

  function update(e) {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }))
    setErrors((er) => ({ ...er, [e.target.name]: '' }))
    setApiError('')
  }

  function validate() {
    const e = {}
    if (!form.email.trim()) e.email = 'Email is required'
    else if (!/\S+@\S+\.\S+/.test(form.email)) e.email = 'Enter a valid email'
    if (!form.password) e.password = 'Password is required'
    else if (form.password.length < 6) e.password = 'At least 6 characters'
    return e
  }

  async function handleSubmit(e) {
    e.preventDefault()
    const errs = validate()
    if (Object.keys(errs).length) { setErrors(errs); return }
    setLoading(true)
    setApiError('')
    try {
      const authData = await cineflickApi.login({
        email: form.email.trim(),
        password: form.password,
        remember,
      })
      setAuthToken(authData.token)
      setLoading(false)
      setSuccess(true)
      setTimeout(() => onLogin(authData), 500)
    } catch (error) {
      setLoading(false)
      if (error.errors) {
        setErrors((prev) => ({ ...prev, ...error.errors }))
      }
      setApiError(error.message || 'Unable to sign in. Please check your credentials.')
    }
  }

  if (success) {
    return (
      <div className="flex flex-col items-center gap-4 py-8 text-center">
        <div className="grid h-16 w-16 place-items-center rounded-full bg-green-500/20 text-green-400">
          <Icon name="check" className="h-8 w-8" />
        </div>
        <p className="text-lg font-bold text-white">Welcome back!</p>
        <p className="text-sm text-slate-500">Redirecting to your dashboard…</p>
      </div>
    )
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-5">
      <div>
        <h2 className="text-xl font-black text-white">Welcome back 👋</h2>
        <p className="mt-1 text-xs text-slate-500">Sign in to continue watching</p>
      </div>

      <InputField
        label="Email Address"
        name="email"
        type="email"
        placeholder="you@example.com"
        value={form.email}
        onChange={update}
        error={errors.email}
        icon="user"
      />

      <InputField
        label="Password"
        name="password"
        type="password"
        placeholder="••••••••"
        value={form.password}
        onChange={update}
        error={errors.password}
        icon="shield"
      />

      {/* Remember + Forgot */}
      <div className="flex items-center justify-between">
        <label className="flex cursor-pointer items-center gap-2.5">
          <div
            onClick={() => setRemember((v) => !v)}
            className={`flex h-4 w-4 items-center justify-center rounded border transition ${
              remember
                ? 'border-blue-500 bg-blue-500'
                : 'border-white/20 bg-white/[0.05]'
            }`}
          >
            {remember && <Icon name="check" className="h-2.5 w-2.5 text-white" />}
          </div>
          <span className="text-xs text-slate-400">Remember me</span>
        </label>
        <button
          type="button"
          onClick={() => {
            setApiError('')
            setResetForm((prev) => ({ ...prev, email: form.email || prev.email, generatedCode: '', status: '' }))
            setShowReset((v) => !v)
          }}
          className="text-xs font-semibold text-blue-400 transition hover:text-blue-300"
        >
          {showReset ? 'Back to sign in' : 'Forgot password?'}
        </button>
      </div>

      {showReset && (
        <div className="space-y-3 rounded-2xl border border-white/10 bg-white/[0.04] p-4">
          <p className="text-xs font-bold text-white">Reset Password</p>
          <input
            type="email"
            placeholder="Account email"
            value={resetForm.email}
            onChange={(e) => setResetForm((p) => ({ ...p, email: e.target.value }))}
            className="h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-xs text-white outline-none focus:border-blue-500/70"
          />
          {!resetForm.generatedCode ? (
            <button
              type="button"
              onClick={handleForgotSubmit}
              className="w-full rounded-xl bg-blue-500/80 py-2 text-xs font-bold text-white transition hover:bg-blue-500"
            >
              Send Reset Code
            </button>
          ) : (
            <>
              <p className="text-[11px] text-green-300">
                {resetForm.status} Code: <span className="font-bold">{resetForm.generatedCode}</span>
              </p>
              <input
                type="text"
                placeholder="6-digit reset code"
                value={resetForm.code}
                onChange={(e) => setResetForm((p) => ({ ...p, code: e.target.value }))}
                className="h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-xs text-white outline-none focus:border-blue-500/70"
              />
              <input
                type="password"
                placeholder="New password (min. 6 chars)"
                value={resetForm.newPassword}
                onChange={(e) => setResetForm((p) => ({ ...p, newPassword: e.target.value }))}
                className="h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-xs text-white outline-none focus:border-blue-500/70"
              />
              <button
                type="button"
                onClick={handleResetPassword}
                className="w-full rounded-xl bg-blue-500 py-2 text-xs font-bold text-white transition hover:bg-blue-400"
              >
                Update Password
              </button>
            </>
          )}
        </div>
      )}

      {/* Submit */}
      {apiError && (
        <p className="flex items-center gap-1.5 rounded-xl border border-red-500/30 bg-red-500/10 px-3 py-2 text-xs text-red-300">
          <Icon name="info" className="h-3.5 w-3.5 shrink-0" />
          {apiError}
        </p>
      )}
      <button
        type="submit"
        disabled={loading}
        className="relative flex h-12 w-full items-center justify-center gap-2.5 overflow-hidden rounded-xl bg-blue-500 text-sm font-bold text-white shadow-lg shadow-blue-900/40 transition hover:bg-blue-400 active:scale-[0.98] disabled:opacity-70"
      >
        {loading ? (
          <>
            <span className="h-4 w-4 animate-spin rounded-full border-2 border-white/30 border-t-white" />
            Signing in…
          </>
        ) : (
          <>
            <Icon name="play" className="h-4 w-4" />
            Sign In to Cineflick
          </>
        )}
        {/* shimmer */}
        <span className="absolute inset-0 -translate-x-full animate-[shimmer_2.5s_ease-in-out_infinite] bg-gradient-to-r from-transparent via-white/10 to-transparent" />
      </button>

      {/* Divider */}
      <div className="relative flex items-center gap-3">
        <div className="h-px flex-1 bg-white/[0.08]" />
        <span className="text-[10px] font-medium text-slate-600">OR CONTINUE WITH</span>
        <div className="h-px flex-1 bg-white/[0.08]" />
      </div>

      {/* Social buttons */}
      <div className="grid grid-cols-2 gap-3">
        {[
          { label: 'Google', color: 'hover:border-red-500/40 hover:text-red-300' },
          { label: 'GitHub', color: 'hover:border-slate-400/40 hover:text-slate-200' },
        ].map((s) => (
          <button
            key={s.label}
            type="button"
            disabled={loading}
            onClick={() => handleSocialLogin(s.label)}
            className={`flex h-10 items-center justify-center gap-2 rounded-xl border border-white/[0.1] bg-white/[0.04] text-xs font-semibold text-slate-400 transition ${s.color}`}
          >
            {s.label}
          </button>
        ))}
      </div>

      <p className="text-center text-xs text-slate-500">
        New to Cineflick?{' '}
        <button
          type="button"
          onClick={onSwitch}
          className="font-bold text-blue-400 transition hover:text-blue-300"
        >
          Create account →
        </button>
      </p>

      <style>{`
        @keyframes shimmer {
          0%   { transform: translateX(-100%); }
          100% { transform: translateX(200%); }
        }
      `}</style>
    </form>
  )
}

export default LoginForm
