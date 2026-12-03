import { useEffect, useRef, useState } from 'react'
import BrandLogo from './BrandLogo.jsx'

function DustMotesCanvas() {
  const canvasRef = useRef(null)

  useEffect(() => {
    const canvas = canvasRef.current
    const ctx = canvas?.getContext('2d')
    if (!canvas || !ctx || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      return undefined
    }

    let width = 0
    let height = 0
    let animId

    const resize = () => {
      const rect = canvas.getBoundingClientRect()
      const dpr = Math.min(window.devicePixelRatio || 1, 2)
      width = rect.width || window.innerWidth
      height = rect.height || window.innerHeight
      canvas.width = width * dpr
      canvas.height = height * dpr
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    }

    resize()
    window.addEventListener('resize', resize)

    const motes = Array.from({ length: 42 }, () => ({
      x: Math.random() * width,
      y: Math.random() * height,
      r: 0.8 + Math.random() * 2.2,
      vx: (Math.random() - 0.5) * 0.22,
      vy: -0.08 - Math.random() * 0.24,
      phase: Math.random() * Math.PI * 2,
      tint: Math.random() > 0.5 ? '0, 204, 255' : '255, 145, 0',
    }))

    const render = (now) => {
      ctx.clearRect(0, 0, width, height)

      for (const m of motes) {
        m.x += m.vx + Math.sin(now * 0.0004 + m.phase) * 0.12
        m.y += m.vy

        if (m.y < -12) {
          m.y = height + 12
          m.x = Math.random() * width
        }
        if (m.x < -12) m.x = width + 12
        if (m.x > width + 12) m.x = -12

        const alpha = 0.14 + 0.24 * (0.5 + 0.5 * Math.sin(now * 0.0014 + m.phase))
        ctx.beginPath()
        ctx.arc(m.x, m.y, m.r, 0, Math.PI * 2)
        ctx.fillStyle = `rgba(${m.tint}, ${alpha.toFixed(3)})`
        ctx.fill()
      }

      animId = window.requestAnimationFrame(render)
    }

    animId = window.requestAnimationFrame(render)

    return () => {
      window.cancelAnimationFrame(animId)
      window.removeEventListener('resize', resize)
    }
  }, [])

  return (
    <canvas
      ref={canvasRef}
      aria-hidden="true"
      className="pointer-events-none absolute inset-0 h-full w-full"
    />
  )
}

export default function SplashScreen({ onComplete }) {
  const [isExiting, setIsExiting] = useState(false)
  const timersRef = useRef([])
  const completedRef = useRef(false)

  useEffect(() => {
    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    const exitTimer = window.setTimeout(() => setIsExiting(true), reducedMotion ? 0 : 4900)
    const finishTimer = window.setTimeout(() => {
      if (!completedRef.current) {
        completedRef.current = true
        onComplete()
      }
    }, reducedMotion ? 400 : 6250)

    timersRef.current = [exitTimer, finishTimer]

    return () => {
      timersRef.current.forEach((id) => window.clearTimeout(id))
      timersRef.current = []
    }
  }, [onComplete])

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
      aria-label="Cineflick"
      className={`cf-splash-screen play-intro fixed inset-0 z-[9999] flex flex-col items-center justify-center overflow-hidden ${
        isExiting ? 'is-exiting' : ''
      }`}
    >
      <DustMotesCanvas />
      <div className="cf-projector-beam" />

      <div className="relative grid aspect-[16/10] w-[min(520px,86vw)] place-items-center">
        <div className="cf-splash-halo pointer-events-none absolute h-[78%] w-[78%] rounded-full" />
        <div className="cf-splash-flare" />
        <BrandLogo
          className="cf-wordmark relative z-10 h-full w-full object-contain"
          variant="full"
        />
      </div>

      <button
        type="button"
        onClick={handleSkip}
        className="mt-8 cursor-pointer rounded-full border border-white/15 bg-white/5 px-4 py-1.5 text-xs font-semibold uppercase tracking-wider text-slate-300 transition hover:border-cyan-400/50 hover:bg-cyan-500/10 hover:text-white"
      >
        Skip Intro →
      </button>
    </div>
  )
}
