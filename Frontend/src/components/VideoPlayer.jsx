import Hls from 'hls.js'
import { useCallback, useEffect, useRef, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import Icon from './Icon.jsx'
import { subscriptionPlans as defaultPlans } from '../data/catalog.js'

function formatTime(seconds) {
  const safe = Math.max(0, Math.floor(seconds || 0))
  const hours = Math.floor(safe / 3600)
  const minutes = Math.floor((safe % 3600) / 60)
  const remainingSeconds = safe % 60

  return hours
    ? `${hours}:${String(minutes).padStart(2, '0')}:${String(remainingSeconds).padStart(2, '0')}`
    : `${minutes}:${String(remainingSeconds).padStart(2, '0')}`
}

function getDurationSeconds(duration, explicitDurationSeconds) {
  if (Number.isFinite(explicitDurationSeconds) && explicitDurationSeconds > 0) {
    return explicitDurationSeconds
  }
  const str = String(duration || '120 min')
  const hours = Number(str.match(/(\d+)\s*h/i)?.[1] || 0)
  const minutes = Number(str.match(/(\d+)\s*m(?:in)?/i)?.[1] || 0)
  return Math.max((hours * 60 + minutes) * 60, 60)
}

function parseVttTimeToSeconds(raw) {
  const parts = String(raw || '').trim().replace(',', '.').split(':')
  if (parts.length === 3) {
    return Number(parts[0]) * 3600 + Number(parts[1]) * 60 + Number(parts[2])
  }
  if (parts.length === 2) {
    return Number(parts[0]) * 60 + Number(parts[1])
  }
  return 0
}

function parseWebVttCues(vttText) {
  const normalized = String(vttText || '').replace(/^\uFEFF/, '').replace(/\r\n/g, '\n').replace(/\r/g, '\n')
  const blocks = normalized.split(/\n\s*\n/)
  const cues = []
  for (const block of blocks) {
    const lines = block.split('\n').map((l) => l.trim()).filter(Boolean)
    const timeIdx = lines.findIndex((l) => l.includes('-->'))
    if (timeIdx >= 0) {
      const [startRaw, endAndSettings] = lines[timeIdx].split('-->').map((s) => s.trim())
      const endRaw = String(endAndSettings || '').split(/\s+/)[0]
      const text = lines.slice(timeIdx + 1).join('\n').replace(/<[^>]+>/g, '')
      if (text) {
        cues.push({
          startSeconds: parseVttTimeToSeconds(startRaw),
          endSeconds: parseVttTimeToSeconds(endRaw),
          text,
        })
      }
    }
  }
  return cues
}

function VideoPlayer({ media, profileId = 'Person', plans = defaultPlans, hasSubscription, autoplayNextEpisode = true, onSubscribe, onProgressUpdate, onPlayNextEpisode, onClose }) {
  const [playing, setPlaying] = useState(true)
  const [muted, setMuted] = useState(false)
  const [buffering, setBuffering] = useState(false)
  const [playbackError, setPlaybackError] = useState('')
  const [hlsRetryNonce, setHlsRetryNonce] = useState(0)
  const [isFullscreen, setIsFullscreen] = useState(false)
  const [settingsOpen, setSettingsOpen] = useState(false)
  const [elapsedSeconds, setElapsedSeconds] = useState(media.elapsedSeconds || 0)
  const [videoDuration, setVideoDuration] = useState(null)
  const [quality, setQuality] = useState('Auto')
  const [activeAutoLabel, setActiveAutoLabel] = useState('')
  const [audio, setAudio] = useState(media.languages?.[0] || 'English')
  const [subs, setSubs] = useState('Off')
  const [loadedSubCues, setLoadedSubCues] = useState([])
  const [streamInfo, setStreamInfo] = useState(null)
  const [nextEpCountdown, setNextEpCountdown] = useState(null)
  const [showNextEpisodePrompt, setShowNextEpisodePrompt] = useState(false)
  const [connectionStatus, setConnectionStatus] = useState('')
  const [showControls, setShowControls] = useState(true)
  const [checkoutStep, setCheckoutStep] = useState(null)
  const [selectedPlan, setSelectedPlan] = useState(null)
  const [paymentMethod, setPaymentMethod] = useState('UPI')

  const containerRef = useRef(null)
  const videoRef = useRef(null)
  const hlsRef = useRef(null)
  const controlsTimer = useRef(null)
  const resumeRef = useRef(media.elapsedSeconds || 0)
  const lastSyncRef = useRef(-1)

  const mediaId = media?.id
  const episodeId = media?.episodeId || null
  const directStreamUrl = media?.liveStreamUrl || null
  const hlsActive = Boolean((streamInfo?.hlsAvailable && streamInfo?.masterPlaylistUrl) || directStreamUrl)
  const effectiveSourceUrl = directStreamUrl || streamInfo?.masterPlaylistUrl || null
  const isLiveOrSports = Boolean(media?.liveChannelId || media?.sportsEventId || media?.type === 'Live TV' || media?.isTrailer)
  const durationSeconds = getDurationSeconds(media.duration, videoDuration)
  const previewExpired = !isLiveOrSports && !hasSubscription && elapsedSeconds >= 60
  const playbackProgress = hasSubscription
    ? Math.min((elapsedSeconds / durationSeconds) * 100, 100)
    : Math.min((elapsedSeconds / Math.min(durationSeconds, 60)) * 100, 100)

  const computePercent = useCallback((seconds) => {
    if (seconds <= 0) return 0
    const raw = hasSubscription
      ? (seconds / durationSeconds) * 100
      : (seconds / Math.min(durationSeconds, 60)) * 100
    return Math.min(100, Math.max(1, Math.round(raw)))
  }, [durationSeconds, hasSubscription])

  const persistProgress = useCallback((seconds) => {
    if (isLiveOrSports) return
    const sec = Math.floor(seconds || 0)
    if (sec <= 0 || !mediaId) return
    const pct = computePercent(sec)
    onProgressUpdate?.(episodeId ? `ep-${episodeId}` : mediaId, pct, sec)
    if (getAuthToken()) {
      const payload = {
        profileId,
        elapsedSeconds: sec,
        progress: pct,
        quality,
        audio,
        subs,
      }
      if (episodeId) {
        cineflickApi.updateEpisodeProgress(episodeId, payload).catch(() => {})
      } else {
        cineflickApi.updatePlaybackProgress(mediaId, payload).catch(() => {})
      }
    }
  }, [audio, computePercent, episodeId, isLiveOrSports, mediaId, onProgressUpdate, profileId, quality, subs])

  // Load track metadata & resume state from backend
  useEffect(() => {
    if (!media?.id || directStreamUrl) return undefined
    let cancelled = false
    const loader = episodeId
      ? cineflickApi.getEpisodeStream(episodeId, profileId)
      : cineflickApi.getPlaybackStream(media.id, { profileId })
    loader
      .then((res) => {
        if (cancelled || !res) return
        setStreamInfo(res)
        if (res.selectedQuality) setQuality(res.selectedQuality)
        if (res.selectedAudio) setAudio(res.selectedAudio)
        if (res.selectedSubtitles) setSubs(res.selectedSubtitles)
        if (res.elapsedSeconds > 0 && (res.hasSubscription || res.elapsedSeconds < 60)) {
          setElapsedSeconds((curr) => {
            const next = curr === 0 ? res.elapsedSeconds : curr
            resumeRef.current = next
            return next
          })
        }
      })
      .catch((err) => {
        if (!cancelled && err?.message) {
          setPlaybackError(err.message)
        }
      })
    return () => { cancelled = true }
  }, [directStreamUrl, episodeId, media?.id, profileId])

  // Load real WebVTT cues when a subtitle track is chosen
  useEffect(() => {
    if (!media?.id || !subs || subs === 'Off') {
      return undefined
    }
    let cancelled = false
    const matchedSub = (streamInfo?.subtitleTracks || []).find(
      (s) => s.displayName === subs || s.languageName === subs || s.languageCode === subs,
    )
    const targetUrl = matchedSub?.subtitleUrl || streamInfo?.subtitleInfo?.subtitleUrl
    if (targetUrl) {
      cineflickApi.getSubtitleVttText(targetUrl)
        .then((text) => {
          if (!cancelled) {
            setLoadedSubCues(parseWebVttCues(text))
          }
        })
        .catch(() => {})
    }
    return () => { cancelled = true }
  }, [media?.id, streamInfo?.subtitleInfo?.subtitleUrl, streamInfo?.subtitleTracks, subs])

  const syncHlsSelections = useCallback((hlsInstance, nextQuality, nextAudio) => {
    if (!hlsInstance) return

    // Apply Video Quality without restarting
    if (!nextQuality || nextQuality === 'Auto') {
      hlsInstance.currentLevel = -1
    } else if (Array.isArray(hlsInstance.levels) && hlsInstance.levels.length > 0) {
      const targetHeight = Number(String(nextQuality).replace(/[^\d]/g, ''))
      const levelIdx = hlsInstance.levels.findIndex((lvl) => lvl.height === targetHeight)
      if (levelIdx >= 0) {
        hlsInstance.currentLevel = levelIdx
      }
    }

    // Apply Audio Track seamlessly without restarting
    if (nextAudio && Array.isArray(hlsInstance.audioTracks) && hlsInstance.audioTracks.length > 0) {
      const metaTrack = (streamInfo?.audioTracks || []).find(
        (t) => t.trackName === nextAudio || t.languageName === nextAudio || t.languageCode === nextAudio,
      )
      const audioIdx = hlsInstance.audioTracks.findIndex((t) =>
        t.name === nextAudio
        || (metaTrack && (t.name === metaTrack.trackName || t.lang === metaTrack.languageCode))
        || t.lang === nextAudio,
      )
      if (audioIdx >= 0 && hlsInstance.audioTrack !== audioIdx) {
        hlsInstance.audioTrack = audioIdx
      }
    }
  }, [streamInfo?.audioTracks])

  // Mount HLS.js / progressive stream player when stream URL is available
  useEffect(() => {
    if (!hlsActive || !videoRef.current || !effectiveSourceUrl) return undefined
    const video = videoRef.current
    const startAt = resumeRef.current || 0
    const isHlsPlaylist = effectiveSourceUrl.includes('.m3u8') || !directStreamUrl

    if (isHlsPlaylist && Hls.isSupported()) {
      const hls = new Hls({
        enableWorker: true,
        startPosition: startAt > 0 ? startAt : -1,
        xhrSetup: (xhr, url) => {
          const token = getAuthToken()
          if (token && (url.startsWith('/api') || url.includes(window.location.host))) {
            xhr.setRequestHeader('Authorization', `Bearer ${token}`)
          }
        },
      })
      hlsRef.current = hls

      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        setBuffering(false)
        setPlaybackError('')
        syncHlsSelections(hls, quality, audio)
        if (startAt > 0 && Number.isFinite(startAt)) {
          try {
            video.currentTime = startAt
          } catch {
            // ignore seek error before metadata ready
          }
        }
        if (playing && !previewExpired) {
          video.play().catch(() => {})
        }
      })

      hls.on(Hls.Events.LEVEL_SWITCHED, (_evt, data) => {
        const lvl = hls.levels?.[data.level]
        if (lvl?.height) {
          setActiveAutoLabel(`${lvl.height}p`)
        }
      })

      hls.on(Hls.Events.AUDIO_TRACKS_UPDATED, () => {
        syncHlsSelections(hls, quality, audio)
      })

      hls.on(Hls.Events.ERROR, (_evt, data) => {
        if (data?.fatal) {
          setBuffering(false)
          if (data.type === Hls.ErrorTypes.NETWORK_ERROR) {
            setPlaybackError('Network error while loading video stream. Click Retry to recover.')
          } else if (data.type === Hls.ErrorTypes.MEDIA_ERROR) {
            hls.recoverMediaError()
          } else {
            setPlaybackError('Playback failed for this video stream.')
          }
        }
      })

      hls.loadSource(effectiveSourceUrl)
      hls.attachMedia(video)

      return () => {
        hls.destroy()
        hlsRef.current = null
      }
    }

    // Direct MP4 / Native Safari HLS playback
    video.src = effectiveSourceUrl
    const onLoaded = () => {
      setBuffering(false)
      setPlaybackError('')
      if (startAt > 0) video.currentTime = startAt
      if (playing && !previewExpired) video.play().catch(() => {})
    }
    const onError = () => {
      setBuffering(false)
      setPlaybackError('Unable to load video stream source.')
    }
    video.addEventListener('loadedmetadata', onLoaded)
    video.addEventListener('error', onError)
    return () => {
      video.removeEventListener('loadedmetadata', onLoaded)
      video.removeEventListener('error', onError)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hlsActive, hlsRetryNonce, effectiveSourceUrl])

  // Auto-play next episode countdown
  useEffect(() => {
    if (nextEpCountdown === null) return undefined
    if (nextEpCountdown <= 0) {
      if (autoplayNextEpisode && streamInfo?.nextEpisodeId && onPlayNextEpisode) {
        onPlayNextEpisode(streamInfo)
      }
      return undefined
    }
    const t = setTimeout(() => setNextEpCountdown((c) => (c !== null ? c - 1 : null)), 1000)
    return () => clearTimeout(t)
  }, [autoplayNextEpisode, nextEpCountdown, onPlayNextEpisode, streamInfo])

  // Sync play/pause & mute to HTMLVideoElement
  useEffect(() => {
    if (!hlsActive || !videoRef.current) return
    const video = videoRef.current
    video.muted = muted
    if (playing && !previewExpired) {
      if (video.paused) video.play().catch(() => {})
    } else if (!video.paused) {
      video.pause()
    }
  }, [hlsActive, muted, playing, previewExpired])

  const missingVideoStream = !hlsActive && Boolean(streamInfo && !streamInfo.hlsAvailable)

  // Track fullscreen changes
  useEffect(() => {
    const onFsChange = () => setIsFullscreen(Boolean(document.fullscreenElement))
    document.addEventListener('fullscreenchange', onFsChange)
    return () => document.removeEventListener('fullscreenchange', onFsChange)
  }, [])

  useEffect(() => () => clearTimeout(controlsTimer.current), [])

  // Periodic progress sync every 5s and on preview boundary
  useEffect(() => {
    if (!mediaId || elapsedSeconds <= 0) return undefined
    const shouldSync = elapsedSeconds === 60 || elapsedSeconds % 5 === 0
    if (!shouldSync || lastSyncRef.current === elapsedSeconds) return undefined
    lastSyncRef.current = elapsedSeconds
    persistProgress(elapsedSeconds)
    return undefined
  }, [elapsedSeconds, mediaId, persistProgress])

  async function updateTracks(patch) {
    const nextQuality = patch.quality ?? quality
    const nextAudio = patch.audio ?? audio
    const nextSubs = patch.subs ?? subs

    if (patch.quality !== undefined) setQuality(nextQuality)
    if (patch.audio !== undefined) setAudio(nextAudio)
    if (patch.subs !== undefined) {
      setSubs(nextSubs)
      if (nextSubs === 'Off') setLoadedSubCues([])
    }

    if (hlsRef.current) {
      syncHlsSelections(hlsRef.current, nextQuality, nextAudio)
    }

    if (!media?.id) return
    try {
      if (episodeId) {
        await cineflickApi.updateEpisodeProgress(episodeId, {
          profileId,
          elapsedSeconds: Math.floor(elapsedSeconds || 0),
          progress: durationSeconds > 0 ? Math.min(Math.round((elapsedSeconds / durationSeconds) * 100), 100) : 0,
          quality: nextQuality,
          audio: nextAudio,
          subs: nextSubs,
        })
      } else {
        await cineflickApi.updatePlaybackTracks(media.id, {
          profileId,
          quality: nextQuality,
          audio: nextAudio,
          subs: nextSubs,
        })
      }
    } catch {
      // Keep local selection when offline
    }
  }

  function handleMouseMove() {
    setShowControls(true)
    clearTimeout(controlsTimer.current)
    controlsTimer.current = setTimeout(() => {
      if (!settingsOpen) setShowControls(false)
    }, 3000)
  }

  function togglePlayback() {
    if (!hasSubscription && previewExpired) {
      setCheckoutStep('prompt')
      return
    }
    if (playing) {
      persistProgress(elapsedSeconds)
    }
    setPlaying((current) => !current)
  }

  function handleSeek(e) {
    if (!hasSubscription && previewExpired) {
      setCheckoutStep('prompt')
      return
    }
    const rect = e.currentTarget.getBoundingClientRect()
    const ratio = Math.min(1, Math.max(0, (e.clientX - rect.left) / rect.width))
    const cap = hasSubscription ? durationSeconds : Math.min(durationSeconds, 60)
    const targetSec = Math.floor(ratio * cap)
    setElapsedSeconds(targetSec)
    resumeRef.current = targetSec
    if (hlsActive && videoRef.current) {
      videoRef.current.currentTime = targetSec
    }
    persistProgress(targetSec)
  }

  function toggleFullscreen() {
    if (!containerRef.current) return
    if (document.fullscreenElement) {
      document.exitFullscreen?.().catch(() => {})
    } else {
      containerRef.current.requestFullscreen?.().catch(() => {})
    }
  }

  function handleClosePlayer() {
    persistProgress(elapsedSeconds)
    onClose()
  }

  function completeDemoPayment() {
    onSubscribe(selectedPlan, paymentMethod)
    setPlaying(false)
    setCheckoutStep('success')
  }

  const qualityOptions = streamInfo?.availableQualities?.length
    ? streamInfo.availableQualities
    : ['Auto']
  const audioOptions = streamInfo?.availableAudioLanguages?.length
    ? streamInfo.availableAudioLanguages
    : (media.languages?.length ? media.languages : ['Original'])
  const subtitleOptions = streamInfo?.availableSubtitles?.length
    ? streamInfo.availableSubtitles
    : ['Off']

  const cuePool = loadedSubCues.length > 0 ? loadedSubCues : (streamInfo?.subtitleInfo?.cues || [])
  const activeCue = subs !== 'Off'
    ? cuePool.find((cue) => elapsedSeconds >= cue.startSeconds && elapsedSeconds <= cue.endSeconds)
      || (hlsActive ? null : cuePool[0])
    : null

  const qualityDisplayName = (q) => {
    if (q === 'Auto') return activeAutoLabel ? `Auto (${activeAutoLabel})` : 'Auto'
    const meta = (streamInfo?.qualities || []).find((item) => item.qualityLabel === q)
    return meta?.displayLabel || q
  }

  const qualityFilterClass =
    hlsActive ? '' :
    quality === '480p' ? 'blur-[1px] opacity-40' :
    quality === '720p' ? 'opacity-45' :
    quality === '4K' ? 'contrast-110 saturate-110 opacity-60' :
    'opacity-50'

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-black"
      onMouseMove={handleMouseMove}
      ref={containerRef}
    >
      <div className="relative flex-1 overflow-hidden">
        {hlsActive ? (
          <video
            className="h-full w-full bg-black object-contain"
            onCanPlay={() => setBuffering(false)}
            onEnded={() => {
              persistProgress(durationSeconds)
              if (streamInfo?.nextEpisodeId && onPlayNextEpisode) {
                setShowNextEpisodePrompt(true)
                if (autoplayNextEpisode) setNextEpCountdown(5)
              }
            }}
            onLoadedMetadata={(e) => {
              if (Number.isFinite(e.currentTarget.duration) && e.currentTarget.duration > 0) {
                setVideoDuration(Math.round(e.currentTarget.duration))
              }
            }}
            onTimeUpdate={(e) => {
              const sec = Math.floor(e.currentTarget.currentTime)
              setElapsedSeconds(sec)
              resumeRef.current = sec
              if (!isLiveOrSports && !hasSubscription && sec >= 60) {
                e.currentTarget.pause()
                setPlaying(false)
                setCheckoutStep((step) => step || 'prompt')
              }
            }}
            onWaiting={() => setBuffering(true)}
            playsInline
            ref={videoRef}
          />
        ) : media.image ? (
          <img
            src={media.image}
            alt={media.title}
            className={`h-full w-full object-cover transition-all duration-300 ${qualityFilterClass}`}
          />
        ) : (
          <div className={`h-full w-full bg-gradient-to-br ${media.color || 'from-slate-800 via-midnight-900 to-black'} transition-all duration-300 ${qualityFilterClass}`} />
        )}

        {buffering && !playbackError && (
          <div className="pointer-events-none absolute inset-0 flex items-center justify-center bg-black/30">
            <div className="h-12 w-12 animate-spin rounded-full border-4 border-white/20 border-t-red-500" />
          </div>
        )}

        {(playbackError || missingVideoStream) && (
          <div className="absolute inset-0 z-20 flex flex-col items-center justify-center gap-3 bg-black/80 p-6 text-center">
            <p className="text-sm font-semibold text-red-300">
              {playbackError || `Video stream not available yet (status: ${streamInfo?.processingStatus || 'Not uploaded'}).`}
            </p>
            <button
              className="rounded-lg bg-red-600 px-4 py-2 text-xs font-bold text-white hover:bg-red-500"
              onClick={() => {
                setPlaybackError('')
                setBuffering(true)
                setHlsRetryNonce((n) => n + 1)
              }}
              type="button"
            >
              Retry Playback
            </button>
          </div>
        )}

        <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
          <button
            aria-label={playing ? 'Pause playback' : 'Play playback'}
            onClick={togglePlayback}
            className={`pointer-events-auto grid h-20 w-20 place-items-center rounded-full bg-white/10 text-white backdrop-blur transition hover:bg-white/20 ${playing && hlsActive && !showControls ? 'opacity-0' : 'opacity-100'}`}
            type="button"
          >
            <Icon name={playing ? 'pause' : 'play'} className="h-10 w-10" />
          </button>
        </div>

        {/* Top Bar */}
        <div
          className={`absolute left-0 right-0 top-0 flex items-center justify-between bg-gradient-to-b from-black/80 to-transparent px-6 py-5 transition-opacity duration-300 ${showControls ? 'opacity-100' : 'opacity-0'}`}
        >
          <button
            onClick={handleClosePlayer}
            className="flex items-center gap-2 text-sm font-medium text-white/80 hover:text-white"
            type="button"
          >
            <Icon name="chevronLeft" className="h-5 w-5" />
            Back
          </button>
          <div className="text-center">
            <p className="text-xs font-semibold text-white">{media.title}</p>
            <p className="text-[10px] text-white/60">
              {media.genre} · {media.year} · {qualityDisplayName(quality)} · {muted ? 'Muted' : `Audio: ${audio}`} · {subs === 'Off' ? 'Subtitles Off' : `CC: ${subs}`}
            </p>
          </div>
          <div className="flex items-center gap-3">
            {connectionStatus && (
              <span className="rounded-full bg-white/10 px-2.5 py-0.5 text-[10px] font-semibold text-green-300">
                {connectionStatus}
              </span>
            )}
            <button
              aria-label="Connection status"
              className="text-white/70 hover:text-white"
              onClick={() => {
                cineflickApi.health()
                  .then((res) => setConnectionStatus(res?.status ? `API ${res.status}` : 'Connected'))
                  .catch(() => setConnectionStatus('Offline'))
              }}
              type="button"
            >
              <Icon name="wifi" className="h-4 w-4" />
            </button>
            <button
              aria-label="Playback settings"
              className={`rounded-lg p-1.5 transition ${settingsOpen ? 'bg-white/20 text-white' : 'text-white/70 hover:text-white'}`}
              onClick={() => setSettingsOpen((open) => !open)}
              type="button"
            >
              <Icon name="settings" className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Netflix-Style Settings Popover Menu */}
        {settingsOpen && (
          <div
            className="absolute bottom-24 right-6 z-30 w-72 rounded-2xl border border-white/15 bg-[#121218]/95 p-4 text-xs shadow-2xl backdrop-blur-md"
            role="dialog"
            aria-label="Player settings menu"
          >
            <div className="mb-3 flex items-center justify-between border-b border-white/10 pb-2">
              <span className="font-bold text-white">Playback Settings</span>
              <button className="text-slate-400 hover:text-white" onClick={() => setSettingsOpen(false)} type="button">
                <Icon name="close" className="h-3.5 w-3.5" />
              </button>
            </div>
            <div className="space-y-3">
              <div>
                <p className="mb-1 text-[10px] font-bold uppercase tracking-wider text-slate-400">Video Quality</p>
                <div className="flex flex-wrap gap-1.5">
                  {qualityOptions.map((option) => (
                    <button
                      className={`rounded-lg px-2.5 py-1 text-[11px] font-semibold transition ${
                        quality === option ? 'bg-red-600 text-white' : 'bg-white/10 text-slate-300 hover:bg-white/20'
                      }`}
                      key={option}
                      onClick={() => updateTracks({ quality: option })}
                      type="button"
                    >
                      {qualityDisplayName(option)}
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <p className="mb-1 text-[10px] font-bold uppercase tracking-wider text-slate-400">Audio Language</p>
                <div className="flex flex-wrap gap-1.5">
                  {audioOptions.map((language) => (
                    <button
                      className={`rounded-lg px-2.5 py-1 text-[11px] font-semibold transition ${
                        audio === language ? 'bg-red-600 text-white' : 'bg-white/10 text-slate-300 hover:bg-white/20'
                      }`}
                      key={language}
                      onClick={() => updateTracks({ audio: language })}
                      type="button"
                    >
                      {language}
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <p className="mb-1 text-[10px] font-bold uppercase tracking-wider text-slate-400">Subtitles</p>
                <div className="flex flex-wrap gap-1.5">
                  {subtitleOptions.map((option) => (
                    <button
                      className={`rounded-lg px-2.5 py-1 text-[11px] font-semibold transition ${
                        subs === option ? 'bg-red-600 text-white' : 'bg-white/10 text-slate-300 hover:bg-white/20'
                      }`}
                      key={option}
                      onClick={() => updateTracks({ subs: option })}
                      type="button"
                    >
                      {option}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </div>
        )}

        {/* Active Subtitles Overlay */}
        {subs !== 'Off' && (activeCue?.text || !hlsActive) && (
          <div className="pointer-events-none absolute inset-x-0 bottom-28 flex justify-center px-6">
            <span className="max-w-2xl whitespace-pre-line rounded-lg bg-black/80 px-4 py-1.5 text-center text-sm font-medium text-white shadow-lg backdrop-blur-sm">
              {activeCue?.text || `[${media.title} — ${subs} Subtitles]`}
            </span>
          </div>
        )}

        {/* Bottom Controls */}
        <div
          className={`absolute bottom-0 left-0 right-0 bg-gradient-to-t from-black/90 to-transparent px-6 pb-6 pt-16 transition-opacity duration-300 ${showControls ? 'opacity-100' : 'opacity-0'}`}
        >
          <div className="mb-3">
            <div
              aria-label="Seek timeline"
              className="relative h-2 w-full cursor-pointer overflow-hidden rounded-full bg-white/30"
              onClick={handleSeek}
              role="slider"
              aria-valuemax={durationSeconds}
              aria-valuemin={0}
              aria-valuenow={elapsedSeconds}
              tabIndex={0}
            >
              <div className="h-full rounded-full bg-red-500 transition-all" style={{ width: `${playbackProgress}%` }} />
            </div>
            <div className="mt-1.5 flex justify-between text-[10px] text-white/60">
              <span>{formatTime(elapsedSeconds)}{!hasSubscription && ' · Preview'}</span>
              <span>{formatTime(durationSeconds)}</span>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3 sm:gap-4">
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
              onChange={(event) => updateTracks({ quality: event.target.value })}
              className="rounded bg-white/10 px-2 py-1 text-[11px] text-white outline-none"
            >
              {qualityOptions.map((option) => (
                <option className="bg-slate-900" key={option} value={option}>
                  {qualityDisplayName(option)}
                </option>
              ))}
            </select>

            <select
              aria-label="Audio language"
              value={audio}
              onChange={(event) => updateTracks({ audio: event.target.value })}
              className="rounded bg-white/10 px-2 py-1 text-[11px] text-white outline-none"
            >
              {audioOptions.map((language) => (
                <option className="bg-slate-900" key={language} value={language}>{language}</option>
              ))}
            </select>

            <select
              aria-label="Subtitles"
              value={subs}
              onChange={(event) => updateTracks({ subs: event.target.value })}
              className="rounded bg-white/10 px-2 py-1 text-[11px] text-white outline-none"
            >
              {subtitleOptions.map((option) => (
                <option className="bg-slate-900" key={option} value={option}>{option}</option>
              ))}
            </select>

            <button
              aria-label={isFullscreen ? 'Exit fullscreen' : 'Enter fullscreen'}
              className="rounded bg-white/10 px-2 py-1 text-[11px] font-semibold text-white hover:bg-white/20"
              onClick={toggleFullscreen}
              type="button"
            >
              {isFullscreen ? 'Exit Full' : 'Fullscreen'}
            </button>
          </div>
        </div>

        {(showNextEpisodePrompt || nextEpCountdown !== null) && streamInfo?.nextEpisodeId && (
          <div className="absolute bottom-24 right-6 z-30 w-80 rounded-2xl border border-white/15 bg-[#121218]/95 p-4 shadow-2xl backdrop-blur">
            <p className="text-[10px] font-bold uppercase tracking-wider text-blue-400">
              {autoplayNextEpisode && nextEpCountdown !== null
                ? `Up Next in ${nextEpCountdown}s`
                : 'Next episode ready to play'}
            </p>
            <p className="mt-1 text-sm font-bold text-white">
              S{streamInfo.nextSeasonNumber}:E{streamInfo.nextEpisodeNumber} · {streamInfo.nextEpisodeTitle}
            </p>
            <div className="mt-3 flex gap-2">
              <button
                className="flex-1 rounded-lg bg-red-600 py-2 text-xs font-bold text-white hover:bg-red-500"
                onClick={() => {
                  setNextEpCountdown(null)
                  setShowNextEpisodePrompt(false)
                  onPlayNextEpisode(streamInfo)
                }}
                type="button"
              >
                Play Next Now
              </button>
              <button
                className="rounded-lg border border-white/15 px-3 py-2 text-xs font-semibold text-slate-300 hover:text-white"
                onClick={() => {
                  setNextEpCountdown(null)
                  setShowNextEpisodePrompt(false)
                }}
                type="button"
              >
                Cancel
              </button>
            </div>
          </div>
        )}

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
                    {(plans?.length ? plans : defaultPlans).map((plan) => (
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
