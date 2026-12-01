import { useState } from 'react'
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

  function update(e) {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }))
    setErrors((er) => ({ ...er, [e.target.name]: '' }))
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
    await new Promise((r) => setTimeout(r, 1400))
    setLoading(false)
    setSuccess(true)
    setTimeout(onLogin, 800)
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
        <button type="button" className="text-xs font-semibold text-blue-400 transition hover:text-blue-300">
          Forgot password?
        </button>
      </div>

      {/* Submit */}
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
