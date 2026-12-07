import { useEffect, useRef, useState } from 'react'

export default function SplashScreen({ onComplete }) {
  const [reducedMotion] = useState(() =>
    typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches,
  )
  const [isExiting, setIsExiting] = useState(false)
  const [revealFailed, setRevealFailed] = useState(false)
  const timersRef = useRef([])
  const completedRef = useRef(false)

  useEffect(() => {
    const exitTimer = window.setTimeout(() => setIsExiting(true), reducedMotion ? 0 : 1800)
    const finishTimer = window.setTimeout(() => {
      if (!completedRef.current) {
        completedRef.current = true
        onComplete()
      }
    }, reducedMotion ? 400 : 3150)

    timersRef.current = [exitTimer, finishTimer]

    return () => {
      timersRef.current.forEach((id) => window.clearTimeout(id))
      timersRef.current = []
    }
  }, [onComplete, reducedMotion])

  function handleSkip() {
    if (completedRef.current) return
    timersRef.current.forEach((id) => window.clearTimeout(id))
    setIsExiting(true)
    const skipTimer = window.setTimeout(() => {
      if (!completedRef.current) {
        completedRef.current = true
        onComplete()
      }
    }, 350)
    timersRef.current = [skipTimer]
  }

  return (
    <div
      aria-label="Zineflix"
      className={`cf-splash-screen fixed inset-0 z-[9999] flex flex-col items-center justify-center overflow-hidden ${
        isExiting ? 'is-exiting' : ''
      }`}
    >
      <img
        alt="Zineflix logo reveal"
        className={`absolute left-1/2 top-1/2 h-[72vh] w-[72vw] -translate-x-1/2 -translate-y-1/2 mix-blend-screen ${
          reducedMotion || revealFailed ? 'object-contain' : 'object-cover'
        }`}
        onError={() => {
          if (!reducedMotion && !revealFailed) setRevealFailed(true)
        }}
        src={reducedMotion || revealFailed ? '/zineflix-auth-logo.png' : '/zineflix-logo-reveal.webp'}
      />

      <button
        type="button"
        onClick={handleSkip}
        className="absolute bottom-8 left-1/2 z-10 -translate-x-1/2 cursor-pointer rounded-full border border-white/20 bg-black/55 px-4 py-1.5 text-xs font-semibold uppercase tracking-wider text-slate-200 shadow-lg backdrop-blur-sm transition hover:border-white/40 hover:bg-black/75 hover:text-white"
      >
        Skip Intro →
      </button>
    </div>
  )
}
