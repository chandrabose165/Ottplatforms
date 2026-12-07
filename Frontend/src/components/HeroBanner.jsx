import Hls from 'hls.js'
import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { formatDurationLabel } from '../utils/duration.js'
import Icon from './Icon.jsx'

const HERO_SLIDE_INTERVAL_MS = 4000

function isHlsStream(url) {
  if (!url) return false
  return String(url).toLowerCase().split('?')[0].endsWith('.m3u8')
}

function HeroVideoBackdrop({ media, posterUrl, muted, isVisible }) {
  const previewUrl = media?.trailerUrl || media?.previewUrl || ''
  const videoRef = useRef(null)
  const isVisibleRef = useRef(isVisible)
  const [playbackState, setPlaybackState] = useState('loading') // loading | playing | error

  useLayoutEffect(() => {
    isVisibleRef.current = isVisible
  }, [isVisible])

  useEffect(() => {
    const video = videoRef.current
    if (!video || !previewUrl) return undefined

    let cancelled = false
    let hls = null

    if (isHlsStream(previewUrl)) {
      if (Hls.isSupported()) {
        hls = new Hls({
          enableWorker: true,
          lowLatencyMode: false,
          maxBufferLength: 12,
        })
        hls.loadSource(previewUrl)
        hls.attachMedia(video)
        hls.on(Hls.Events.MANIFEST_PARSED, () => {
          if (!cancelled && isVisibleRef.current) {
            video.play().catch(() => {})
          }
        })
        hls.on(Hls.Events.ERROR, (_event, data) => {
          if (!cancelled && data?.fatal) {
            setPlaybackState('error')
            hls?.destroy()
          }
        })
      } else if (video.canPlayType('application/vnd.apple.mpegurl')) {
        video.src = previewUrl
        if (isVisibleRef.current) video.play().catch(() => {})
      } else {
        queueMicrotask(() => {
          if (!cancelled) setPlaybackState('error')
        })
      }
    } else {
      video.src = previewUrl
      if (isVisibleRef.current) video.play().catch(() => {})
    }

    return () => {
      cancelled = true
      if (hls) {
        hls.destroy()
      }
      if (video) {
        video.pause()
        video.removeAttribute('src')
        video.load()
      }
    }
  }, [previewUrl])

  useEffect(() => {
    const video = videoRef.current
    if (!video) return
    if (isVisible) {
      video.play().catch(() => {})
    } else {
      video.pause()
    }
  }, [isVisible])

  useEffect(() => {
    const video = videoRef.current
    if (!video) return
    video.muted = muted
  }, [muted])

  return (
    <div className="fixed inset-x-0 top-0 -z-20 h-[76vh] min-h-[540px] max-h-[900px] overflow-hidden bg-[#0f1014] sm:h-[82vh] lg:h-[88vh]">
      {posterUrl ? (
        <img
          alt=""
          className="h-full w-full object-cover object-[center_22%] transition-transform duration-700"
          src={posterUrl}
        />
      ) : (
        <div className="h-full w-full bg-gradient-to-br from-[#17213a] via-[#10141f] to-[#0f1014]" />
      )}

      {previewUrl && playbackState !== 'error' && (
        <video
          aria-hidden="true"
          autoPlay={isVisible}
          className={`absolute inset-0 h-full w-full object-cover object-center transition-opacity duration-700 ${
            playbackState === 'playing' ? 'opacity-100' : 'opacity-0'
          }`}
          loop
          muted={muted}
          onPlay={(e) => {
            if (!isVisibleRef.current) e.currentTarget.pause()
          }}
          onCanPlay={() => {
            if (isVisibleRef.current) videoRef.current?.play().catch(() => {})
          }}
          onEnded={(e) => {
            e.currentTarget.currentTime = 0
            if (isVisibleRef.current) e.currentTarget.play().catch(() => {})
          }}
          onError={() => setPlaybackState('error')}
          onPlaying={() => setPlaybackState('playing')}
          onWaiting={() => setPlaybackState((cur) => (cur === 'error' ? cur : 'loading'))}
          playsInline
          poster={posterUrl || undefined}
          preload="metadata"
          ref={videoRef}
        />
      )}

      {previewUrl && playbackState === 'loading' && (
        <div className="pointer-events-none absolute right-6 top-6 z-20 hidden items-center gap-2 rounded-full bg-black/55 px-3 py-1 text-[10px] font-medium text-white/80 backdrop-blur-md sm:flex">
          <span className="h-2.5 w-2.5 animate-spin rounded-full border-2 border-[#38bdf8] border-t-transparent" />
          Loading preview
        </div>
      )}
    </div>
  )
}

