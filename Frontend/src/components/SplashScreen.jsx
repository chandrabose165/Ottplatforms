import { useEffect, useRef, useState } from 'react'

const SPROCKET_COORDS = [
  { cx: 103, cy: 64, delay: '1.1s' },
  { cx: 92, cy: 76, delay: '1.25s' },
  { cx: 86, cy: 92, delay: '1.4s' },
  { cx: 88, cy: 109, delay: '1.55s' },
  { cx: 98, cy: 122, delay: '1.7s' },
  { cx: 113, cy: 128, delay: '1.85s' },
  { cx: 128, cy: 125, delay: '2.0s' },
]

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

function CineflickEmblem() {
  return (
    <svg
      viewBox="0 0 320 185"
      className="relative z-10 h-full w-full"
      role="img"
      aria-label="Cineflick emblem"
      fill="none"
    >
      <defs>
        <linearGradient id="splash-cyanGrad" x1="25%" y1="15%" x2="80%" y2="88%">
          <stop offset="0%" stopColor="#29d3ff" />
          <stop offset="52%" stopColor="#1288ff" />
          <stop offset="100%" stopColor="#0a58e8" />
        </linearGradient>

        <linearGradient id="splash-amberGrad" x1="18%" y1="18%" x2="90%" y2="85%">
          <stop offset="0%" stopColor="#ffb32c" />
          <stop offset="55%" stopColor="#ff8400" />
          <stop offset="100%" stopColor="#f25700" />
        </linearGradient>

        <linearGradient id="splash-reelGrad" x1="20%" y1="20%" x2="85%" y2="85%">
          <stop offset="0%" stopColor="#6c7685" />
          <stop offset="50%" stopColor="#3c434f" />
          <stop offset="100%" stopColor="#242933" />
        </linearGradient>

        <filter id="splash-softGlow" x="-25%" y="-25%" width="150%" height="150%">
          <feGaussianBlur stdDeviation="4.5" result="blur" />
          <feMerge>
            <feMergeNode in="blur" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>
      </defs>

      {/* Outer Cyan-to-Blue Ribbon Loop */}
      <path
        className="cf-stroke-cyan"
        d="M153 43 C132 25, 86 28, 65 58 C42 90, 51 137, 86 155 C121 172, 165 154, 177 116 L181 66"
        stroke="url(#splash-cyanGrad)"
        strokeWidth="22"
        strokeLinecap="round"
        strokeLinejoin="round"
        filter="url(#splash-softGlow)"
      />

      {/* Inner Filmstrip C-Arc */}
      <path
        className="cf-fill-fade"
        d="M142 63 C127 51, 98 54, 85 74 C70 96, 76 126, 99 137 C121 147, 148 134, 155 110 L135 104 C131 116, 117 123, 106 118 C94 112, 92 96, 100 85 C107 75, 122 73, 130 79 Z"
        fill="url(#splash-reelGrad)"
        stroke="#0b0d10"
        strokeWidth="2.5"
      />

      {/* Filmstrip Sprocket Perforations */}
      {SPROCKET_COORDS.map((hole, idx) => (
        <circle
          key={idx}
          cx={hole.cx}
          cy={hole.cy}
          r="3.2"
          fill="#0b0d10"
          className="sprocket-hole"
          style={{ '--delay': hole.delay }}
        />
      ))}

      {/* Warm Amber-Orange Play Triangle */}
      <path
        className="cf-stroke-amber"
        d="M181 66 C182 47, 201 38, 218 47 L276 79 C292 88, 292 108, 276 117 L176 154"
        stroke="url(#splash-amberGrad)"
        strokeWidth="20"
        strokeLinecap="round"
        strokeLinejoin="round"
        filter="url(#splash-softGlow)"
      />
    </svg>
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

      <div className="relative grid aspect-[16/10] w-[min(360px,76vw)] place-items-center">
        <div className="cf-splash-halo pointer-events-none absolute h-[78%] w-[78%] rounded-full" />
        <div className="cf-splash-flare" />
        <CineflickEmblem />
      </div>

      <h1
        className="cf-wordmark mt-2 bg-clip-text text-center text-4xl font-black uppercase text-transparent sm:text-5xl"
        style={{
          backgroundImage:
            'linear-gradient(90deg, #16c7ff 0%, #1a78ff 44%, #ff9d1c 56%, #ff6a00 100%)',
        }}
      >
        CINEFLICK
      </h1>
      <p className="cf-tagline mt-2 text-center text-xs font-bold uppercase text-slate-100/90 sm:text-sm">
        STREAMING MOVIES &amp; SHOWS
      </p>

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
