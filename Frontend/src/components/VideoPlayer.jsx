import { useEffect, useRef, useState } from 'react'
import Icon from './Icon.jsx'
import { subscriptionPlans } from '../data/catalog.js'

function formatTime(seconds) {
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  const remainingSeconds = seconds % 60

  return hours
    ? `${hours}:${String(minutes).padStart(2, '0')}:${String(remainingSeconds).padStart(2, '0')}`
    : `${minutes}:${String(remainingSeconds).padStart(2, '0')}`
}

function getDurationSeconds(duration) {
  const hours = Number(duration.match(/(\d+)\s*h/i)?.[1] || 0)
  const minutes = Number(duration.match(/(\d+)\s*m(?:in)?/i)?.[1] || 0)
  return Math.max((hours * 60 + minutes) * 60, 60)
}

function VideoPlayer({ media, hasSubscription, onSubscribe, onClose }) {
  const [playing, setPlaying] = useState(true)
  const [muted, setMuted] = useState(false)
  const [elapsedSeconds, setElapsedSeconds] = useState(0)
  const [quality, setQuality] = useState('1080p')
  const [audio, setAudio] = useState(media.languages?.[0] || 'English')
  const [subs, setSubs] = useState('English')
  const [showControls, setShowControls] = useState(true)
  const [checkoutStep, setCheckoutStep] = useState(null)
  const [selectedPlan, setSelectedPlan] = useState(null)
  const [paymentMethod, setPaymentMethod] = useState('UPI')
  const controlsTimer = useRef(null)
  const durationSeconds = getDurationSeconds(media.duration)
  const previewExpired = !hasSubscription && elapsedSeconds >= 60
  const playbackProgress = hasSubscription
    ? Math.min((elapsedSeconds / durationSeconds) * 100, 100)
    : Math.min((elapsedSeconds / 60) * 100, 100)

  useEffect(() => {
    if (!playing || previewExpired) return undefined

    const timeout = setTimeout(() => {
      const nextSecond = elapsedSeconds + 1
      setElapsedSeconds(nextSecond)
      if (!hasSubscription && nextSecond >= 60) {
        setPlaying(false)
        setCheckoutStep((step) => step || 'prompt')
      }
    }, 1000)

    return () => clearTimeout(timeout)
  }, [elapsedSeconds, hasSubscription, playing, previewExpired])

  useEffect(() => () => clearTimeout(controlsTimer.current), [])

  function handleMouseMove() {
    setShowControls(true)
    clearTimeout(controlsTimer.current)
    controlsTimer.current = setTimeout(() => setShowControls(false), 3000)
  }

  function togglePlayback() {
    if (!hasSubscription && previewExpired) {
      setCheckoutStep('prompt')
      return
    }
    setPlaying((current) => !current)
  }

  function completeDemoPayment() {
    onSubscribe(selectedPlan)
    setPlaying(false)
    setCheckoutStep('success')
  }

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-black"
      onMouseMove={handleMouseMove}
    >
      <div className="relative flex-1 overflow-hidden">
        <img
          src={media.image}
          alt={media.title}
          className="h-full w-full object-cover opacity-50"
        />
        <div className="absolute inset-0 flex items-center justify-center">
          <button
            aria-label={playing ? 'Pause playback' : 'Play playback'}
            onClick={togglePlayback}
            className="grid h-20 w-20 place-items-center rounded-full bg-white/10 text-white backdrop-blur transition hover:bg-white/20"
            type="button"
          >
            <Icon name={playing ? 'pause' : 'play'} className="h-10 w-10" />
          </button>
        </div>

        <div
          className={`absolute left-0 right-0 top-0 flex items-center justify-between bg-gradient-to-b from-black/80 to-transparent px-6 py-5 transition-opacity duration-300 ${showControls ? 'opacity-100' : 'opacity-0'}`}
        >
          <button
            onClick={onClose}
            className="flex items-center gap-2 text-sm font-medium text-white/80 hover:text-white"
            type="button"
          >
            <Icon name="chevronLeft" className="h-5 w-5" />
            Back
          </button>
          <div className="text-center">
            <p className="text-xs font-semibold text-white">{media.title}</p>
            <p className="text-[10px] text-white/50">{media.genre} · {media.year}</p>
          </div>
          <div className="flex items-center gap-3">
            <button aria-label="Connection status" className="text-white/70 hover:text-white" type="button">
              <Icon name="wifi" className="h-4 w-4" />
            </button>
            <button aria-label="Playback settings" className="text-white/70 hover:text-white" type="button">
              <Icon name="settings" className="h-4 w-4" />
            </button>
          </div>
        </div>

        <div
          className={`absolute bottom-0 left-0 right-0 bg-gradient-to-t from-black/90 to-transparent px-6 pb-6 pt-16 transition-opacity duration-300 ${showControls ? 'opacity-100' : 'opacity-0'}`}
        >
          <div className="mb-3">
            <div className="relative h-1 w-full overflow-hidden rounded-full bg-white/30">
              <div className="h-full rounded-full bg-red-500" style={{ width: `${playbackProgress}%` }} />
            </div>
            <div className="mt-1.5 flex justify-between text-[10px] text-white/50">
              <span>{formatTime(elapsedSeconds)}{!hasSubscription && ' · Preview'}</span>
              <span>{formatTime(durationSeconds)}</span>
            </div>
          </div>

          <div className="flex items-center gap-4">
            <button onClick={togglePlayback} className="text-white transition hover:text-red-400" type="button">
              <Icon name={playing ? 'pause' : 'play'} className="h-6 w-6" />
            </button>
            <button
              onClick={() => setMuted((current) => !current)}
              className="text-white/70 transition hover:text-white"
              type="button"
            >
              <Icon name={muted ? 'mute' : 'volume'} className="h-5 w-5" />
            </button>

            <div className="flex-1" />

            <select
              aria-label="Video quality"
              value={quality}
              onChange={(event) => setQuality(event.target.value)}
              className="rounded bg-white/10 px-2 py-1 text-[11px] text-white outline-none"
            >
              {['480p', '720p', '1080p', '4K'].map((option) => (
                <option className="bg-slate-900" key={option} value={option}>{option}</option>
              ))}
            </select>

            <select
              aria-label="Audio language"
              value={audio}
              onChange={(event) => setAudio(event.target.value)}
              className="rounded bg-white/10 px-2 py-1 text-[11px] text-white outline-none"
            >
              {(media.languages?.length ? media.languages : ['English']).map((language) => (
                <option className="bg-slate-900" key={language} value={language}>{language}</option>
              ))}
            </select>

            <select
              aria-label="Subtitles"
              value={subs}
              onChange={(event) => setSubs(event.target.value)}
              className="rounded bg-white/10 px-2 py-1 text-[11px] text-white outline-none"
            >
              {['Off', 'English', 'Hindi', 'Telugu'].map((option) => (
                <option className="bg-slate-900" key={option} value={option}>{option}</option>
              ))}
            </select>
          </div>
        </div>

        {checkoutStep && (
          <div
            aria-label="Subscription checkout"
            aria-modal="true"
            className="absolute inset-0 z-20 grid place-items-center overflow-y-auto bg-black/75 p-4 backdrop-blur-sm"
            role="dialog"
          >
            <div className="w-full max-w-lg rounded-3xl border border-white/10 bg-[#111116] p-6 shadow-2xl sm:p-8">
              {checkoutStep === 'prompt' && (
                <div className="text-center">
                  <span className="mx-auto grid h-14 w-14 place-items-center rounded-full bg-red-500/15 text-red-300">
                    <Icon name="play" className="h-6 w-6" />
                  </span>
                  <h2 className="mt-5 text-2xl font-black text-white">Enjoying {media.title}?</h2>
                  <p className="mt-3 text-sm leading-6 text-slate-400">
                    Your 1-minute preview is over. Choose a subscription to keep watching the full movie.
                  </p>
                  <button
                    className="mt-6 w-full rounded-xl bg-red-600 py-3 text-sm font-bold text-white transition hover:bg-red-500"
                    onClick={() => setCheckoutStep('plans')}
                    type="button"
                  >
                    Subscribe to continue
                  </button>
                  <button
                    className="mt-3 w-full rounded-xl border border-white/10 py-3 text-sm font-semibold text-slate-300 transition hover:bg-white/[0.05]"
                    onClick={() => setCheckoutStep(null)}
                    type="button"
                  >
                    Not now
                  </button>
                </div>
              )}

              {checkoutStep === 'plans' && (
                <>
                  <p className="text-[10px] font-bold uppercase tracking-[0.22em] text-red-400">Choose a plan</p>
                  <h2 className="mt-2 text-2xl font-black text-white">Watch without limits</h2>
                  <p className="mt-2 text-sm text-slate-400">Plans renew monthly. Pick one to continue to demo checkout.</p>
                  <div className="mt-5 grid gap-3">
                    {subscriptionPlans.map((plan) => (
                      <button
                        className={`flex items-center justify-between gap-4 rounded-xl border p-4 text-left transition ${
                          selectedPlan?.id === plan.id
                            ? 'border-red-500 bg-red-500/10'
                            : 'border-white/10 bg-white/[0.03] hover:border-white/25'
                        }`}
                        key={plan.id}
                        onClick={() => {
                          setSelectedPlan(plan)
                          setCheckoutStep('payment')
                        }}
                        type="button"
                      >
                        <span>
                          <span className="block text-sm font-bold text-white">{plan.name}</span>
                          <span className="mt-1 block text-[10px] text-slate-400">{plan.quality} · {plan.devices}</span>
                        </span>
                        <span className="shrink-0 text-sm font-extrabold text-white">
                          {plan.price}<span className="text-[10px] font-medium text-slate-400">/month</span>
                        </span>
                      </button>
                    ))}
                  </div>
                  <button
                    className="mt-4 w-full py-2 text-xs font-semibold text-slate-400 hover:text-white"
                    onClick={() => setCheckoutStep('prompt')}
                    type="button"
                  >
                    Back
                  </button>
                </>
              )}

              {checkoutStep === 'payment' && selectedPlan && (
                <>
                  <p className="text-[10px] font-bold uppercase tracking-[0.22em] text-red-400">Demo checkout</p>
                  <h2 className="mt-2 text-2xl font-black text-white">Subscribe to {selectedPlan.name}</h2>
                  <div className="mt-5 flex items-center justify-between rounded-xl border border-white/10 bg-white/[0.03] p-4">
                    <span className="text-sm text-slate-300">Monthly subscription</span>
                    <span className="font-bold text-white">{selectedPlan.price}/month</span>
                  </div>
                  <p className="mt-5 text-xs font-semibold text-slate-300">Choose a demo payment method</p>
                  <div className="mt-2 grid grid-cols-3 gap-2">
                    {['UPI', 'Card', 'Wallet'].map((method) => (
                      <button
                        aria-pressed={paymentMethod === method}
                        className={`rounded-lg border py-2.5 text-xs font-semibold transition ${
                          paymentMethod === method
                            ? 'border-red-500 bg-red-500/10 text-white'
                            : 'border-white/10 text-slate-400 hover:border-white/25'
                        }`}
                        key={method}
                        onClick={() => setPaymentMethod(method)}
                        type="button"
                      >
                        {method}
                      </button>
                    ))}
                  </div>
                  <p className="mt-4 rounded-lg bg-amber-400/10 px-3 py-2.5 text-[11px] leading-5 text-amber-200">
                    Demo only — no real payment is processed and no payment details are collected.
                  </p>
                  <button
                    className="mt-5 w-full rounded-xl bg-red-600 py-3 text-sm font-bold text-white transition hover:bg-red-500"
                    onClick={completeDemoPayment}
                    type="button"
                  >
                    Complete demo payment · {selectedPlan.price}
                  </button>
                  <button
                    className="mt-3 w-full py-2 text-xs font-semibold text-slate-400 hover:text-white"
                    onClick={() => setCheckoutStep('plans')}
                    type="button"
                  >
                    Back to plans
                  </button>
                </>
              )}

              {checkoutStep === 'success' && (
                <div className="text-center">
                  <span className="mx-auto grid h-14 w-14 place-items-center rounded-full bg-green-500/15 text-green-300">
                    <Icon name="check" className="h-7 w-7" />
                  </span>
                  <h2 className="mt-5 text-2xl font-black text-white">Subscription active</h2>
                  <p className="mt-3 text-sm leading-6 text-slate-400">
                    Your {selectedPlan?.name} plan is active for 30 days on this device. Enjoy the full movie.
                  </p>
                  <button
                    className="mt-6 w-full rounded-xl bg-red-600 py-3 text-sm font-bold text-white transition hover:bg-red-500"
                    onClick={() => {
                      setCheckoutStep(null)
                      setPlaying(true)
                    }}
                    type="button"
                  >
                    Continue watching
                  </button>
                </div>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  )
}

export default VideoPlayer
