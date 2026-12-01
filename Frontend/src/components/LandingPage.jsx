import { useState, useEffect, useRef } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import Icon from './Icon.jsx'
import {
  catalog as defaultCatalog,
  featuredTitles as defaultFeaturedTitles,
  subscriptionPlans as defaultSubscriptionPlans,
} from '../data/catalog.js'

/* ─── Categories ─── */
const categories = [
  { label: 'Action',      emoji: '💥' },
  { label: 'Romance',     emoji: '💕' },
  { label: 'Horror',      emoji: '👻' },
  { label: 'Drama',       emoji: '🎭' },
  { label: 'Sci-fi',      emoji: '🚀' },
  { label: 'Thriller',    emoji: '🔪' },
  { label: 'Documentary', emoji: '🎬' },
]

/* ─── Star rating helper ─── */
function Stars({ rating }) {
  const filled = Math.round(Number(rating) / 2)
  return (
    <span className="inline-flex gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <svg
          key={i}
          className={`h-3 w-3 ${i < filled ? 'text-amber-400' : 'text-white/20'}`}
          fill="currentColor"
          viewBox="0 0 20 20"
        >
          <path d="M9.049 2.927c.3-.921 1.603-.921 1.902 0l1.07 3.292a1 1 0 00.95.69h3.462c.969 0 1.371 1.24.588 1.81l-2.8 2.034a1 1 0 00-.364 1.118l1.07 3.292c.3.921-.755 1.688-1.54 1.118l-2.8-2.034a1 1 0 00-1.175 0l-2.8 2.034c-.784.57-1.838-.197-1.539-1.118l1.07-3.292a1 1 0 00-.364-1.118L2.98 8.72c-.783-.57-.38-1.81.588-1.81h3.461a1 1 0 00.951-.69l1.07-3.292z" />
        </svg>
      ))}
    </span>
  )
}

function compactLanguages(languages = []) {
  return languages.length > 1
    ? `${languages[0]} +${languages.length - 1}`
    : languages[0]
}

