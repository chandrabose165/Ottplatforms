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
          autoComplete={isPassword ? 'new-password' : name}
          className="flex-1 bg-transparent text-sm text-white placeholder-slate-600 outline-none"
        />
        {isPassword && (
          <button
            type="button"
            onClick={() => setShow((v) => !v)}
            aria-label={show ? 'Hide password' : 'Show password'}
            aria-pressed={show}
            className="text-slate-600 transition hover:text-slate-300 focus-visible:text-white"
          >
            <Icon name={show ? 'eyeOff' : 'eye'} className="h-4 w-4" />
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

/* Password strength meter */
function StrengthMeter({ password }) {
  const strength = !password ? 0
    : password.length >= 12 && /[A-Z]/.test(password) && /[0-9]/.test(password) && /[^A-Za-z0-9]/.test(password) ? 4
    : password.length >= 8 && /[A-Z]/.test(password) && /[0-9]/.test(password) ? 3
    : password.length >= 6 ? 2
    : 1

  const labels = ['', 'Weak', 'Fair', 'Good', 'Strong']
  const colors = ['', 'bg-red-500', 'bg-amber-400', 'bg-green-400', 'bg-green-500']

  if (!password) return null

  return (
    <div className="mt-2">
      <div className="flex gap-1">
        {[1, 2, 3, 4].map((s) => (
          <div
            key={s}
            className={`h-1 flex-1 rounded-full transition-all ${s <= strength ? colors[strength] : 'bg-white/10'}`}
          />
        ))}
      </div>
      <p className={`mt-1 text-[10px] font-semibold ${strength <= 1 ? 'text-red-400' : strength === 2 ? 'text-amber-400' : 'text-green-400'}`}>
        {labels[strength]} password
      </p>
    </div>
  )
}

function RegisterForm({ onLogin, onSwitch }) {
  const [form, setForm] = useState({ name: '', email: '', password: '', confirm: '' })
  const [errors, setErrors] = useState({})
  const [agreed, setAgreed] = useState(false)
  const [loading, setLoading] = useState(false)
  const [success, setSuccess] = useState(false)
  const [apiError, setApiError] = useState('')

  function update(e) {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }))
    setErrors((er) => ({ ...er, [e.target.name]: '' }))
    setApiError('')
  }

  function validate() {
    const e = {}
    if (!form.name.trim()) e.name = 'Full name is required'
    if (!form.email.trim()) e.email = 'Email is required'
    else if (!/\S+@\S+\.\S+/.test(form.email)) e.email = 'Enter a valid email'
    if (!form.password) e.password = 'Password is required'
    else if (form.password.length < 6) e.password = 'At least 6 characters'
    if (form.password !== form.confirm) e.confirm = 'Passwords do not match'
    if (!agreed) e.agreed = 'Please accept the terms'
    return e
  }

  async function handleSubmit(e) {
    e.preventDefault()
    const errs = validate()
    if (Object.keys(errs).length) { setErrors(errs); return }
    setLoading(true)
    setApiError('')
    try {
      const authData = await cineflickApi.register({
        name: form.name.trim(),
        email: form.email.trim(),
        password: form.password,
        confirm: form.confirm,
        agreed,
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
      setApiError(error.message || 'Unable to create account.')
    }
  }

  if (success) {
    return (
      <div className="flex flex-col items-center gap-4 py-8 text-center">
        <div className="grid h-16 w-16 place-items-center rounded-full bg-blue-500/20 text-blue-400">
          <Icon name="star" className="h-8 w-8 fill-blue-400 text-blue-400" />
        </div>
        <p className="text-lg font-black text-white">Account created! 🎉</p>
        <p className="text-sm text-slate-500">Setting up your Cineflick experience…</p>
      </div>
    )
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      <div>
        <h2 className="text-xl font-black text-white">Create your account ✨</h2>
        <p className="mt-1 text-xs text-slate-500">Create a free account and start watching previews.</p>
      </div>

      <InputField
        label="Full Name"
        name="name"
        placeholder="Varisa Chandrabose"
        value={form.name}
        onChange={update}
        error={errors.name}
        icon="user"
      />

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

      <div>
        <InputField
          label="Password"
          name="password"
          type="password"
          placeholder="Min. 6 characters"
          value={form.password}
          onChange={update}
          error={errors.password}
          icon="shield"
        />
        <StrengthMeter password={form.password} />
      </div>

      <InputField
        label="Confirm Password"
        name="confirm"
        type="password"
        placeholder="Repeat your password"
        value={form.confirm}
        onChange={update}
        error={errors.confirm}
        icon="shield"
      />

      {/* Terms checkbox */}
      <div>
        <label className="flex cursor-pointer items-start gap-2.5">
          <div
            onClick={() => { setAgreed((v) => !v); setErrors((e) => ({ ...e, agreed: '' })) }}
            className={`mt-0.5 flex h-4 w-4 shrink-0 items-center justify-center rounded border transition ${
              agreed ? 'border-blue-500 bg-blue-500' : errors.agreed ? 'border-red-500/60 bg-white/[0.05]' : 'border-white/20 bg-white/[0.05]'
            }`}
          >
            {agreed && <Icon name="check" className="h-2.5 w-2.5 text-white" />}
          </div>
          <span className="text-xs leading-5 text-slate-400">
            I agree to Cineflick's{' '}
            <span className="cursor-pointer text-blue-400 hover:text-blue-300">Terms of Service</span>
            {' & '}
            <span className="cursor-pointer text-blue-400 hover:text-blue-300">Privacy Policy</span>
          </span>
        </label>
        {errors.agreed && (
          <p className="mt-1 flex items-center gap-1 text-[11px] text-red-400">
            <Icon name="info" className="h-3 w-3" />
            {errors.agreed}
          </p>
        )}
      </div>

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
        className="relative flex h-12 w-full items-center justify-center gap-2.5 overflow-hidden rounded-xl bg-gradient-to-r from-blue-500 to-violet-600 text-sm font-bold text-white shadow-lg shadow-blue-900/40 transition hover:from-blue-400 hover:to-violet-500 active:scale-[0.98] disabled:opacity-70"
      >
        {loading ? (
          <>
            <span className="h-4 w-4 animate-spin rounded-full border-2 border-white/30 border-t-white" />
            Creating account…
          </>
        ) : (
          <>
            <Icon name="star" className="h-4 w-4" />
            Start Watching Free
          </>
        )}
        <span className="absolute inset-0 -translate-x-full animate-[shimmer_2.5s_ease-in-out_infinite] bg-gradient-to-r from-transparent via-white/10 to-transparent" />
      </button>

      <p className="text-center text-xs text-slate-500">
        Already have an account?{' '}
        <button
          type="button"
          onClick={onSwitch}
          className="font-bold text-blue-400 transition hover:text-blue-300"
        >
          Sign in →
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

export default RegisterForm