function HeroBanner({ slides = [], favorites = [], onPlay, onFavorite, onSelect }) {
  const [activeIndex, setActiveIndex] = useState(0)
  const [paused, setPaused] = useState(false)
  const [isHeroAtTop, setIsHeroAtTop] = useState(() => window.scrollY <= 1)
  const [muted, setMuted] = useState(true)
  const thumbnailStripRef = useRef(null)

  const safeIndex = slides.length > 0 ? activeIndex % slides.length : 0

  useEffect(() => {
    const updateHeroScrollState = () => setIsHeroAtTop(window.scrollY <= 1)
    window.addEventListener('scroll', updateHeroScrollState, { passive: true })
    updateHeroScrollState()
    return () => window.removeEventListener('scroll', updateHeroScrollState)
  }, [])

  useEffect(() => {
    const strip = thumbnailStripRef.current
    const activeThumbnail = strip?.querySelector(`[data-slide-index="${safeIndex}"]`)
    if (!strip || !activeThumbnail) return

    const stripBounds = strip.getBoundingClientRect()
    const thumbnailBounds = activeThumbnail.getBoundingClientRect()
    const thumbnailLeft = thumbnailBounds.left - stripBounds.left + strip.scrollLeft
    const thumbnailRight = thumbnailLeft + thumbnailBounds.width

    if (thumbnailLeft < strip.scrollLeft) {
      strip.scrollTo({ left: thumbnailLeft, behavior: 'smooth' })
    } else if (thumbnailRight > strip.scrollLeft + strip.clientWidth) {
      strip.scrollTo({
        left: thumbnailRight - strip.clientWidth,
        behavior: 'smooth',
      })
    }
  }, [safeIndex, slides.length])

  useEffect(() => {
    if (paused || !isHeroAtTop || slides.length <= 1) return undefined
    const timer = window.setTimeout(() => {
      setActiveIndex((prev) => (prev + 1) % slides.length)
    }, HERO_SLIDE_INTERVAL_MS)
    return () => window.clearTimeout(timer)
  }, [isHeroAtTop, paused, safeIndex, slides.length])

  if (!slides || slides.length === 0) {
    return (
      <section className="flex min-h-[60vh] w-full flex-col items-center justify-center bg-gradient-to-b from-[#141a29] to-[#0f1014] px-6 py-24 text-center lg:pl-3">
        <p className="text-[11px] font-bold uppercase tracking-[0.26em] text-[#38bdf8]">Cineflick</p>
        <h1 className="mt-2 text-3xl font-extrabold tracking-tight text-white sm:text-4xl">
          Stream Stories That Move You
        </h1>
        <p className="mx-auto mt-3 max-w-md text-xs leading-6 text-slate-400">
          Publish featured Movies or Series from the Admin workspace to showcase them here.
        </p>
      </section>
    )
  }

  function stepSlide(direction) {
    setActiveIndex((prev) => (prev + direction + slides.length) % slides.length)
  }

  const activeMedia = slides[safeIndex]
  const activeHasPreview = Boolean(activeMedia?.trailerUrl || activeMedia?.previewUrl)

  return (
    <section
      aria-label="Featured titles"
      aria-roledescription="carousel"
      className="group/hero relative z-0 h-[76vh] min-h-[540px] max-h-[900px] w-full bg-[#0f1014] sm:h-[82vh] lg:h-[88vh]"
      onBlurCapture={() => setPaused(false)}
      onFocusCapture={() => setPaused(true)}
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
    >
      {slides.map((media, index) => {
        const isActive = index === safeIndex
        const posterImage = media.backdropUrl && media.type !== 'Games' ? media.backdropUrl : media.image
        const isFav = Array.isArray(favorites) && favorites.includes(media.id)
        const isPremium = media.accessTier === 'PREMIUM' || media.subscriptionRequired
        const genresList = [media.genre, ...(Array.isArray(media.tags) ? media.tags : [])]
          .filter(Boolean)
          .filter((val, idx, arr) => arr.findIndex((item) => item.toLowerCase() === val.toLowerCase()) === idx)
          .slice(0, 4)

        return (
          <article
            aria-hidden={!isActive}
            aria-label={`${index + 1} of ${slides.length}: ${media.title}`}
            aria-roledescription="slide"
            className={`absolute inset-0 flex h-full w-full items-end transition-opacity duration-700 ease-out ${
              isActive ? 'z-10 opacity-100' : 'pointer-events-none z-0 opacity-0'
            }`}
            key={media.id}
          >
            {isActive ? (
              <HeroVideoBackdrop
                key={`${media.id}-${media.trailerUrl || media.previewUrl || 'img'}`}
                isVisible={isHeroAtTop}
                media={media}
                muted={muted}
                posterUrl={posterImage}
              />
            ) : (
              <div className="fixed inset-x-0 top-0 -z-20 h-[76vh] min-h-[540px] max-h-[900px] overflow-hidden bg-[#0f1014] sm:h-[82vh] lg:h-[88vh]">
                {posterImage && (
                  <img
                    alt=""
                    className="h-full w-full object-cover object-[center_22%]"
                    loading="lazy"
                    src={posterImage}
                  />
                )}
              </div>
            )}

            <div
              aria-hidden="true"
              className="absolute inset-0 -z-10"
              style={{
                background:
                  'radial-gradient(ellipse 58% 82% at 84% 38%, rgba(185,28,38,0.76) 0%, rgba(127,29,29,0.58) 32%, rgba(69,10,10,0.28) 58%, rgba(15,16,20,0) 82%)',
              }}
            />
            {/* JioHotstar dark cinema left & bottom vignettes */}
            <div
              aria-hidden="true"
              className="absolute inset-0 -z-10"
              style={{
                background:
                  'linear-gradient(90deg, #0f1014 0%, rgba(15,16,20,0.92) 26%, rgba(15,16,20,0.58) 48%, rgba(15,16,20,0.16) 74%, rgba(15,16,20,0) 100%)',
              }}
            />
            <div
              aria-hidden="true"
              className="absolute inset-0 -z-10"
              style={{
                background:
                  'linear-gradient(0deg, #0f1014 0%, rgba(15,16,20,0.94) 14%, rgba(15,16,20,0.45) 36%, rgba(15,16,20,0) 68%)',
              }}
            />
            <div
              aria-hidden="true"
              className="absolute inset-x-0 top-0 -z-10 h-28 bg-gradient-to-b from-[#0f1014]/70 to-transparent"
            />

            <div className="w-full max-w-[660px] px-5 pb-28 pt-24 sm:px-10 sm:pb-32 lg:pb-36 lg:pl-4 lg:pr-8">
              <div className="mb-3 flex flex-wrap items-center gap-2">
                {isPremium && (
                  <span className="inline-flex items-center gap-1 rounded bg-gradient-to-r from-amber-300 to-amber-500 px-2 py-0.5 text-[10px] font-extrabold uppercase tracking-[0.14em] text-slate-950 shadow">
                    <Icon className="h-3 w-3 text-slate-950" name="crown" />
                    Premium
                  </span>
                )}
                <span className="text-xs font-bold tracking-wide text-[#38bdf8]">
                  {media.badge || (media.type === 'Series' ? 'Hotstar Specials' : 'Blockbuster')}
                </span>
                {(media.originalResolution || media.hlsAvailable) && (
                  <span className="rounded bg-white/15 px-1.5 py-0.5 text-[10px] font-bold uppercase tracking-wider text-white/90 backdrop-blur">
                    {media.originalResolution || 'HD'}
                  </span>
                )}
              </div>

              <h1 className="max-w-[560px] text-4xl font-black leading-[1.02] tracking-tight text-white drop-shadow-[0_6px_28px_rgba(0,0,0,0.85)] sm:text-5xl lg:text-[60px]">
                {media.title}
              </h1>

              {media.subtitle && (
                <p className="mt-2 text-sm font-medium text-white/85 sm:text-base">
                  {media.subtitle}
                </p>
              )}

              <div className="mt-4 flex flex-wrap items-center gap-x-2.5 gap-y-1.5 text-xs font-semibold text-white/90 sm:text-[13px]">
                {media.year && <span>{media.year}</span>}
                {media.ageRating && (
                  <>
                    <span className="text-white/40">•</span>
                    <span className="rounded bg-white/15 px-1.5 py-0.5 text-[11px] font-bold text-white backdrop-blur-sm">
                      {media.ageRating}
                    </span>
                  </>
                )}
                {media.duration && (
                  <>
                    <span className="text-white/40">•</span>
                    <span>{formatDurationLabel(media.duration)}</span>
                  </>
                )}
                {media.languages?.length > 0 && (
                  <>
                    <span className="text-white/40">•</span>
                    <span className="text-slate-200">
                      {media.languages.length > 1 ? `${media.languages.length} Languages` : media.languages[0]}
                    </span>
                  </>
                )}
                {media.rating && (
                  <>
                    <span className="text-white/40">•</span>
                    <span className="inline-flex items-center gap-1 text-amber-300">
                      <Icon className="h-3.5 w-3.5 fill-amber-300 text-amber-300" name="star" />
                      {media.rating}
                    </span>
                  </>
                )}
              </div>

              {media.description && (
                <p className="mt-3.5 line-clamp-3 max-w-[490px] text-xs leading-6 text-slate-200/90 sm:text-sm">
                  {media.description}
                </p>
              )}

              {genresList.length > 0 && (
                <div className="mt-3 flex flex-wrap items-center gap-2 text-xs font-bold text-white/90">
                  {genresList.map((tag, tagIdx) => (
                    <span className="inline-flex items-center gap-2" key={tag}>
                      {tagIdx > 0 && <span className="text-white/30">|</span>}
                      <span>{tag}</span>
                    </span>
                  ))}
                </div>
              )}

              <div className="mt-6 flex flex-wrap items-center gap-3">
                <button
                  className="flex h-12 min-w-[230px] items-center justify-center gap-2.5 rounded-xl bg-gradient-to-r from-[#ef4444] to-[#dc2626] px-8 text-sm font-bold tracking-wide text-white shadow-[0_10px_32px_rgba(239,68,68,0.38)] transition hover:scale-[1.02] hover:from-[#f87171] hover:to-[#ef4444] active:scale-[0.98] sm:h-[52px] sm:min-w-[270px]"
                  onClick={() => onPlay(media)}
                  type="button"
                >
                  <Icon className="h-4 w-4" name="play" />
                  Watch Now
                </button>

                {onFavorite && (
                  <button
                    aria-label={isFav ? `Remove ${media.title} from Watchlist` : `Add ${media.title} to Watchlist`}
                    aria-pressed={isFav}
                    className={`grid h-12 w-12 place-items-center rounded-xl backdrop-blur-md transition hover:scale-[1.03] active:scale-[0.97] sm:h-[52px] sm:w-[52px] ${
                      isFav
                        ? 'bg-[#ef4444]/35 text-[#fecaca] ring-1 ring-[#f87171]/70'
                        : 'bg-white/[0.12] text-white hover:bg-white/[0.22]'
                    }`}
                    onClick={() => onFavorite(media.id)}
                    title={isFav ? 'In Watchlist' : 'Add to Watchlist'}
                    type="button"
                  >
                    <Icon className="h-5 w-5" name={isFav ? 'check' : 'plus'} />
                  </button>
                )}

                {onSelect && (
                  <button
                    aria-label={`More info about ${media.title}`}
                    className="flex h-12 items-center gap-2 rounded-xl bg-white/[0.1] px-4 text-xs font-semibold text-white/90 backdrop-blur-md transition hover:bg-white/[0.2] hover:text-white sm:h-[52px] sm:px-5"
                    onClick={() => onSelect(media)}
                    type="button"
                  >
                    <Icon className="h-4 w-4" name="info" />
                    <span className="hidden sm:inline">More Info</span>
                  </button>
                )}
              </div>
            </div>
          </article>
        )
      })}

      {/* Carousel Left / Right Navigation Arrows */}
      {slides.length > 1 && (
        <>
          <button
            aria-label="Previous featured title"
            className="absolute left-3 top-1/2 z-20 hidden h-11 w-11 -translate-y-1/2 place-items-center rounded-full bg-black/55 text-white opacity-0 backdrop-blur-md transition hover:bg-black/80 group-hover/hero:opacity-100 lg:left-2 md:grid"
            onClick={() => stepSlide(-1)}
            type="button"
          >
            <Icon className="h-5 w-5" name="chevronLeft" />
          </button>
          <button
            aria-label="Next featured title"
            className="absolute right-4 top-1/2 z-20 hidden h-11 w-11 -translate-y-1/2 place-items-center rounded-full bg-black/55 text-white opacity-0 backdrop-blur-md transition hover:bg-black/80 group-hover/hero:opacity-100 md:grid"
            onClick={() => stepSlide(1)}
            type="button"
          >
            <Icon className="h-5 w-5" name="chevronRight" />
          </button>
        </>
      )}

      {/* Bottom Controls: Pagination Dots, Audio Toggle & Hotstar Mini Preview Strip */}
      <div className="pointer-events-none absolute inset-x-5 bottom-20 z-20 flex items-end justify-between gap-4 sm:inset-x-10 lg:bottom-24 lg:left-4 lg:right-10">
        <div className="pointer-events-auto flex items-center gap-2 pb-1">
          {slides.map((media, index) => (
            <button
              aria-current={safeIndex === index ? 'true' : undefined}
              aria-label={`Show featured title ${index + 1}: ${media.title}`}
              className={`h-1.5 rounded-full transition-all ${
                safeIndex === index
                  ? 'w-7 bg-white shadow-[0_0_10px_rgba(255,255,255,0.65)]'
                  : 'w-2 bg-white/35 hover:bg-white/70'
              }`}
              key={media.id}
              onClick={() => setActiveIndex(index)}
              type="button"
            />
          ))}
        </div>

        <div className="pointer-events-auto flex flex-col items-end gap-3">
          {activeHasPreview && (
            <button
              aria-label={muted ? 'Unmute preview audio' : 'Mute preview audio'}
              className="grid h-9 w-9 place-items-center rounded-full bg-black/55 text-white/90 ring-1 ring-white/20 backdrop-blur-md transition hover:bg-white/20 hover:text-white"
              onClick={() => setMuted((m) => !m)}
              title={muted ? 'Unmute preview' : 'Mute preview'}
              type="button"
            >
              <Icon className="h-4 w-4" name={muted ? 'mute' : 'volume'} />
            </button>
          )}

          {slides.length > 1 && (
            <div className="hidden items-center gap-1.5 rounded-xl bg-black/30 p-1.5 backdrop-blur-md md:flex">
              <button
                aria-label="Previous slide"
                className="grid h-9 w-7 place-items-center rounded-md text-white/70 transition hover:bg-white/10 hover:text-white"
                onClick={() => stepSlide(-1)}
                type="button"
              >
                <Icon className="h-4 w-4" name="chevronLeft" />
              </button>
              <div
                aria-label="Featured title previews"
                className="hotstar-scroll-hide flex max-w-[min(60vw,450px)] items-center gap-2 overflow-x-auto scroll-smooth"
                ref={thumbnailStripRef}
                role="group"
              >
                {slides.map((media, index) => {
                  const thumb = media.backdropUrl || media.image
                  const isActive = safeIndex === index
                  return (
                    <button
                      aria-label={`Jump to ${media.title}`}
                      className={`relative h-10 w-[72px] shrink-0 overflow-hidden rounded-md transition-all ${
                        isActive
                          ? 'scale-105 ring-2 ring-white shadow-lg shadow-black/80'
                          : 'opacity-50 ring-1 ring-white/20 hover:opacity-100'
                      }`}
                      data-slide-index={index}
                      key={media.id}
                      onClick={() => setActiveIndex(index)}
                      type="button"
                    >
                      {thumb ? (
                        <img alt="" className="h-full w-full object-cover" src={thumb} />
                      ) : (
                        <span className="grid h-full w-full place-items-center bg-[#16181f] px-1 text-[9px] font-bold text-white/80">
                          {media.title}
                        </span>
                      )}
                    </button>
                  )
                })}
              </div>
              <button
                aria-label="Next slide"
                className="grid h-9 w-7 place-items-center rounded-md text-white/70 transition hover:bg-white/10 hover:text-white"
                onClick={() => stepSlide(1)}
                type="button"
              >
                <Icon className="h-4 w-4" name="chevronRight" />
              </button>
            </div>
          )}
        </div>
      </div>
    </section>
  )
}

export default HeroBanner