export default function LandingPage({
  onAuthSelect,
  catalog = defaultCatalog,
  featuredTitles = defaultFeaturedTitles,
  subscriptionPlans = defaultSubscriptionPlans,
}) {
  const [heroIndex, setHeroIndex] = useState(0)
  const [supportModal, setSupportModal] = useState(null)
  const [contactForm, setContactForm] = useState({ name: '', email: '', subject: '', message: '' })
  const [contactNotice, setContactNotice] = useState('')
  const trendingRef = useRef(null)

  async function openSupportPage(label) {
    const slug = label.toLowerCase().replace(/\s+/g, '-')
    setContactNotice('')
    try {
      const page = await cineflickApi.getSupportPage(slug)
      setSupportModal(page)
    } catch {
      setSupportModal({
        slug,
        title: label,
        summary: `Cineflick ${label}`,
        sections: ['Please ensure the backend is running on port 8080 for full support resources.'],
      })
    }
  }

  async function submitContactForm(event) {
    event.preventDefault()
    try {
      await cineflickApi.submitPublicContact({
        ...contactForm,
        category: 'Landing Contact',
      })
      setContactNotice('Message sent! Our support team will reply soon.')
      setContactForm({ name: '', email: '', subject: '', message: '' })
    } catch (err) {
      setContactNotice(err.message || 'Unable to send message.')
    }
  }

  const spotlightSidebar = [
    catalog.find((t) => t.id === 'dune-two'),
    catalog.find((t) => t.id === 'oppenheimer'),
    catalog.find((t) => t.id === 'interstellar'),
  ].filter(Boolean)

  const trendingTitles = [
    catalog.find((t) => t.id === 'dune-two'),
    catalog.find((t) => t.id === 'oppenheimer'),
    catalog.find((t) => t.id === 'interstellar'),
    catalog.find((t) => t.id === 'inception'),
    catalog.find((t) => t.id === 'joker'),
    catalog.find((t) => t.id === 'top-gun'),
    catalog.find((t) => t.id === 'avatar-2'),
    catalog.find((t) => t.id === 'the-boys'),
  ].filter(Boolean)

  const categoryTitles = [
    ...catalog,
    ...featuredTitles.filter((featured) =>
      !catalog.some((title) => title.id === featured.id)
    ),
  ]

  /* Auto-rotate hero every 5 s */
  useEffect(() => {
    const id = setInterval(
      () => setHeroIndex((i) => (i + 1) % featuredTitles.length),
      5000,
    )
    return () => clearInterval(id)
  }, [featuredTitles.length])

  const hero = featuredTitles[heroIndex] || featuredTitles[0]

  function scrollTrending(dir) {
    if (!trendingRef.current) return
    trendingRef.current.scrollBy({ left: dir * 220, behavior: 'smooth' })
  }

  /* Split title for two-line hero display */
  const words = hero.title.split(' ')
  const half  = Math.ceil(words.length / 2)
  const line1 = words.slice(0, half).join(' ')
  const line2 = words.slice(half).join(' ')

  return (
    <div className="min-h-screen overflow-x-hidden bg-[#0a0a0f] text-white">

      {/* ══════════════ NAVBAR ══════════════ */}
      <header className="fixed inset-x-0 top-0 z-50 border-b border-white/[0.06] bg-[#0a0a0f]/80 backdrop-blur-xl">
        <div className="mx-auto flex max-w-[1400px] items-center justify-between px-5 py-4 sm:px-8 lg:px-12">

          {/* Logo */}
          <a aria-label="Cineflick home" className="flex items-center gap-2.5" href="#hero">
            <span className="grid h-9 w-9 place-items-center rounded-xl bg-gradient-to-br from-red-500 to-orange-500 shadow-lg shadow-red-900/40">
              <Icon name="play" className="ml-0.5 h-4 w-4 fill-white text-white" />
            </span>
            <span className="text-xl font-black tracking-tight">
              Cine<span className="text-red-500">flick</span>
            </span>
          </a>

          {/* Nav links */}
          <nav className="hidden items-center gap-7 md:flex">
            {['Movies', 'TV Shows', 'Originals', 'Categories', 'Pricing'].map((item) => (
              <button
                key={item}
                className="text-sm font-medium text-slate-300 transition hover:text-white"
                onClick={() => onAuthSelect('login')}
                type="button"
              >
                {item}
              </button>
            ))}
          </nav>

          {/* CTA */}
          <div className="flex items-center gap-2 sm:gap-3">
            <button
              className="hidden px-4 py-2 text-sm font-semibold text-slate-200 transition hover:text-white sm:block"
              onClick={() => onAuthSelect('login')}
              type="button"
            >
              Sign In
            </button>
            <button
              className="rounded-full bg-red-600 px-5 py-2.5 text-sm font-bold text-white shadow-lg shadow-red-900/40 transition hover:-translate-y-0.5 hover:bg-red-500"
              onClick={() => onAuthSelect('register')}
              type="button"
            >
              Start Free Trial
            </button>
          </div>
        </div>
      </header>

      {/* ══════════════ HERO ══════════════ */}
      <section id="hero" className="relative isolate min-h-screen overflow-hidden pt-[72px]">
        {/* Background images – cross-fade */}
        {featuredTitles.map((ft, i) => (
          <img
            key={ft.id}
            alt=""
            className={`absolute inset-0 -z-30 h-full w-full object-cover transition-opacity duration-1000 ${
              i === heroIndex ? 'opacity-100' : 'opacity-0'
            }`}
            style={{
              objectPosition:
                ft.id === 'kalki-2898' || ft.id === 'oppenheimer'
                  ? 'center 20%'
                  : 'center',
            }}
            src={ft.image}
          />
        ))}

        {/* Gradients */}
        <div className="absolute inset-0 -z-20 bg-[linear-gradient(100deg,#0a0a0f_0%,rgba(10,10,15,0.90)_38%,rgba(10,10,15,0.30)_100%)]" />
        <div className="absolute inset-0 -z-20 bg-[linear-gradient(0deg,#0a0a0f_0%,transparent_50%)]" />
        {/* Glow blobs */}
        <div className="absolute -left-32 top-32 -z-10 h-80 w-80 rounded-full bg-red-600/15 blur-[120px]" />
        <div className="absolute right-0 top-0 -z-10 h-96 w-96 rounded-full bg-orange-600/10 blur-[140px]" />

        <div className="mx-auto flex min-h-[calc(100vh-72px)] max-w-[1400px] items-center justify-between px-5 py-16 sm:px-8 lg:px-12">

          {/* ── Left: hero content ── */}
          <div className="max-w-2xl">
            {/* Badge row */}
            <div className="mb-5 inline-flex flex-wrap items-center gap-2 rounded-full border border-red-500/40 bg-red-600/15 px-3.5 py-1.5 backdrop-blur-md">
              <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-red-400" />
              <span className="text-[10px] font-bold uppercase tracking-[0.22em] text-red-300">New Release</span>
              <span className="text-white/20">·</span>
              <Stars rating={hero.rating} />
              <span className="text-[10px] font-bold text-amber-300">{hero.rating}</span>
              {hero.tags?.map((t) => (
                <span key={t} className="text-[10px] font-semibold text-slate-300">· {t}</span>
              ))}
              <span className="text-[10px] text-slate-400">· {hero.year}</span>
            </div>

            {/* Title */}
            <h1 className="text-5xl font-black leading-[0.95] tracking-[-0.04em] sm:text-6xl lg:text-7xl xl:text-[80px]">
              {line1}
              {line2 && (
                <>
                  <br />
                  <span className="text-red-500">{line2}</span>
                </>
              )}
            </h1>

            {/* Description */}
            <p className="mt-5 max-w-md text-sm leading-7 text-slate-300 sm:text-base sm:leading-8">
              {hero.description}
            </p>

            {hero.languages?.length > 0 && (
              <div aria-label={`Available languages: ${hero.languages.join(', ')}`} className="mt-4 flex flex-wrap items-center gap-1.5">
                <span className="mr-1 text-[9px] font-bold uppercase tracking-[0.16em] text-slate-400">
                  Audio
                </span>
                {hero.languages.map((language) => (
                  <span
                    className="rounded-full border border-white/10 bg-black/35 px-2 py-1 text-[9px] font-semibold text-slate-200 backdrop-blur"
                    key={language}
                  >
                    {language}
                  </span>
                ))}
              </div>
            )}

            {/* Buttons */}
            <div className="mt-8 flex flex-wrap gap-3">
              <button
                className="flex h-12 items-center gap-2.5 rounded-full bg-red-600 px-7 text-sm font-bold text-white shadow-xl shadow-red-900/50 transition hover:-translate-y-0.5 hover:bg-red-500"
                onClick={() => onAuthSelect('register')}
                type="button"
              >
                <Icon name="play" className="h-4 w-4 fill-white text-white" />
                Start Watching
              </button>
              <button
                className="flex h-12 items-center gap-2.5 rounded-full border border-white/20 bg-white/10 px-7 text-sm font-bold text-white backdrop-blur-md transition hover:-translate-y-0.5 hover:bg-white/20"
                onClick={() => onAuthSelect('register')}
                type="button"
              >
                <svg className="h-4 w-4" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" d="M4 6h16M4 12h16M4 18h16" />
                </svg>
                Browse Library
              </button>
            </div>

            {/* Stats bar */}
            <div className="mt-10 flex flex-wrap gap-6 border-t border-white/[0.08] pt-7">
              {[
                { icon: '🎬', value: '10,000+', label: 'Movies & Shows' },
                { icon: '🎞️', value: '4K HDR',  label: 'Ultra HD Quality' },
                { icon: '📱', value: 'Any Device', label: 'Watch Anywhere' },
                { icon: '⬇️', value: 'Offline', label: 'Download & Go' },
              ].map(({ icon, value, label }) => (
                <div key={label} className="flex items-center gap-2.5">
                  <span className="text-lg">{icon}</span>
                  <div>
                    <p className="text-xs font-extrabold text-white">{value}</p>
                    <p className="text-[10px] text-slate-500">{label}</p>
                  </div>
                </div>
              ))}
            </div>

            {/* Slide dots */}
            <div className="mt-7 flex gap-2">
              {featuredTitles.map((_, i) => (
                <button
                  key={i}
                  onClick={() => setHeroIndex(i)}
                  className={`h-1 rounded-full transition-all duration-300 ${
                    i === heroIndex ? 'w-7 bg-red-500' : 'w-3 bg-white/25 hover:bg-white/50'
                  }`}
                  type="button"
                  aria-label={`Slide ${i + 1}`}
                />
              ))}
            </div>
          </div>

          {/* ── Right: spotlight sidebar ── */}
          <div className="ml-10 hidden w-[260px] shrink-0 flex-col gap-3 xl:flex">
            {spotlightSidebar.map((title, i) => (
              <button
                key={title.id}
                className={`flex items-center gap-3 rounded-xl border p-2.5 text-left transition hover:-translate-x-1 ${
                  i === 0
                    ? 'border-red-500/60 bg-red-600/15'
                    : 'border-white/10 bg-white/[0.04] hover:border-white/25'
                }`}
                onClick={() => onAuthSelect('register')}
                type="button"
              >
                <img
                  alt={title.title}
                  className="h-16 w-12 shrink-0 rounded-lg object-cover"
                  src={title.image}
                />
                <div className="min-w-0">
                  <p className="truncate text-sm font-bold text-white">{title.title}</p>
                  <p className="mt-0.5 text-[11px] text-slate-400">{title.genre} · {title.type}</p>
                  <div className="mt-1 flex items-center gap-1">
                    <Stars rating={title.rating} />
                    <span className="text-[11px] font-bold text-amber-400">{title.rating}</span>
                  </div>
                </div>
              </button>
            ))}
          </div>
        </div>
      </section>

      {/* ══════════════ TRENDING NOW ══════════════ */}
      <section className="relative mx-auto max-w-[1400px] px-5 py-14 sm:px-8 lg:px-12">
        <div className="mb-6 flex items-center justify-between">
          <div>
            <p className="mb-1 text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">What's Hot</p>
            <h2 className="text-2xl font-black tracking-tight sm:text-3xl">Trending Now 🔥</h2>
          </div>
          <div className="flex gap-2">
            {[[-1, '‹'], [1, '›']].map(([dir, label]) => (
              <button
                key={dir}
                onClick={() => scrollTrending(dir)}
                className="grid h-9 w-9 place-items-center rounded-full border border-white/15 bg-white/[0.06] text-lg font-bold text-white transition hover:bg-white/15"
                type="button"
                aria-label={dir < 0 ? 'Scroll left' : 'Scroll right'}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        <div
          ref={trendingRef}
          className="flex gap-4 overflow-x-auto pb-4"
          style={{ scrollbarWidth: 'none', msOverflowStyle: 'none' }}
        >
          {trendingTitles.map((title, rank) => (
            <button
              key={title.id}
              className="group relative w-[155px] flex-shrink-0 overflow-hidden rounded-xl border border-white/10 bg-slate-900 text-left transition hover:-translate-y-1.5 hover:border-red-500/50 hover:shadow-xl hover:shadow-red-900/20 sm:w-[175px]"
              onClick={() => onAuthSelect('register')}
              type="button"
            >
              <span className="absolute left-2 top-2 z-10 flex h-6 w-6 items-center justify-center rounded-full bg-black/60 text-[10px] font-black text-white backdrop-blur-sm">
                #{rank + 1}
              </span>
              {title.languages?.length > 0 && (
                <span className="absolute right-2 top-2 z-10 rounded-full bg-black/65 px-2 py-1 text-[9px] font-bold text-white backdrop-blur-sm">
                  {compactLanguages(title.languages)}
                </span>
              )}
              <img
                alt={title.title}
                className="aspect-[2/3] w-full object-cover transition duration-500 group-hover:scale-105"
                loading="lazy"
                src={title.image}
              />
              <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/95 via-black/40 to-transparent p-3">
                <p className="truncate text-xs font-extrabold text-white">{title.title}</p>
                <p className="mt-0.5 text-[10px] text-slate-400">{title.genre} · {title.year}</p>
              </div>
            </button>
          ))}
        </div>
      </section>

      {/* ══════════════ POPULAR CATEGORIES ══════════════ */}
      <section className="border-y border-white/[0.06] bg-white/[0.02]">
        <div className="mx-auto max-w-[1400px] px-5 py-12 sm:px-8 lg:px-12">
          <div className="mb-7">
            <p className="mb-1 text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">Browse By</p>
            <h2 className="text-2xl font-black tracking-tight sm:text-3xl">Explore by category</h2>
          </div>
          <div className="flex flex-wrap gap-3">
            {categories.map(({ label, emoji }) => (
              <a
                key={label}
                href={`#genre-${label.toLowerCase()}`}
                className="flex items-center gap-2.5 rounded-full border border-white/10 bg-white/[0.05] px-5 py-2.5 text-sm font-semibold text-slate-300 transition hover:-translate-y-0.5 hover:border-red-500/60 hover:bg-red-600/15 hover:text-white"
              >
                <span>{emoji}</span>
                {label}
              </a>
            ))}
          </div>

          <div className="mt-10 space-y-10">
            {categories.map(({ label, emoji }) => {
              const titles = categoryTitles.filter(
                (title) => title.genre.toLowerCase() === label.toLowerCase(),
              )

              return (
                <section
                  aria-label={`${label} movies and shows`}
                  className="scroll-mt-24"
                  id={`genre-${label.toLowerCase()}`}
                  key={label}
                >
                  <div className="mb-4 flex items-center justify-between gap-4">
                    <h3 className="text-lg font-extrabold tracking-tight sm:text-xl">
                      <span className="mr-2">{emoji}</span>
                      {label}
                    </h3>
                    <span className="text-xs text-slate-500">
                      {titles.length ? `${titles.length} titles` : 'New titles coming soon'}
                    </span>
                  </div>

                  {titles.length ? (
                    <div className="flex gap-4 overflow-x-auto pb-3 [scrollbar-width:thin]">
                      {titles.map((title) => (
                        <button
                          aria-label={`Register to watch ${title.title}`}
                          className="group relative aspect-[2/3] w-[150px] shrink-0 overflow-hidden rounded-xl border border-white/10 bg-slate-900 text-left transition hover:-translate-y-1 hover:border-red-500/50 sm:w-[175px]"
                          key={title.id}
                          onClick={() => onAuthSelect('register')}
                          type="button"
                        >
                          {title.languages?.length > 0 && (
                            <span className="absolute right-2 top-2 z-10 rounded-full bg-black/65 px-2 py-1 text-[9px] font-bold text-white backdrop-blur-sm">
                              {compactLanguages(title.languages)}
                            </span>
                          )}
                          <img
                            alt=""
                            className="h-full w-full object-cover transition duration-500 group-hover:scale-105"
                            loading="lazy"
                            src={title.image}
                          />
                          <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/95 via-black/40 to-transparent p-3">
                            <p className="truncate text-xs font-extrabold text-white">
                              {title.title}
                            </p>
                            <p className="mt-0.5 text-[10px] text-slate-400">
                              {title.year} · {title.type}
                            </p>
                          </div>
                        </button>
                      ))}
                    </div>
                  ) : (
                    <div className="grid min-h-32 place-items-center rounded-2xl border border-dashed border-white/10 bg-white/[0.02] text-sm text-slate-500">
                      More {label.toLowerCase()} picks are on the way.
                    </div>
                  )}
                </section>
              )
            })}
          </div>
        </div>
      </section>

      {/* ══════════════ WHY CINEFLICK ══════════════ */}
      <section className="mx-auto max-w-[1400px] px-5 py-16 sm:px-8 lg:px-12">
        <div className="mb-10 text-center">
          <p className="mb-2 text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">Why Choose Us</p>
          <h2 className="text-3xl font-black tracking-tight sm:text-4xl">
            Everything you need. Nothing you don&apos;t.
          </h2>
        </div>
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {[
            { icon: '🎬', title: 'Unlimited Content',  desc: 'Stream 10,000+ movies, shows and originals across every genre.' },
            { icon: '📺', title: '4K Ultra HD',        desc: 'Crystal-clear picture quality with Dolby Vision and HDR support.' },
            { icon: '📲', title: 'Any Device',         desc: 'Pick up right where you left off on TV, phone, tablet or laptop.' },
            { icon: '⬇️', title: 'Download & Go',      desc: 'Take your favourites offline and watch without internet.' },
          ].map(({ icon, title, desc }) => (
            <article
              key={title}
              className="rounded-2xl border border-white/[0.08] bg-white/[0.03] p-6 transition hover:border-red-500/30 hover:bg-white/[0.055]"
            >
              <span className="text-3xl">{icon}</span>
              <h3 className="mt-4 text-base font-bold text-white">{title}</h3>
              <p className="mt-2 text-sm leading-6 text-slate-400">{desc}</p>
            </article>
          ))}
        </div>
      </section>

      {/* ══════════════ PRICING PLANS ══════════════ */}
      <section className="border-t border-white/[0.06] bg-white/[0.015] px-5 py-16 sm:px-8 lg:px-12">
        <div className="mx-auto max-w-[1400px]">
          <div className="mb-10 text-center">
            <p className="mb-2 text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">Get Started</p>
            <h2 className="text-3xl font-black tracking-tight sm:text-4xl">Choose your plan</h2>
            <p className="mt-3 text-sm text-slate-400">Cancel anytime. No hidden fees.</p>
          </div>
          <div className="grid gap-5 sm:grid-cols-3">
            {subscriptionPlans.map((plan) => (
              <div
                key={plan.id}
                className={`relative overflow-hidden rounded-2xl border p-7 transition hover:-translate-y-1 ${
                  plan.highlight
                    ? 'border-red-500/70 bg-gradient-to-b from-red-600/20 to-transparent shadow-xl shadow-red-900/30'
                    : 'border-white/10 bg-white/[0.03]'
                }`}
              >
                {plan.badge && (
                  <span className="absolute right-4 top-4 rounded-full bg-red-600 px-2.5 py-1 text-[10px] font-bold uppercase tracking-wide text-white">
                    {plan.badge}
                  </span>
                )}
                <p className="text-sm font-bold uppercase tracking-widest text-slate-400">{plan.name}</p>
                <p className="mt-2 text-4xl font-black text-white">
                  {plan.price}
                  <span className="text-base font-normal text-slate-400">{plan.period}</span>
                </p>
                <p className="mt-1 text-xs text-slate-500">{plan.quality} · {plan.devices}</p>
                <ul className="mt-5 space-y-2.5">
                  {plan.features.map((f) => (
                    <li key={f} className="flex items-center gap-2 text-sm text-slate-300">
                      <span
                        className={`flex h-4 w-4 shrink-0 items-center justify-center rounded-full text-[10px] font-bold ${
                          plan.highlight ? 'bg-red-500 text-white' : 'bg-white/15 text-white'
                        }`}
                      >
                        ✓
                      </span>
                      {f}
                    </li>
                  ))}
                </ul>
                <button
                  className={`mt-7 w-full rounded-full py-3 text-sm font-bold transition hover:-translate-y-0.5 ${
                    plan.highlight
                      ? 'bg-red-600 text-white shadow-lg shadow-red-900/40 hover:bg-red-500'
                      : 'border border-white/20 bg-white/[0.07] text-white hover:bg-white/15'
                  }`}
                  onClick={() => onAuthSelect('register')}
                  type="button"
                >
                  Get {plan.name}
                </button>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ══════════════ FOOTER ══════════════ */}
      <footer className="border-t border-white/[0.06] bg-[#0a0a0f]">
        <div className="mx-auto max-w-[1400px] px-5 py-10 sm:px-8 lg:px-12">
          <div className="flex flex-col items-center justify-between gap-6 sm:flex-row">
            <a className="flex items-center gap-2.5" href="#hero" aria-label="Cineflick">
              <span className="grid h-8 w-8 place-items-center rounded-xl bg-gradient-to-br from-red-500 to-orange-500">
                <Icon name="play" className="ml-0.5 h-3.5 w-3.5 fill-white text-white" />
              </span>
              <span className="text-lg font-black">
                Cine<span className="text-red-500">flick</span>
              </span>
            </a>
            <div className="flex flex-wrap justify-center gap-5 text-xs text-slate-500">
              {['Privacy Policy', 'Terms of Service', 'Help Centre', 'Contact Us'].map((l) => (
                <button key={l} onClick={() => openSupportPage(l)} className="transition hover:text-slate-200" type="button">
                  {l}
                </button>
              ))}
            </div>
            <button
              className="rounded-full bg-red-600 px-6 py-2.5 text-sm font-bold text-white shadow-lg shadow-red-900/30 transition hover:-translate-y-0.5 hover:bg-red-500"
              onClick={() => onAuthSelect('register')}
              type="button"
            >
              Start Free Trial →
            </button>
          </div>
          <p className="mt-8 text-center text-[11px] text-slate-700">
            © 2026 Cineflick. All rights reserved.
          </p>
        </div>
      </footer>

      {supportModal && (
        <div
          aria-modal="true"
          className="fixed inset-0 z-50 grid place-items-center bg-black/75 p-4 backdrop-blur-sm"
          onClick={() => setSupportModal(null)}
          role="dialog"
        >
          <div
            className="w-full max-w-lg rounded-2xl border border-white/10 bg-[#111116] p-6 text-left shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-4">
              <div>
                <p className="text-[10px] font-bold uppercase tracking-[0.2em] text-red-400">Cineflick</p>
                <h2 className="mt-1 text-xl font-black text-white">{supportModal.title}</h2>
              </div>
              <button
                aria-label="Close modal"
                className="grid h-8 w-8 place-items-center rounded-full bg-white/10 text-slate-300 hover:text-white"
                onClick={() => setSupportModal(null)}
                type="button"
              >
                <Icon name="close" className="h-4 w-4" />
              </button>
            </div>
            <p className="mt-2 text-xs text-slate-400">{supportModal.summary}</p>
            <ul className="mt-4 space-y-2 text-xs leading-5 text-slate-300">
              {supportModal.sections?.map((line) => (
                <li className="rounded-xl border border-white/[0.06] bg-white/[0.03] px-3 py-2.5" key={line}>
                  {line}
                </li>
              ))}
            </ul>
            {supportModal.slug === 'contact-us' && (
              <form className="mt-4 space-y-2.5" onSubmit={submitContactForm}>
                <input
                  className="h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-xs text-white outline-none"
                  placeholder="Your name"
                  value={contactForm.name}
                  onChange={(e) => setContactForm((p) => ({ ...p, name: e.target.value }))}
                />
                <input
                  className="h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-xs text-white outline-none"
                  placeholder="Your email"
                  required
                  type="email"
                  value={contactForm.email}
                  onChange={(e) => setContactForm((p) => ({ ...p, email: e.target.value }))}
                />
                <input
                  className="h-10 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 text-xs text-white outline-none"
                  placeholder="Subject"
                  required
                  value={contactForm.subject}
                  onChange={(e) => setContactForm((p) => ({ ...p, subject: e.target.value }))}
                />
                <textarea
                  className="min-h-20 w-full rounded-xl border border-white/10 bg-white/[0.05] px-3 py-2 text-xs text-white outline-none"
                  placeholder="How can we help?"
                  required
                  value={contactForm.message}
                  onChange={(e) => setContactForm((p) => ({ ...p, message: e.target.value }))}
                />
                {contactNotice && <p className="text-xs text-green-400">{contactNotice}</p>}
                <button className="w-full rounded-xl bg-red-600 py-2.5 text-xs font-bold text-white hover:bg-red-500" type="submit">
                  Send Message
                </button>
              </form>
            )}
          </div>
        </div>
      )}

    </div>
  )
}
