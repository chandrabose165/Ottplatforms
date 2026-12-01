import { useEffect, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import Icon from './Icon.jsx'

function MediaModal({ media, profileId = 'Person', initialRating = 0, onClose, onPlay, onRate, onRateComplete, onSelectMedia }) {
  const [isPlaying, setIsPlaying] = useState(false)
  const [rating, setRating] = useState(initialRating)
  const [hoverRating, setHoverRating] = useState(0)
  const isSeries = (media?.type || '').toLowerCase() === 'series'
  const [activeTab, setActiveTab] = useState(isSeries ? 'Episodes' : 'About')
  const [downloaded, setDownloaded] = useState(false)
  const [details, setDetails] = useState(null)
  const [seriesInfo, setSeriesInfo] = useState(null)
  const [selectedSeasonIdx, setSelectedSeasonIdx] = useState(0)

  useEffect(() => {
    if (!media?.id) return undefined
    let cancelled = false
    cineflickApi.getMediaDetails(media.id, profileId)
      .then((res) => {
        if (cancelled || !res) return
        setDetails(res)
        if (typeof res.userRating === 'number' && res.userRating > 0) setRating(res.userRating)
        setDownloaded(Boolean(res.downloaded))
      })
      .catch(() => {})
    if ((media.type || '').toLowerCase() === 'series') {
      cineflickApi.getSeriesDetails(media.id, profileId)
        .then((res) => {
          if (!cancelled && res) setSeriesInfo(res)
        })
        .catch(() => {})
    }
    return () => { cancelled = true }
  }, [media?.id, media?.type, profileId])

  async function toggleDownload() {
    if (!getAuthToken() || !media?.id) {
      setDownloaded((v) => !v)
      return
    }
    try {
      if (downloaded) {
        await cineflickApi.removeDownload(media.id)
        setDownloaded(false)
      } else {
        await cineflickApi.addDownload(media.id, '1080p')
        setDownloaded(true)
      }
    } catch {
      // ignore if offline
    }
  }

  function handleRate(stars) {
    setRating(stars)
    onRate?.(media.id, stars)
    if (getAuthToken() && media?.id) {
      cineflickApi.rateMedia(media.id, stars)
        .then(() => onRateComplete?.())
        .catch(() => {})
    }
  }

  useEffect(() => {
    const handleKey = (e) => { if (e.key === 'Escape') onClose() }
    document.body.style.overflow = 'hidden'
    window.addEventListener('keydown', handleKey)
    return () => {
      window.removeEventListener('keydown', handleKey)
      document.body.style.overflow = ''
    }
  }, [onClose])

  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center overflow-y-auto bg-black/70 p-4 backdrop-blur-sm"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-label={`${media.title} details`}
    >
      <div
        className="relative my-auto w-full max-w-[820px] overflow-hidden rounded-2xl border border-white/10 bg-midnight-900 shadow-2xl shadow-black/60"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Hero image */}
        <div className="relative aspect-[16/7] min-h-[220px] overflow-hidden bg-slate-900">
          <img
            alt={media.title}
            className="absolute inset-0 h-full w-full object-cover opacity-70"
            src={media.image}
          />
          <div className="absolute inset-0 bg-gradient-to-t from-midnight-900 via-black/10 to-black/30" />

          {/* Close */}
          <button
            aria-label="Close"
            className="absolute right-4 top-4 grid h-9 w-9 place-items-center rounded-full bg-black/50 text-white backdrop-blur hover:bg-black/70"
            onClick={onClose}
          >
            <Icon name="close" className="h-4 w-4" />
          </button>

          {/* Play/List on image */}
          <div className="absolute inset-x-7 bottom-5 flex items-center gap-3 sm:inset-x-10 sm:bottom-7">
            <button
              className="flex h-11 items-center gap-2.5 rounded-full bg-blue-500 px-6 text-sm font-bold text-white transition hover:bg-blue-400"
              onClick={() => {
                const ep = seriesInfo?.continueWatchingEpisode
                if (onPlay) {
                  if (isSeries && ep) {
                    const seasonNum = seriesInfo?.seasons?.find((s) => s.id === ep.seasonId)?.seasonNumber || 1
                    onPlay({
                      ...media,
                      episodeId: ep.id,
                      seriesId: media.id,
                      title: `${media.title} · S${seasonNum}:E${ep.episodeNumber} ${ep.title}`,
                      duration: ep.duration,
                      elapsedSeconds: ep.elapsedSeconds || 0,
                      progress: ep.progress || 0,
                    })
                  } else {
                    onPlay()
                  }
                } else {
                  setIsPlaying((v) => !v)
                }
              }}
            >
              <Icon name={isPlaying ? 'pause' : 'play'} className="h-4 w-4" />
              {isPlaying ? 'Pause' : (isSeries && seriesInfo?.continueWatchingEpisode ? 'Watch Episode' : 'Play')}
            </button>
            <button
              aria-label={downloaded ? 'Remove download' : 'Download'}
              className={`grid h-11 w-11 place-items-center rounded-full border backdrop-blur transition ${
                downloaded
                  ? 'border-green-400/50 bg-green-500/20 text-green-300'
                  : 'border-white/25 bg-white/10 text-white hover:bg-white/20'
              }`}
              onClick={toggleDownload}
              type="button"
            >
              <Icon name={downloaded ? 'check' : 'download'} className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Details */}
        <div className="px-7 pb-8 pt-2 sm:px-10 sm:pb-10">
          {/* Meta chips */}
          <div className="flex flex-wrap items-center gap-x-3 gap-y-2 text-[11px] text-slate-400">
            <span className="font-bold text-blue-400">{media.rating}/10</span>
            <span className="text-white/20">|</span>
            <span>{media.year}</span>
            <span className="text-white/20">|</span>
            <span>{media.type}</span>
            <span className="text-white/20">|</span>
            <span>{media.duration}</span>
            <span className="rounded border border-white/20 px-1.5 py-0.5 text-[9px] font-semibold">HD</span>
            <span className="rounded border border-green-500/40 px-1.5 py-0.5 text-[9px] font-semibold text-green-400">CC</span>
          </div>

          <h2 className="mt-3 text-2xl font-black tracking-tight text-white sm:text-3xl">
            {media.title}
          </h2>
          <p className="mt-3 max-w-[640px] text-sm leading-6 text-slate-400">
            {media.description}
          </p>

          {/* Tags */}
          <div className="mt-5 flex flex-wrap gap-2">
            <span className="rounded-full bg-blue-500/20 px-3 py-1 text-[11px] font-medium text-blue-300">
              {media.genre}
            </span>
            <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
              {media.languages?.length ? media.languages.join(' · ') : 'Hindi · English'}
            </span>
            <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
              Subtitles
            </span>
            <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
              Dolby Atmos
            </span>
          </div>

          {/* Rate it */}
          <div className="mt-6 flex items-center gap-2">
            <span className="text-xs font-medium text-slate-400">Rate this:</span>
            <div className="flex gap-1">
              {[1, 2, 3, 4, 5].map((s) => (
                <button
                  key={s}
                  onClick={() => handleRate(s)}
                  onMouseEnter={() => setHoverRating(s)}
                  onMouseLeave={() => setHoverRating(0)}
                  className="transition"
                >
                  <Icon
                    name="star"
                    className={`h-5 w-5 ${
                      s <= (hoverRating || rating)
                        ? 'fill-amber-400 text-amber-400'
                        : 'text-slate-600'
                    }`}
                  />
                </button>
              ))}
            </div>
            {rating > 0 && (
              <span className="text-xs text-slate-500">Your rating: {rating}/5</span>
            )}
          </div>

          {/* Tabs */}
          <div className="mt-6 border-t border-white/[0.07] pt-5">
            <div className="flex gap-6 text-xs font-semibold">
              {[...(isSeries ? ['Episodes'] : []), 'About', 'Trailers', 'Similar'].map((t) => (
                <button
                  key={t}
                  onClick={() => setActiveTab(t)}
                  type="button"
                  className={activeTab === t
                    ? 'border-b-2 border-blue-500 pb-2 text-white'
                    : 'pb-2 text-slate-500 hover:text-white'}
                >
                  {t}
                </button>
              ))}
            </div>

            {activeTab === 'Episodes' && isSeries && (
              <div className="mt-4 space-y-3">
                {(seriesInfo?.seasons || []).length > 0 ? (
                  <>
                    <div className="flex flex-wrap gap-2">
                      {seriesInfo.seasons.map((s, idx) => (
                        <button
                          className={`rounded-lg border px-3 py-1.5 text-[11px] font-semibold transition ${
                            selectedSeasonIdx === idx
                              ? 'border-blue-500 bg-blue-500/20 text-white'
                              : 'border-white/10 text-slate-400 hover:text-white'
                          }`}
                          key={s.id}
                          onClick={() => setSelectedSeasonIdx(idx)}
                          type="button"
                        >
                          Season {s.seasonNumber}
                        </button>
                      ))}
                    </div>
                    <div className="space-y-2">
                      {(seriesInfo.seasons[selectedSeasonIdx]?.episodes || []).map((ep) => {
                        const seasonNum = seriesInfo.seasons[selectedSeasonIdx].seasonNumber
                        return (
                          <div
                            className="flex items-center justify-between gap-3 rounded-xl border border-white/[0.07] bg-white/[0.03] p-3"
                            key={ep.id}
                          >
                            <div className="flex min-w-0 items-center gap-3">
                              {ep.thumbnailUrl && (
                                <img alt={ep.title} className="h-12 w-20 shrink-0 rounded-lg object-cover" src={ep.thumbnailUrl} />
                              )}
                              <div className="min-w-0">
                                <p className="truncate text-xs font-bold text-white">
                                  E{ep.episodeNumber}. {ep.title}
                                </p>
                                <p className="mt-0.5 line-clamp-1 text-[11px] text-slate-400">
                                  {ep.description || ep.duration}
                                  {ep.progress > 0 ? ` · ${ep.progress}% watched` : ''}
                                </p>
                              </div>
                            </div>
                            <button
                              className="shrink-0 rounded-lg bg-blue-500 px-3 py-1.5 text-[11px] font-bold text-white hover:bg-blue-400"
                              onClick={() => onPlay?.({
                                ...media,
                                episodeId: ep.id,
                                seriesId: media.id,
                                title: `${media.title} · S${seasonNum}:E${ep.episodeNumber} ${ep.title}`,
                                duration: ep.duration,
                                elapsedSeconds: ep.elapsedSeconds || 0,
                                progress: ep.progress || 0,
                              })}
                              type="button"
                            >
                              Play
                            </button>
                          </div>
                        )
                      })}
                      {(seriesInfo.seasons[selectedSeasonIdx]?.episodes || []).length === 0 && (
                        <p className="text-xs text-slate-500">No episodes uploaded in this season yet.</p>
                      )}
                    </div>
                  </>
                ) : (
                  <p className="text-xs text-slate-500">No seasons or episodes published for this series yet.</p>
                )}
              </div>
            )}

            {activeTab === 'About' && (
              <div className="mt-4 grid gap-2 text-xs text-slate-400 sm:grid-cols-2">
                <p><span className="text-slate-500">Genre:</span> {media.genre}</p>
                <p><span className="text-slate-500">Release Year:</span> {media.year}</p>
                <p><span className="text-slate-500">Audio:</span> {media.languages?.join(', ') || media.originalLanguage || 'English'}</p>
                <p><span className="text-slate-500">Duration:</span> {media.duration}</p>
                {media.country && <p><span className="text-slate-500">Country:</span> {media.country}</p>}
                {media.ageRating && <p><span className="text-slate-500">Age Rating:</span> {media.ageRating}</p>}
              </div>
            )}

            {activeTab === 'Cast' && (
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {(details?.cast || []).map((member) => (
                  <div className="flex items-center gap-3 rounded-xl border border-white/[0.06] bg-white/[0.03] p-3" key={member.name}>
                    <span className="grid h-9 w-9 place-items-center rounded-full bg-blue-500/20 text-xs font-bold text-blue-300">
                      {member.initial}
                    </span>
                    <div>
                      <p className="text-xs font-semibold text-white">{member.name}</p>
                      <p className="text-[11px] text-slate-500">{member.role}</p>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {activeTab === 'Trailers' && (
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {(details?.trailers || []).length > 0 ? (details.trailers.map((tr) => (
                  <button
                    className="flex items-center justify-between rounded-xl border border-white/[0.06] bg-white/[0.03] p-3 text-left transition hover:border-blue-500/40"
                    key={tr.id}
                    onClick={() => onPlay?.(tr.trailerUrl
                      ? {
                          ...media,
                          title: tr.title || `${media.title} — Trailer`,
                          duration: tr.duration || 'Trailer',
                          liveStreamUrl: tr.trailerUrl,
                          isTrailer: true,
                        }
                      : undefined)}
                    type="button"
                  >
                    <div>
                      <p className="text-xs font-semibold text-white">{tr.title}</p>
                      <p className="mt-0.5 text-[10px] text-slate-500">{tr.type} · {tr.duration}</p>
                    </div>
                    <Icon name="play" className="h-4 w-4 text-blue-400" />
                  </button>
                ))) : (
                  <p className="text-xs text-slate-500 sm:col-span-2">No trailers uploaded yet.</p>
                )}
              </div>
            )}

            {activeTab === 'Similar' && (
              <div className="mt-4 grid gap-3 sm:grid-cols-3">
                {(details?.similar || []).length > 0 ? (details.similar.map((sim) => (
                  <button
                    className="flex items-center gap-2.5 rounded-xl border border-white/[0.06] bg-white/[0.03] p-2 text-left transition hover:border-white/25"
                    key={sim.id}
                    onClick={() => onSelectMedia?.(sim)}
                    type="button"
                  >
                    <img alt={sim.title} className="h-12 w-9 rounded object-cover" src={sim.image} />
                    <div className="min-w-0">
                      <p className="truncate text-xs font-semibold text-white">{sim.title}</p>
                      <p className="text-[10px] text-slate-500">{sim.genre} · {sim.year}</p>
                    </div>
                  </button>
                ))) : (
                  <p className="text-xs text-slate-500 sm:col-span-3">No similar titles found.</p>
                )}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}

export default MediaModal
