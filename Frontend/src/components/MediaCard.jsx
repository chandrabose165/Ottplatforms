import Hls from 'hls.js'
import { useEffect, useRef, useState } from 'react'
import { formatDurationLabel, parseDurationSeconds } from '../utils/duration.js'
import Icon from './Icon.jsx'

const POSTER_PREVIEW_HOVER_DELAY_MS = 1000

function formatRemainingDuration(durationText, progress) {
  if (!durationText || !Number.isFinite(progress) || progress <= 0 || progress >= 100) return ''
  const totalMinutes = Math.floor(parseDurationSeconds(durationText) / 60)
  if (!totalMinutes || totalMinutes <= 0) return ''
  const remainingMinutes = Math.max(1, Math.round((totalMinutes * (100 - progress)) / 100))
  if (remainingMinutes >= 60) {
    const hrs = Math.floor(remainingMinutes / 60)
    const mins = remainingMinutes % 60
    return mins > 0 ? `${hrs}h ${mins}m left` : `${hrs}h left`
  }
  return `${remainingMinutes}m left`
}

function MediaCard({
  media,
  isFavorite = false,
  onFavorite,
  onSelect,
  onPlay,
  onRemove,
  variant = 'portrait',
  ottStyle = false,
  fluid = false,
}) {
  const [failedSrc, setFailedSrc] = useState(null)
  const [previewActive, setPreviewActive] = useState(false)
  const previewRef = useRef(null)
  const previewHoverTimerRef = useRef(null)
  const isLandscape = variant === 'landscape'
  const artworkSrc = isLandscape ? (media?.backdropUrl || media?.image) : media?.image
  const previewUrl = media?.trailerUrl || media?.previewUrl || ''
  const imageFailed = !artworkSrc || failedSrc === artworkSrc
  const progressValue = Math.max(0, Math.min(100, Math.round(Number(media?.progress) || 0)))
  const isPremium = media?.accessTier === 'PREMIUM' || media?.subscriptionRequired
  const qualityBadge = media?.originalResolution || (media?.hlsAvailable ? 'HD' : '')
  const remainingLabel = isLandscape ? formatRemainingDuration(media?.duration, progressValue) : ''

  useEffect(() => () => {
    if (previewHoverTimerRef.current !== null) {
      window.clearTimeout(previewHoverTimerRef.current)
    }
  }, [])

  useEffect(() => {
    const video = previewRef.current
    if (!previewActive || isLandscape || !previewUrl || !video) return undefined

    let hls = null
    let cancelled = false
    const isHls = String(previewUrl).toLowerCase().split('?')[0].endsWith('.m3u8')

    if (isHls && Hls.isSupported()) {
      hls = new Hls({ enableWorker: true, lowLatencyMode: false, maxBufferLength: 8 })
      hls.loadSource(previewUrl)
      hls.attachMedia(video)
      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        if (!cancelled) video.play().catch(() => {})
      })
      hls.on(Hls.Events.ERROR, (_event, data) => {
        if (!cancelled && data?.fatal) setPreviewActive(false)
      })
    } else if (isHls && !video.canPlayType('application/vnd.apple.mpegurl')) {
      setPreviewActive(false)
    } else {
      video.src = previewUrl
      video.play().catch(() => {})
    }

    return () => {
      cancelled = true
      hls?.destroy()
      video.pause()
      video.removeAttribute('src')
      video.load()
    }
  }, [isLandscape, previewActive, previewUrl])

  if (isLandscape) {
    return (
      <article
        className={`group relative cursor-pointer ${
          fluid ? 'w-full' : 'w-[240px] shrink-0 snap-start sm:w-[290px] lg:w-[310px]'
        }`}
      >
        <div
          className="relative aspect-video overflow-hidden rounded-xl bg-[#16181f] shadow-lg shadow-black/50 transition-all duration-300 group-hover:z-20 group-hover:scale-[1.04] group-hover:ring-1 group-hover:ring-white/15 group-hover:shadow-[0_20px_40px_rgba(0,0,0,0.9)]"
          onClick={onSelect}
        >
          {imageFailed ? (
            <div
              aria-label={`${media.title} artwork unavailable`}
              className="flex h-full flex-col items-center justify-center gap-2 bg-gradient-to-br from-[#1b2438] via-[#121622] to-[#0f1014] px-4 text-center"
              role="img"
            >
              <Icon className="h-7 w-7 text-[#38bdf8]/80" name="play" />
              <span className="line-clamp-1 text-xs font-semibold text-slate-200">{media.title}</span>
            </div>
          ) : (
            <img
              alt={media.title}
              className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-105"
              loading="lazy"
              onError={() => setFailedSrc(artworkSrc)}
              src={artworkSrc}
            />
          )}

          <div className="absolute inset-0 bg-gradient-to-t from-[#0f1014] via-[#0f1014]/35 to-transparent" />
          {onRemove && (
            <button
              aria-label={`Remove ${media.title} from Continue Watching`}
              className="absolute right-2 top-2 z-40 grid h-7 w-7 place-items-center rounded-full border border-white/20 bg-black/70 text-white/90 shadow-lg backdrop-blur transition hover:border-red-400/70 hover:bg-red-500 hover:text-white"
              onClick={(event) => {
                event.stopPropagation()
                onRemove()
              }}
              title="Remove from Continue Watching"
              type="button"
            >
              <Icon className="h-3.5 w-3.5" name="close" />
            </button>
          )}

          {(isPremium || qualityBadge) && (
            <div className="absolute left-2.5 top-2.5 flex items-center gap-1.5">
              {isPremium && (
                <span className="inline-flex items-center gap-1 rounded bg-gradient-to-r from-amber-300 to-amber-500 px-1.5 py-0.5 text-[8px] font-extrabold uppercase tracking-wider text-slate-950 shadow">
                  <Icon className="h-2.5 w-2.5 text-slate-950" name="crown" />
                  Premium
                </span>
              )}
              {qualityBadge && (
                <span className="rounded bg-black/65 px-1.5 py-0.5 text-[8px] font-bold uppercase tracking-wider text-[#93c5fd] backdrop-blur-sm">
                  {qualityBadge}
                </span>
              )}
            </div>
          )}

          <div className="absolute inset-x-3 bottom-3 flex items-end justify-between gap-2">
            <div className="flex min-w-0 items-center gap-2.5">
              <button
                aria-label={`Resume ${media.title}`}
                className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-white/95 text-[#0f1014] shadow-lg transition group-hover:scale-105 group-hover:bg-[#ef4444] group-hover:text-white"
                onClick={(e) => {
                  e.stopPropagation()
                  if (onPlay) onPlay()
                  else onSelect?.()
                }}
                type="button"
              >
                <Icon className="h-4 w-4" name="play" />
              </button>
              <div className="min-w-0">
                <p className="truncate text-xs font-bold text-white drop-shadow">{media.title}</p>
                {remainingLabel && (
                  <p className="truncate text-[10px] font-medium text-slate-300">{remainingLabel}</p>
                )}
              </div>
            </div>
            {progressValue > 0 && !remainingLabel && (
              <span className="shrink-0 rounded bg-black/70 px-1.5 py-0.5 text-[10px] font-semibold text-slate-200 backdrop-blur-sm">
                {progressValue}%
              </span>
            )}
          </div>

          {progressValue > 0 && (
            <div className="absolute inset-x-0 bottom-0 h-1 bg-white/25">
              <div
                className="h-full bg-gradient-to-r from-[#095ae5] to-[#38bdf8]"
                style={{ width: `${progressValue}%` }}
              />
            </div>
          )}
        </div>
      </article>
    )
  }

  return (
    <article
      className={`group relative cursor-pointer ${
        fluid
          ? 'w-full'
          : ottStyle
            ? 'w-[148px] shrink-0 snap-start sm:w-[176px] lg:w-[194px] xl:w-[204px]'
            : 'w-[152px] shrink-0 snap-start sm:w-[176px] lg:w-[190px]'
      }`}
      onMouseEnter={() => {
        if (!previewUrl || previewActive || previewHoverTimerRef.current !== null) return
        previewHoverTimerRef.current = window.setTimeout(() => {
          previewHoverTimerRef.current = null
          setPreviewActive(true)
        }, POSTER_PREVIEW_HOVER_DELAY_MS)
      }}
      onMouseLeave={() => {
        if (previewHoverTimerRef.current !== null) {
          window.clearTimeout(previewHoverTimerRef.current)
          previewHoverTimerRef.current = null
        }
        setPreviewActive(false)
      }}
    >
      <div
        className={`relative aspect-[2/3] overflow-hidden rounded-xl bg-[#16181f] transition-all duration-300 ${
          ottStyle
            ? 'shadow-md shadow-black/50 group-hover:z-30 group-hover:scale-[1.08] group-hover:ring-1 group-hover:ring-white/15 group-hover:shadow-[0_24px_48px_rgba(0,0,0,0.95)]'
            : 'border border-white/[0.06] shadow-md shadow-black/40 group-hover:-translate-y-1 group-hover:border-[#38bdf8]/45'
        }`}
        onClick={onSelect}
      >
        {imageFailed ? (
          <div
            aria-label={`${media.title} artwork unavailable`}
            className="flex h-full flex-col items-center justify-center gap-3 bg-gradient-to-br from-[#1b2438] via-[#121622] to-[#0f1014] px-3 text-center"
            role="img"
          >
            <Icon className="h-8 w-8 text-[#38bdf8]/75" name="play" />
            <span className="text-xs font-semibold text-slate-200">{media.title}</span>
          </div>
        ) : (
          <img
            alt={media.title}
            className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-105"
            loading="lazy"
            onError={() => setFailedSrc(artworkSrc)}
            src={artworkSrc}
          />
        )}

        {previewActive && previewUrl && (
          <video
            aria-label={`${media.title} trailer preview`}
            autoPlay
            className="pointer-events-none absolute inset-0 z-10 h-full w-full object-cover"
            muted
            onEnded={() => setPreviewActive(false)}
            onError={() => setPreviewActive(false)}
            playsInline
            poster={artworkSrc || undefined}
            preload="metadata"
            ref={previewRef}
          />
        )}

        {onRemove && (
          <button
            aria-label={`Remove ${media.title} from Continue Watching`}
            className="absolute right-2 top-2 z-40 grid h-7 w-7 place-items-center rounded-full border border-white/20 bg-black/70 text-white/90 shadow-lg backdrop-blur transition hover:border-red-400/70 hover:bg-red-500 hover:text-white"
            onClick={(event) => {
              event.stopPropagation()
              onRemove()
            }}
            title="Remove from Continue Watching"
            type="button"
          >
            <Icon className="h-3.5 w-3.5" name="close" />
          </button>
        )}

        {/* JioHotstar gradient reveal on hover */}
        <div
          aria-hidden="true"
          className="absolute inset-0 z-20 bg-gradient-to-t from-[#0f1014] via-[#0f1014]/75 to-transparent opacity-0 transition-opacity duration-300 group-hover:opacity-100"
        />

        {/* Hover Controls & Rich JioHotstar Card Details */}
        <div className="absolute inset-0 z-30 flex flex-col justify-end p-3 opacity-0 transition-opacity duration-300 group-hover:opacity-100">
          <div className="mb-2 flex items-center gap-1.5">
            <button
              className="flex h-8 flex-1 items-center justify-center gap-1 rounded-md bg-white px-2.5 text-[11px] font-bold text-[#0f1014] shadow transition hover:bg-[#ef4444] hover:text-white active:scale-95"
              onClick={(e) => {
                e.stopPropagation()
                if (onPlay) onPlay()
                else onSelect?.()
              }}
              type="button"
            >
              <Icon className="h-3.5 w-3.5" name="play" />
              Watch Now
            </button>
            {onFavorite && (
              <button
                aria-label={isFavorite ? `Remove ${media.title} from Watchlist` : `Add ${media.title} to Watchlist`}
                aria-pressed={isFavorite}
                className={`grid h-8 w-8 shrink-0 place-items-center rounded-md border backdrop-blur transition active:scale-95 ${
                  isFavorite
                    ? 'border-[#38bdf8]/70 bg-[#095ae5]/40 text-[#93c5fd]'
                    : 'border-white/25 bg-white/15 text-white hover:bg-white/25'
                }`}
                onClick={(e) => {
                  e.stopPropagation()
                  onFavorite()
                }}
                title={isFavorite ? 'In Watchlist' : 'Add to Watchlist'}
                type="button"
              >
                <Icon className="h-3.5 w-3.5" name={isFavorite ? 'check' : 'plus'} />
              </button>
            )}
          </div>

          {ottStyle && (
            <button
              className="line-clamp-1 text-left text-xs font-bold text-white drop-shadow"
              onClick={(event) => {
                event.stopPropagation()
                onSelect?.()
              }}
              type="button"
            >
              {media.title}
            </button>
          )}
          <div className="mt-0.5 flex flex-wrap items-center gap-1 text-[10px] font-semibold text-slate-200/90">
            {media.year && <span>{media.year}</span>}
            {media.duration && (
              <>
                {media.year && <span className="text-white/35">•</span>}
                <span>{formatDurationLabel(media.duration)}</span>
              </>
            )}
            {media.genre && (
              <>
                <span className="text-white/35">•</span>
                <span className="truncate">{media.genre}</span>
              </>
            )}
            {qualityBadge && (
              <>
                <span className="text-white/35">•</span>
                <span className="font-bold text-[#93c5fd]">{qualityBadge}</span>
              </>
            )}
          </div>
          {ottStyle && media.description && (
            <p className="mt-1 line-clamp-2 text-[10px] leading-3.5 text-slate-300/85">
              {media.description}
            </p>
          )}
        </div>

        {/* Top Badges */}
        <div className="absolute left-2 top-2 z-40 flex flex-col gap-1">
          {isPremium && (
            <span className="inline-flex items-center gap-0.5 rounded bg-gradient-to-r from-amber-300 to-amber-500 px-1.5 py-0.5 text-[8px] font-extrabold uppercase tracking-wider text-slate-950 shadow">
              <Icon className="h-2.5 w-2.5 text-slate-950" name="crown" />
              Premium
            </span>
          )}
          {!ottStyle && media.type === 'Series' && (
            <span className="rounded bg-[#095ae5]/90 px-1.5 py-0.5 text-[8px] font-bold uppercase tracking-wider text-white backdrop-blur">
              Series
            </span>
          )}
        </div>

        {/* Progress bar */}
        {progressValue > 0 && (
          <div className="absolute inset-x-0 bottom-0 z-40 h-1 bg-white/25">
            <div
              className="h-full bg-gradient-to-r from-[#095ae5] to-[#38bdf8]"
              style={{ width: `${progressValue}%` }}
            />
          </div>
        )}
      </div>

      {/* Preserve bottom metadata only outside JioHotstar image-first Home shelves */}
      {!ottStyle && (
        <button className="mt-2.5 w-full text-left" onClick={onSelect} type="button">
          <p className="truncate text-[13px] font-semibold text-slate-100 transition group-hover:text-white">
            {media.title}
          </p>
          <p className="mt-0.5 truncate text-[11px] text-slate-400">
            {media.genre || media.type}
            {media.year ? (
              <>
                <span className="px-1 text-slate-600">·</span>
                {media.year}
              </>
            ) : null}
          </p>
        </button>
      )}
    </article>
  )
}

export default MediaCard
