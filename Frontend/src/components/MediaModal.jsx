import QRCode from 'qrcode'
import { useEffect, useMemo, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import { formatDurationLabel } from '../utils/duration.js'
import Icon from './Icon.jsx'
import RazorpayPaymentModal from './RazorpayPaymentModal.jsx'

function MediaModal({
  media,
  plans = [],
  profileId = 'Person',
  initialRating = 0,
  isFavorite = false,
  onFavorite,
  onClose,
  onPlay,
  onRate,
  onRateComplete,
  onSelectMedia,
  onSubscriptionUpdated,
}) {
  const [isPlaying, setIsPlaying] = useState(false)
  const [rating, setRating] = useState(initialRating)
  const [hoverRating, setHoverRating] = useState(0)
  const isSeries = (media?.type || '').toLowerCase() === 'series'
  const [activeTab, setActiveTab] = useState(isSeries ? 'Episodes' : 'About')
  const [downloaded, setDownloaded] = useState(false)
  const [details, setDetails] = useState(null)
  const [seriesInfo, setSeriesInfo] = useState(null)
  const [movieAudioTracks, setMovieAudioTracks] = useState(null)
  const [movieSubtitleTracks, setMovieSubtitleTracks] = useState(null)
  const [selectedSeasonIdx, setSelectedSeasonIdx] = useState(0)
  const [entitlement, setEntitlement] = useState(null)
  const [paymentModal, setPaymentModal] = useState(null)
  const [homeTheatreOpen, setHomeTheatreOpen] = useState(false)
  const [homeTheatreQr, setHomeTheatreQr] = useState(null)
  const [homeTheatreQrError, setHomeTheatreQrError] = useState(null)
  const [shareLinkCopied, setShareLinkCopied] = useState(false)
  const homeTheatreLink = useMemo(() => {
    const url = new URL('/home', window.location.origin)
    url.searchParams.set('play', media.id)
    return url.toString()
  }, [media.id])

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
    cineflickApi.checkMediaEntitlement(media.id)
      .then((res) => {
        if (!cancelled && res) setEntitlement(res)
      })
      .catch(() => {})
    if ((media.type || '').toLowerCase() === 'series') {
      cineflickApi.getSeriesDetails(media.id, profileId)
        .then((res) => {
          if (!cancelled && res) setSeriesInfo(res)
        })
        .catch(() => {})
    } else if ((media.type || '').toLowerCase() === 'movie') {
      cineflickApi.getMovieAudioTracks(media.id, profileId)
        .then((res) => {
          if (!cancelled && Array.isArray(res?.audioTracks)) {
            setMovieAudioTracks(res.audioTracks)
          }
        })
        .catch(() => {})
      cineflickApi.getMovieSubtitles(media.id, profileId)
        .then((res) => {
          if (!cancelled && Array.isArray(res?.subtitleTracks)) {
            setMovieSubtitleTracks(res.subtitleTracks)
          }
        })
        .catch(() => {})
    }
    return () => { cancelled = true }
  }, [media?.id, media?.type, profileId])

  useEffect(() => {
    if (!homeTheatreOpen) return undefined
    let cancelled = false
    QRCode.toDataURL(homeTheatreLink, {
      errorCorrectionLevel: 'M',
      margin: 1,
      width: 256,
      color: { dark: '#111116', light: '#ffffff' },
    })
      .then((dataUrl) => {
        if (!cancelled) setHomeTheatreQr({ link: homeTheatreLink, dataUrl })
      })
      .catch((error) => {
        console.error('Unable to generate Home Theatre QR code.', error)
        if (!cancelled) {
          setHomeTheatreQrError({
            link: homeTheatreLink,
            message: 'Could not generate the QR code. You can still use the link below.',
          })
        }
      })
    return () => { cancelled = true }
  }, [homeTheatreLink, homeTheatreOpen])

  async function copyHomeTheatreLink() {
    try {
      await navigator.clipboard.writeText(homeTheatreLink)
      setShareLinkCopied(true)
    } catch (error) {
      console.error('Unable to copy the Home Theatre link.', error)
      setShareLinkCopied(false)
    }
  }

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
        className="relative my-auto w-full max-w-[880px] overflow-hidden rounded-2xl border border-white/10 bg-midnight-900 shadow-2xl shadow-black/80"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Hero image */}
        <div className="relative aspect-[16/8] min-h-[260px] overflow-hidden bg-slate-900">
          <img
            alt={media.title}
            className="absolute inset-0 h-full w-full object-cover object-top opacity-85"
            src={media.backdropUrl || media.image}
          />
          <div className="absolute inset-0 bg-gradient-to-t from-midnight-900 via-midnight-900/35 to-black/30" />
          <div className="absolute inset-0 bg-gradient-to-r from-midnight-900/90 via-midnight-900/30 to-transparent" />

          {/* Close */}
          <button
            aria-label="Close"
            className="absolute right-4 top-4 grid h-9 w-9 place-items-center rounded-full bg-black/55 text-white backdrop-blur transition hover:bg-black/80"
            onClick={onClose}
            type="button"
          >
            <Icon name="close" className="h-4 w-4" />
          </button>

          {/* Play/List on image */}
          <div className="absolute inset-x-7 bottom-5 flex flex-wrap items-center gap-3 sm:inset-x-10 sm:bottom-7">
            {((entitlement && !entitlement.entitled) || (!entitlement && media.accessTier === 'PREMIUM')) ? (
              <>
                {plans.length > 0 && (
                  <button
                    className="flex h-11 items-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 px-6 text-xs font-bold text-white shadow-lg shadow-blue-900/40 transition hover:from-blue-500 hover:to-indigo-500"
                    onClick={() => setPaymentModal({ mode: 'SUBSCRIPTION', plan: plans.find((p) => p.highlight) || plans[0] })}
                    type="button"
                  >
                    <Icon name="crown" className="h-4 w-4" />
                    Subscribe to Watch
                  </button>
                )}
                {entitlement?.rentalPrice > 0 && (
                  <button
                    className="h-11 rounded-xl border border-amber-400/40 bg-amber-500/20 px-4 text-xs font-bold text-amber-200 backdrop-blur transition hover:bg-amber-500/30"
                    onClick={() => setPaymentModal({ mode: 'MOVIE_RENTAL' })}
                    type="button"
                  >
                    Rent ₹{entitlement.rentalPrice} ({entitlement.rentalHours || 48}h)
                  </button>
                )}
                {entitlement?.purchasePrice > 0 && (
                  <button
                    className="h-11 rounded-xl border border-white/25 bg-white/10 px-4 text-xs font-bold text-white backdrop-blur transition hover:bg-white/20"
                    onClick={() => setPaymentModal({ mode: 'MOVIE_PURCHASE' })}
                    type="button"
                  >
                    Buy ₹{entitlement.purchasePrice}
                  </button>
                )}
              </>
            ) : (
              <>
                <button
                  className="flex h-11 min-w-[180px] items-center justify-center gap-2.5 rounded-xl bg-blue-500 px-7 text-sm font-bold text-white shadow-lg shadow-red-900/30 transition hover:bg-blue-400"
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
                  type="button"
                >
                  <Icon name={isPlaying ? 'pause' : 'play'} className="h-4 w-4" />
                  {isPlaying ? 'Pause' : (isSeries && seriesInfo?.continueWatchingEpisode ? 'Watch Episode' : 'Watch Now')}
                </button>
                {!isSeries && media.type === 'Movie' && (
                  <button
                    className="inline-flex h-11 items-center gap-2 rounded-xl border border-white/25 bg-white/10 px-4 text-xs font-bold text-white backdrop-blur transition hover:border-blue-400/60 hover:bg-blue-500/20"
                    onClick={() => {
                      setShareLinkCopied(false)
                      setHomeTheatreOpen(true)
                    }}
                    type="button"
                  >
                    <Icon className="h-4 w-4" name="tv" />
                    Home Theatre
                  </button>
                )}
              </>
            )}
            {onFavorite && (
              <button
                aria-label={isFavorite ? 'Remove from Watchlist' : 'Add to Watchlist'}
                aria-pressed={isFavorite}
                className={`grid h-11 w-11 place-items-center rounded-xl border backdrop-blur transition ${
                  isFavorite
                    ? 'border-[#38bdf8]/70 bg-[#095ae5]/40 text-[#93c5fd]'
                    : 'border-white/25 bg-white/10 text-white hover:bg-white/20'
                }`}
                onClick={onFavorite}
                title={isFavorite ? 'In Watchlist' : 'Add to Watchlist'}
                type="button"
              >
                <Icon name={isFavorite ? 'check' : 'plus'} className="h-4 w-4" />
              </button>
            )}
            <button
              aria-label={downloaded ? 'Remove download' : 'Download'}
              className={`grid h-11 w-11 place-items-center rounded-xl border backdrop-blur transition ${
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
            <span>{formatDurationLabel(media.duration)}</span>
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
            {movieAudioTracks && movieAudioTracks.length > 0 ? (
              <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-300">
                Audio: {movieAudioTracks.map((t) => t.languageName).join(' · ')}
              </span>
            ) : media.languages?.length ? (
              <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
                {media.languages.join(' · ')}
              </span>
            ) : null}
            {(!movieSubtitleTracks || movieSubtitleTracks.length > 0) && (
              <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
                {movieSubtitleTracks?.length
                  ? `Subtitles: ${movieSubtitleTracks.map((s) => s.languageName).join(' · ')}`
                  : 'Subtitles'}
              </span>
            )}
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
                                  {ep.description || formatDurationLabel(ep.duration)}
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
                <p><span className="text-slate-500">Duration:</span> {formatDurationLabel(media.duration)}</p>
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
                      <p className="mt-0.5 text-[10px] text-slate-500">{tr.type} · {formatDurationLabel(tr.duration)}</p>
                    </div>
                    <Icon name="play" className="h-4 w-4 text-blue-400" />
                  </button>
                ))) : (
                  <p className="text-xs text-slate-500 sm:col-span-2">No trailers uploaded yet.</p>
                )}
              </div>
            )}

            {activeTab === 'Similar' && (
              <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4">
                {(details?.similar || []).length > 0 ? (details.similar.map((sim) => (
                  <button
                    className="group overflow-hidden rounded-xl border border-white/[0.06] bg-white/[0.03] text-left transition hover:border-white/25"
                    key={sim.id}
                    onClick={() => onSelectMedia?.(sim)}
                    type="button"
                  >
                    <div className="aspect-[2/3] overflow-hidden bg-[#16181f]">
                      <img alt={sim.title} className="h-full w-full object-cover transition duration-300 group-hover:scale-105" src={sim.image} />
                    </div>
                    <div className="p-2.5">
                      <p className="truncate text-xs font-semibold text-white">{sim.title}</p>
                      <p className="text-[10px] text-slate-500">{sim.genre} · {sim.year}</p>
                    </div>
                  </button>
                ))) : (
                  <p className="col-span-full text-xs text-slate-500">No similar titles found.</p>
                )}
              </div>
            )}
          </div>
        </div>
      </div>

      <RazorpayPaymentModal
        media={media}
        mode={paymentModal?.mode || 'SUBSCRIPTION'}
        onClose={() => setPaymentModal(null)}
        onVerified={() => {
          cineflickApi.checkMediaEntitlement(media.id).then((res) => res && setEntitlement(res)).catch(() => {})
          onSubscriptionUpdated?.()
        }}
        open={Boolean(paymentModal)}
        plan={paymentModal?.plan}
      />

      {homeTheatreOpen && (
        <div
          className="fixed inset-0 z-[70] grid place-items-center bg-black/80 p-4 backdrop-blur-sm"
          onClick={(event) => {
            event.stopPropagation()
            setHomeTheatreOpen(false)
          }}
        >
          <section
            aria-labelledby="home-theatre-title"
            aria-modal="true"
            className="relative w-full max-w-sm rounded-2xl border border-white/10 bg-[#16181f] p-5 text-center shadow-2xl"
            onClick={(event) => event.stopPropagation()}
            role="dialog"
          >
            <button
              aria-label="Close Home Theatre"
              className="absolute right-3 top-3 grid h-8 w-8 place-items-center rounded-full bg-white/10 text-white transition hover:bg-white/20"
              onClick={() => setHomeTheatreOpen(false)}
              type="button"
            >
              <Icon className="h-4 w-4" name="close" />
            </button>
            <Icon className="mx-auto h-6 w-6 text-blue-400" name="tv" />
            <h2 className="mt-2 text-lg font-bold text-white" id="home-theatre-title">
              Watch on another device
            </h2>
            <p className="mt-1 text-xs text-slate-400">
              Scan this code to open {media.title}. Playback resumes from your saved progress when available.
            </p>
            <div className="mx-auto mt-4 grid min-h-[256px] w-[256px] place-items-center rounded-xl bg-white p-2">
              {homeTheatreQr?.link === homeTheatreLink ? (
                <img alt={`QR code to watch ${media.title}`} className="h-60 w-60" src={homeTheatreQr.dataUrl} />
              ) : homeTheatreQrError?.link === homeTheatreLink ? (
                <p className="px-4 text-xs text-red-600" role="alert">{homeTheatreQrError.message}</p>
              ) : (
                <p className="text-xs text-slate-600">Generating QR code…</p>
              )}
            </div>
            <div className="mt-4 text-left">
              <label className="text-xs font-semibold text-slate-300" htmlFor="home-theatre-share-link">
                Or share this movie link
              </label>
              <div className="mt-1.5 flex gap-2">
                <input
                  className="min-w-0 flex-1 rounded-lg border border-white/10 bg-black/30 px-2.5 py-2 text-[11px] text-slate-200"
                  id="home-theatre-share-link"
                  onFocus={(event) => event.target.select()}
                  readOnly
                  value={homeTheatreLink}
                />
                <button
                  className="shrink-0 rounded-lg bg-gradient-to-r from-orange-500 to-blue-500 px-3 py-2 text-xs font-bold text-white transition hover:brightness-110"
                  onClick={copyHomeTheatreLink}
                  type="button"
                >
                  {shareLinkCopied ? 'Copied' : 'Copy link'}
                </button>
              </div>
            </div>
          </section>
        </div>
      )}
    </div>
  )
}

export default MediaModal
