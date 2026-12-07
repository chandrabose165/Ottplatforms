import QRCode from 'qrcode'
import Hls from 'hls.js'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import { subscriptionPlans as defaultPlans } from '../data/catalog.js'
import { formatDurationFromSeconds } from '../utils/duration.js'
import {
  PLAYBACK_SPEEDS,
  SUBTITLE_BACKGROUNDS,
  SUBTITLE_COLORS,
  SUBTITLE_FONT_SIZES,
  findActiveSubtitleCue,
  formatPlayerTime,
  formatQualityOptionLabel,
  GUEST_PREVIEW_LIMIT_SECONDS,
  loadSubtitleStyle,
  loadGuestPreviewProgress,
  parseWebVttCues,
  resolveActiveSkipSegment,
  resolveDurationSeconds,
  saveGuestPreviewProgress,
  saveSubtitleStyle,
} from '../utils/videoPlayerHelpers.js'
import Icon from './Icon.jsx'
import RazorpayPaymentModal from './RazorpayPaymentModal.jsx'

function isCompletedResume(progress, elapsed, totalSec) {
  if (Number(progress) >= 95) return true
  if (!Number.isFinite(totalSec) || totalSec <= 0 || !Number.isFinite(elapsed) || elapsed <= 0) return false
  const margin = Math.min(10, Math.max(2, Math.floor(totalSec * 0.15)))
  return elapsed >= Math.max(1, totalSec - margin)
}

function VideoPlayer({
  media,
  profileId = 'Person',
  plans = defaultPlans,
  hasSubscription,
  guestPreview = false,
  autoplayNextEpisode = true,
  onSubscribe,
  onProgressUpdate,
  onPlayNextEpisode,
  onClose,
}) {
  const mediaId = media?.id
  const episodeId = media?.episodeId || null
  const directStreamUrl = media?.liveStreamUrl || null
  const isLiveOrSports = Boolean(
    media?.liveChannelId || media?.sportsEventId || media?.type === 'Live TV' || media?.isTrailer,
  )
  const isGuestPreview = guestPreview && !isLiveOrSports
  const hasGuestPlayback = Boolean(guestPreview)
  const guestPreviewAssetKey = episodeId
    ? `ep-${episodeId}`
    : media?.liveChannelId
      ? `live-${media.liveChannelId}`
      : media?.sportsEventId
        ? `sports-${media.sportsEventId}`
        : media?.isTrailer
          ? `trailer-${mediaId}`
          : mediaId
  const [initialGuestPreviewProgress] = useState(() => (
    hasGuestPlayback
      ? loadGuestPreviewProgress(guestPreviewAssetKey)
      : { watchedSeconds: 0, resumeSeconds: 0 }
  ))
  const initialStartSeconds = hasGuestPlayback
    ? initialGuestPreviewProgress.resumeSeconds
    : isCompletedResume(media.progress, media.elapsedSeconds, 0)
      ? 0
      : (media.elapsedSeconds || 0)
  const [guestPreviewWatchedSeconds, setGuestPreviewWatchedSeconds] = useState(
    initialGuestPreviewProgress.watchedSeconds,
  )
  const [playing, setPlaying] = useState(
    !(hasGuestPlayback && initialGuestPreviewProgress.watchedSeconds >= GUEST_PREVIEW_LIMIT_SECONDS),
  )
  const [muted, setMuted] = useState(false)
  const [volume, setVolume] = useState(1)
  const [playbackSpeed, setPlaybackSpeed] = useState(1)
  const [buffering, setBuffering] = useState(() => !media?.liveStreamUrl)
  const [playbackError, setPlaybackError] = useState('')
  const [hlsRetryNonce, setHlsRetryNonce] = useState(0)
  const [isFullscreen, setIsFullscreen] = useState(false)
  const [isPip, setIsPip] = useState(false)
  const [canPip] = useState(
    () => typeof document !== 'undefined' && Boolean(document.pictureInPictureEnabled),
  )
  const [settingsOpen, setSettingsOpen] = useState(false)
  const [settingsTab, setSettingsTab] = useState('quality') // quality | audio | subtitles | speed
  const [homeTheatreOpen, setHomeTheatreOpen] = useState(false)
  const [homeTheatreQr, setHomeTheatreQr] = useState(null)
  const [homeTheatreQrError, setHomeTheatreQrError] = useState(null)
  const [shareLinkCopied, setShareLinkCopied] = useState(false)
  const [shortcutsOpen, setShortcutsOpen] = useState(false)
  const [elapsedSeconds, setElapsedSeconds] = useState(initialStartSeconds)
  const [bufferedPercent, setBufferedPercent] = useState(0)
  const [videoDuration, setVideoDuration] = useState(null)
  const [hoverSeek, setHoverSeek] = useState(null) // { pct, sec } | null
  const [seekFeedback, setSeekFeedback] = useState(null) // { label } | null
  const [quality, setQuality] = useState('Auto')
  const [activeAutoLabel, setActiveAutoLabel] = useState('')
  const [audio, setAudio] = useState(media.languages?.[0] || 'English')
  const [subs, setSubs] = useState('Off')
  const [subtitleOffset, setSubtitleOffset] = useState(0)
  const [subtitleStyle, setSubtitleStyle] = useState(() => loadSubtitleStyle())
  const [loadedSubCues, setLoadedSubCues] = useState([])
  const [streamInfo, setStreamInfo] = useState(null)
  const [resumedBannerSec, setResumedBannerSec] = useState(null)
  const [nextEpCountdown, setNextEpCountdown] = useState(null)
  const [showNextEpisodePrompt, setShowNextEpisodePrompt] = useState(false)
  const [connectionStatus, setConnectionStatus] = useState('')
  const [showControls, setShowControls] = useState(true)
  const [checkoutStep, setCheckoutStep] = useState(
    hasGuestPlayback && initialGuestPreviewProgress.watchedSeconds >= GUEST_PREVIEW_LIMIT_SECONDS
      ? 'prompt'
      : null,
  )
  const [selectedPlan, setSelectedPlan] = useState(null)
  const [paymentModalMode, setPaymentModalMode] = useState(null)
  const [streamRefreshNonce, setStreamRefreshNonce] = useState(0)
  const homeTheatreLink = useMemo(() => {
    const url = new URL('/home', window.location.origin)
    url.searchParams.set('play', mediaId)
    return url.toString()
  }, [mediaId])
  const canShareToHomeTheatre = ['Movie', 'Series'].includes(media?.type) && !media?.isTrailer

  const containerRef = useRef(null)
  const videoRef = useRef(null)
  const hlsRef = useRef(null)
  const controlsTimer = useRef(null)
  const seekFeedbackTimer = useRef(null)
  const resumeTimer = useRef(null)
  const resumeRef = useRef(initialStartSeconds)
  const lastSyncRef = useRef(-1)
  const audioRestoreTimeRef = useRef(null)
  const autoUpNextTriggeredRef = useRef(false)
  const lastTapRef = useRef({ time: 0, side: null })
  const guestPreviewWatchedSecondsRef = useRef(initialGuestPreviewProgress.watchedSeconds)
  const lastGuestPreviewPositionRef = useRef(initialStartSeconds)

  useEffect(() => {
    if (!homeTheatreOpen) return undefined
    let cancelled = false
    QRCode.toDataURL(homeTheatreLink, {
      errorCorrectionLevel: 'M',
      margin: 1,
      width: 256,
      color: { dark: '#8a6518', light: '#ffffff' },
    })
      .then((dataUrl) => {
        if (!cancelled) setHomeTheatreQr({ link: homeTheatreLink, dataUrl })
      })
      .catch((error) => {
        console.error('Unable to generate player Home Theatre QR code.', error)
        if (!cancelled) {
          setHomeTheatreQrError({
            link: homeTheatreLink,
            message: 'Could not generate the QR code. You can still use the link below.',
          })
        }
      })
    return () => { cancelled = true }
  }, [homeTheatreLink, homeTheatreOpen])

  const serverRequiresPayment = Boolean(streamInfo?.requiresPayment)
  const effectiveEntitled = Boolean(
    isLiveOrSports || (streamInfo ? streamInfo.accessGranted : hasSubscription),
  )
  const guestPreviewUrl = isGuestPreview
    ? cineflickApi.getGuestPreviewUrl(guestPreviewAssetKey)
    : null
  const hasFullPlaybackAccess = effectiveEntitled && !hasGuestPlayback
  const hlsActive = Boolean(
    !serverRequiresPayment && ((streamInfo?.hlsAvailable && streamInfo?.masterPlaylistUrl) || directStreamUrl),
  )
  const effectiveSourceUrl = directStreamUrl || streamInfo?.masterPlaylistUrl || null
  const durationSeconds = resolveDurationSeconds(
    media.duration,
    videoDuration || streamInfo?.durationSeconds,
  )
  const previewExpired = (!effectiveEntitled && serverRequiresPayment)
    || (!hasFullPlaybackAccess && (hasGuestPlayback
      ? guestPreviewWatchedSeconds >= GUEST_PREVIEW_LIMIT_SECONDS
      : elapsedSeconds >= GUEST_PREVIEW_LIMIT_SECONDS))
  const playbackProgress = hasFullPlaybackAccess
    ? Math.min((elapsedSeconds / durationSeconds) * 100, 100)
    : Math.min((elapsedSeconds / Math.min(durationSeconds, GUEST_PREVIEW_LIMIT_SECONDS)) * 100, 100)

  const computePercent = useCallback((seconds) => {
    if (seconds <= 0) return 0
    const raw = hasFullPlaybackAccess
      ? (seconds / durationSeconds) * 100
      : (seconds / Math.min(durationSeconds, GUEST_PREVIEW_LIMIT_SECONDS)) * 100
    return Math.min(100, Math.max(1, Math.round(raw)))
  }, [durationSeconds, hasFullPlaybackAccess])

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

  const bumpControls = useCallback(() => {
    setShowControls(true)
    clearTimeout(controlsTimer.current)
    controlsTimer.current = setTimeout(() => {
      setShowControls(false)
    }, 3000)
  }, [])

  const triggerSeekFeedback = useCallback((label) => {
    setSeekFeedback({ label })
    clearTimeout(seekFeedbackTimer.current)
    seekFeedbackTimer.current = setTimeout(() => {
      setSeekFeedback(null)
    }, 700)
  }, [])

  // Load stream metadata, tracks & Continue Watching resume position from backend
  useEffect(() => {
    if (!media?.id || directStreamUrl || isGuestPreview) return undefined
    let cancelled = false
    const loader = episodeId
      ? cineflickApi.getEpisodeStream(episodeId, profileId)
      : cineflickApi.getPlaybackStream(media.id, { profileId })
    loader
      .then((res) => {
        if (cancelled || !res) return
        setStreamInfo(res)
        setBuffering(Boolean(res.hlsAvailable && !res.requiresPayment))
        if (res.selectedQuality) setQuality(res.selectedQuality)
        if (res.selectedAudio) setAudio(res.selectedAudio)
        if (res.selectedSubtitles) setSubs(res.selectedSubtitles)
        if (res.durationSeconds > 0) setVideoDuration(res.durationSeconds)
        const savedElapsed = Number(res.elapsedSeconds || 0)
        const totalEst = resolveDurationSeconds(media.duration, res.durationSeconds)
        const finished = isCompletedResume(res.progress, savedElapsed, res.durationSeconds || totalEst)
        if (finished) {
          resumeRef.current = 0
          setElapsedSeconds(0)
          if (videoRef.current && videoRef.current.currentTime > 0) {
            try {
              videoRef.current.currentTime = 0
            } catch {
              // ignore seek reset before ready
            }
          }
        } else if (savedElapsed > 0 && (res.hasSubscription || res.accessGranted || savedElapsed < 60)) {
          const safeResume = savedElapsed
          setElapsedSeconds((curr) => {
            const next = curr === 0 ? safeResume : curr
            resumeRef.current = next
            return next
          })
          if (safeResume >= 10) {
            setResumedBannerSec(safeResume)
            clearTimeout(resumeTimer.current)
            resumeTimer.current = setTimeout(() => setResumedBannerSec(null), 8000)
          }
        }
        if (res.requiresPayment) {
          setPlaying(false)
          setBuffering(false)
          setCheckoutStep((curr) => curr || 'prompt')
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setBuffering(false)
          if (err?.message === 'Failed to fetch') {
            setPlaybackError('Unable to reach the streaming server. Make sure the backend is running and retry.')
          } else {
            setPlaybackError(err?.message || 'Unable to load video stream information.')
          }
        }
      })
    return () => { cancelled = true }
  }, [directStreamUrl, episodeId, isGuestPreview, media?.duration, media?.id, profileId, streamRefreshNonce])

  // Load real WebVTT cues when a subtitle track is chosen
  useEffect(() => {
    if (!media?.id || !subs || subs === 'Off') {
      return undefined
    }
    let cancelled = false
    const matchedSub = (streamInfo?.subtitleTracks || []).find(
      (s) => s.displayName === subs || s.languageName === subs || s.languageCode === subs,
    )
    const fallbackUrl = episodeId
      ? `/api/episodes/${episodeId}/subtitles.vtt?lang=${encodeURIComponent(subs)}`
      : streamInfo?.subtitleInfo?.subtitleUrl
    const targetUrl = matchedSub?.subtitleUrl || fallbackUrl
    if (targetUrl) {
      cineflickApi.getSubtitleVttText(targetUrl)
        .then((text) => {
          if (!cancelled) {
            setLoadedSubCues(parseWebVttCues(text))
          }
        })
        .catch(() => {
          if (!cancelled) setLoadedSubCues([])
        })
    }
    return () => { cancelled = true }
  }, [episodeId, media?.id, streamInfo?.subtitleInfo?.subtitleUrl, streamInfo?.subtitleTracks, subs])

  const syncHlsSelections = useCallback((hlsInstance, nextQuality, nextAudio) => {
    if (!hlsInstance) return

    if (!nextQuality || nextQuality === 'Auto') {
      hlsInstance.currentLevel = -1
    } else if (Array.isArray(hlsInstance.levels) && hlsInstance.levels.length > 0) {
      const targetHeight = Number(String(nextQuality).replace(/[^\d]/g, ''))
      const levelIdx = hlsInstance.levels.findIndex((lvl) => lvl.height === targetHeight)
      if (levelIdx >= 0) {
        hlsInstance.currentLevel = levelIdx
      }
    }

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
        if (videoRef.current && Number.isFinite(videoRef.current.currentTime)) {
          audioRestoreTimeRef.current = videoRef.current.currentTime
        }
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
        maxBufferLength: 30,
        maxMaxBufferLength: 60,
        xhrSetup: (xhr, url) => {
          const token = getAuthToken()
          if (token && (url.startsWith('/api') || url.includes('/api/') || url.includes(window.location.host))) {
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

      hls.on(Hls.Events.AUDIO_TRACK_SWITCHED, () => {
        const restoreAt = audioRestoreTimeRef.current
        if (restoreAt != null && Number.isFinite(restoreAt)) {
          audioRestoreTimeRef.current = null
          if (Math.abs(video.currentTime - restoreAt) > 0.75) {
            try {
              video.currentTime = restoreAt
            } catch {
              // ignore restore failure
            }
          }
        }
      })

      let mediaRecoveries = 0
      let networkRecoveries = 0
      hls.on(Hls.Events.ERROR, (_evt, data) => {
        if (data?.fatal) {
          if (data.type === Hls.ErrorTypes.NETWORK_ERROR) {
            const status = data?.response?.code
            if ((!status || status >= 500) && networkRecoveries < 2) {
              networkRecoveries += 1
              hls.startLoad()
              return
            }
            setBuffering(false)
            if (status === 401) {
              setPlaybackError('Please sign in to play this video.')
            } else if (status === 403) {
              setPlaybackError('Active subscription or purchase required to watch this title.')
            } else if (status === 404) {
              setPlaybackError('Video stream files were not found for this title.')
            } else {
              setPlaybackError('Network connection interrupted while streaming. Check your connection and retry.')
            }
          } else if (data.type === Hls.ErrorTypes.MEDIA_ERROR && mediaRecoveries < 2) {
            mediaRecoveries += 1
            hls.recoverMediaError()
          } else {
            setBuffering(false)
            setPlaybackError('Unable to decode video stream for playback.')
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

  // Sync play/pause, mute, volume & playbackRate to HTMLVideoElement
  useEffect(() => {
    if (!hlsActive || !videoRef.current) return
    const video = videoRef.current
    video.muted = muted || volume === 0
    video.volume = volume
    video.playbackRate = playbackSpeed
    if (playing && !previewExpired) {
      if (video.paused) video.play().catch(() => {})
    } else if (!video.paused) {
      video.pause()
    }
  }, [hlsActive, muted, playbackSpeed, playing, previewExpired, volume])

  // Sync PiP state listeners
  useEffect(() => {
    const video = videoRef.current
    if (!video) return undefined
    const onEnterPip = () => setIsPip(true)
    const onLeavePip = () => setIsPip(false)
    video.addEventListener('enterpictureinpicture', onEnterPip)
    video.addEventListener('leavepictureinpicture', onLeavePip)
    return () => {
      video.removeEventListener('enterpictureinpicture', onEnterPip)
      video.removeEventListener('leavepictureinpicture', onLeavePip)
    }
  }, [hlsActive])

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

  // Track fullscreen changes
  useEffect(() => {
    const onFsChange = () => setIsFullscreen(Boolean(document.fullscreenElement))
    document.addEventListener('fullscreenchange', onFsChange)
    return () => document.removeEventListener('fullscreenchange', onFsChange)
  }, [])

  // Cleanup timers & persist final progress on unmount
  useEffect(() => () => {
    clearTimeout(controlsTimer.current)
    clearTimeout(seekFeedbackTimer.current)
    clearTimeout(resumeTimer.current)
  }, [])

  // Periodic progress sync every 5s and at preview boundary
  useEffect(() => {
    if (!mediaId || elapsedSeconds <= 0) return undefined
    const shouldSync = elapsedSeconds === 60 || elapsedSeconds % 5 === 0
    if (!shouldSync || lastSyncRef.current === elapsedSeconds) return undefined
    lastSyncRef.current = elapsedSeconds
    persistProgress(elapsedSeconds)
    return undefined
  }, [elapsedSeconds, mediaId, persistProgress])

  const seekToSeconds = useCallback((targetSec, feedbackLabel = null) => {
    if (!hasFullPlaybackAccess && previewExpired) {
      setCheckoutStep('prompt')
      return
    }
    const cap = hasFullPlaybackAccess
      ? durationSeconds
      : Math.min(durationSeconds, GUEST_PREVIEW_LIMIT_SECONDS)
    const clamped = Math.max(0, Math.min(Math.floor(targetSec), cap))
    if (hasGuestPlayback) {
      const additionalWatchedSeconds = Math.max(0, clamped - lastGuestPreviewPositionRef.current)
      const storedProgress = saveGuestPreviewProgress(guestPreviewAssetKey, {
        watchedSeconds: guestPreviewWatchedSecondsRef.current + additionalWatchedSeconds,
        resumeSeconds: clamped,
      })
      if (!storedProgress) {
        guestPreviewWatchedSecondsRef.current = GUEST_PREVIEW_LIMIT_SECONDS
        setGuestPreviewWatchedSeconds(GUEST_PREVIEW_LIMIT_SECONDS)
        setPlaying(false)
        setCheckoutStep('prompt')
        return
      }
      guestPreviewWatchedSecondsRef.current = storedProgress.watchedSeconds
      setGuestPreviewWatchedSeconds(storedProgress.watchedSeconds)
      lastGuestPreviewPositionRef.current = clamped
    }
    setElapsedSeconds(clamped)
    resumeRef.current = clamped
    if ((hlsActive || isGuestPreview) && videoRef.current) {
      videoRef.current.currentTime = clamped
    }
    persistProgress(clamped)
    if (feedbackLabel) {
      triggerSeekFeedback(feedbackLabel)
    }
  }, [
    durationSeconds,
    guestPreviewAssetKey,
    hasGuestPlayback,
    hasFullPlaybackAccess,
    hlsActive,
    isGuestPreview,
    persistProgress,
    previewExpired,
    triggerSeekFeedback,
  ])

  const togglePlayback = useCallback(() => {
    if (!hasFullPlaybackAccess && previewExpired) {
      setCheckoutStep('prompt')
      return
    }
    bumpControls()
    if (playing) {
      persistProgress(resumeRef.current)
      setPlaying(false)
      return
    }
    if (videoRef.current) {
      const v = videoRef.current
      const atEnd = v.ended || (Number.isFinite(v.duration) && v.duration > 0 && v.currentTime >= v.duration - 0.5)
      if (atEnd) {
        v.currentTime = 0
        resumeRef.current = 0
        if (hasGuestPlayback) lastGuestPreviewPositionRef.current = 0
        setElapsedSeconds(0)
        hlsRef.current?.startLoad(0)
      }
    }
    setPlaying(true)
  }, [bumpControls, hasFullPlaybackAccess, hasGuestPlayback, persistProgress, playing, previewExpired])

  const toggleFullscreen = useCallback(() => {
    if (!containerRef.current) return
    if (document.fullscreenElement) {
      document.exitFullscreen?.().catch(() => {})
    } else {
      containerRef.current.requestFullscreen?.().catch(() => {})
    }
  }, [])

  const togglePip = useCallback(async () => {
    if (!canPip || !videoRef.current) return
    try {
      if (document.pictureInPictureElement) {
        await document.exitPictureInPicture()
      } else {
        await videoRef.current.requestPictureInPicture()
      }
    } catch {
      // Ignore PiP rejection when video has not loaded metadata yet
    }
  }, [canPip])

  const updateTracks = useCallback(async (patch) => {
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

    if (!mediaId) return
    try {
      if (episodeId) {
        await cineflickApi.updateEpisodeTracks(episodeId, {
          profileId,
          quality: nextQuality,
          audio: nextAudio,
          subs: nextSubs,
        })
      } else {
        await cineflickApi.updatePlaybackTracks(mediaId, {
          profileId,
          quality: nextQuality,
          audio: nextAudio,
          subs: nextSubs,
        })
      }
    } catch {
      // Keep local selection when offline
    }
  }, [audio, episodeId, mediaId, profileId, quality, subs, syncHlsSelections])

  function handleClosePlayer() {
    persistProgress(resumeRef.current)
    onClose()
  }

  async function copyHomeTheatreLink() {
    try {
      await navigator.clipboard.writeText(homeTheatreLink)
      setShareLinkCopied(true)
    } catch (error) {
      console.error('Unable to copy the player Home Theatre link.', error)
      setShareLinkCopied(false)
    }
  }

  function handlePaymentVerified() {
    setPaymentModalMode(null)
    setCheckoutStep('success')
    setStreamRefreshNonce((n) => n + 1)
    setHlsRetryNonce((n) => n + 1)
    onSubscribe?.()
  }

  function handleUpdateSubtitleStyle(patch) {
    setSubtitleStyle((prev) => {
      const next = { ...prev, ...patch }
      saveSubtitleStyle(next)
      return next
    })
  }

  const qualityOptions = streamInfo?.availableQualities?.length
    ? streamInfo.availableQualities
    : ['Auto']
  const audioOptions = streamInfo?.availableAudioLanguages?.length
    ? streamInfo.availableAudioLanguages
    : (media.languages?.length ? media.languages : ['Original'])
  const availableSubtitles = streamInfo?.availableSubtitles
  const subtitleOptions = useMemo(
    () => (availableSubtitles?.length ? availableSubtitles : ['Off']),
    [availableSubtitles],
  )

  // Keyboard shortcuts
  useEffect(() => {
    const onKeyDown = (e) => {
      const tag = e.target?.tagName
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || e.target?.isContentEditable) {
        return
      }
      if (checkoutStep) return
      const key = e.key
      if (key === ' ' || key.toLowerCase() === 'k') {
        e.preventDefault()
        togglePlayback()
      } else if (key === 'ArrowLeft' || key.toLowerCase() === 'j') {
        e.preventDefault()
        bumpControls()
        seekToSeconds((resumeRef.current || elapsedSeconds) - 10, '-10s')
      } else if (key === 'ArrowRight' || key.toLowerCase() === 'l') {
        e.preventDefault()
        bumpControls()
        seekToSeconds((resumeRef.current || elapsedSeconds) + 10, '+10s')
      } else if (key === 'ArrowUp') {
        e.preventDefault()
        bumpControls()
        setMuted(false)
        setVolume((v) => Math.min(1, Number((v + 0.1).toFixed(1))))
      } else if (key === 'ArrowDown') {
        e.preventDefault()
        bumpControls()
        setVolume((v) => {
          const next = Math.max(0, Number((v - 0.1).toFixed(1)))
          if (next === 0) setMuted(true)
          return next
        })
      } else if (key.toLowerCase() === 'm') {
        e.preventDefault()
        bumpControls()
        setMuted((m) => !m)
      } else if (key.toLowerCase() === 'f') {
        e.preventDefault()
        toggleFullscreen()
      } else if (key.toLowerCase() === 'p') {
        e.preventDefault()
        togglePip()
      } else if (key.toLowerCase() === 'c') {
        e.preventDefault()
        bumpControls()
        const firstSub = subtitleOptions.find((opt) => opt !== 'Off')
        if (firstSub) {
          updateTracks({ subs: subs === 'Off' ? firstSub : 'Off' })
        }
      } else if (key === '>' || (key === '.' && e.shiftKey)) {
        e.preventDefault()
        setPlaybackSpeed((s) => PLAYBACK_SPEEDS[Math.min(PLAYBACK_SPEEDS.length - 1, PLAYBACK_SPEEDS.indexOf(s) + 1)] || 1)
      } else if (key === '<' || (key === ',' && e.shiftKey)) {
        e.preventDefault()
        setPlaybackSpeed((s) => PLAYBACK_SPEEDS[Math.max(0, PLAYBACK_SPEEDS.indexOf(s) - 1)] || 1)
      } else if (key === 'Escape') {
        if (homeTheatreOpen) {
          e.preventDefault()
          setHomeTheatreOpen(false)
        } else if (settingsOpen) {
          e.preventDefault()
          setSettingsOpen(false)
        } else if (shortcutsOpen) {
          e.preventDefault()
          setShortcutsOpen(false)
        }
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [
    bumpControls,
    checkoutStep,
    elapsedSeconds,
    homeTheatreOpen,
    seekToSeconds,
    settingsOpen,
    shortcutsOpen,
    subs,
    subtitleOptions,
    toggleFullscreen,
    togglePip,
    togglePlayback,
    updateTracks,
  ])

  const missingVideoStream = !hlsActive && !serverRequiresPayment && Boolean(streamInfo && !streamInfo.hlsAvailable)
  const cuePool = loadedSubCues.length > 0 ? loadedSubCues : (streamInfo?.subtitleInfo?.cues || [])
  const activeCue = subs !== 'Off'
    ? findActiveSubtitleCue(cuePool, elapsedSeconds, subtitleOffset)
    : null
  const activeSkip = hasFullPlaybackAccess && !isLiveOrSports
    ? resolveActiveSkipSegment(streamInfo, elapsedSeconds, durationSeconds)
    : null

  function handleTimelineSeek(e) {
    const rect = e.currentTarget.getBoundingClientRect()
    const ratio = Math.min(1, Math.max(0, (e.clientX - rect.left) / rect.width))
    const cap = hasFullPlaybackAccess
      ? durationSeconds
      : Math.min(durationSeconds, GUEST_PREVIEW_LIMIT_SECONDS)
    seekToSeconds(Math.floor(ratio * cap))
  }

  function handleTimelineHover(e) {
    const rect = e.currentTarget.getBoundingClientRect()
    const ratio = Math.min(1, Math.max(0, (e.clientX - rect.left) / rect.width))
    const cap = hasFullPlaybackAccess
      ? durationSeconds
      : Math.min(durationSeconds, GUEST_PREVIEW_LIMIT_SECONDS)
    setHoverSeek({ pct: ratio * 100, sec: Math.floor(ratio * cap) })
  }

  function handleSurfaceInteraction(e) {
    bumpControls()
    if (e.detail === 2) {
      const rect = e.currentTarget.getBoundingClientRect()
      const x = e.clientX - rect.left
      if (x < rect.width * 0.32) {
        seekToSeconds((resumeRef.current || elapsedSeconds) - 10, '-10s')
      } else if (x > rect.width * 0.68) {
        seekToSeconds((resumeRef.current || elapsedSeconds) + 10, '+10s')
      } else {
        toggleFullscreen()
      }
    }
  }

  function handleTouchTap(e) {
    bumpControls()
    const touch = e.changedTouches?.[0]
    if (!touch) return
    const rect = e.currentTarget.getBoundingClientRect()
    const x = touch.clientX - rect.left
    const side = x < rect.width * 0.32 ? 'left' : (x > rect.width * 0.68 ? 'right' : 'center')
    const now = Date.now()
    if (lastTapRef.current.side === side && now - lastTapRef.current.time < 300) {
      if (side === 'left') seekToSeconds((resumeRef.current || elapsedSeconds) - 10, '-10s')
      else if (side === 'right') seekToSeconds((resumeRef.current || elapsedSeconds) + 10, '+10s')
      lastTapRef.current = { time: 0, side: null }
    } else {
      lastTapRef.current = { time: now, side }
    }
  }

  function handleVideoTimeUpdate(e) {
    const v = e.currentTarget
    const rawSeconds = Math.floor(v.currentTime || 0)
    const sec = hasGuestPlayback
      ? Math.min(rawSeconds, GUEST_PREVIEW_LIMIT_SECONDS)
      : rawSeconds
    if (hasGuestPlayback) {
      const additionalWatchedSeconds = Math.max(0, sec - lastGuestPreviewPositionRef.current)
      const storedProgress = saveGuestPreviewProgress(guestPreviewAssetKey, {
        watchedSeconds: guestPreviewWatchedSecondsRef.current + additionalWatchedSeconds,
        resumeSeconds: sec,
      })
      if (!storedProgress) {
        guestPreviewWatchedSecondsRef.current = GUEST_PREVIEW_LIMIT_SECONDS
        setGuestPreviewWatchedSeconds(GUEST_PREVIEW_LIMIT_SECONDS)
        v.pause()
        setPlaying(false)
        setCheckoutStep('prompt')
        return
      }
      guestPreviewWatchedSecondsRef.current = storedProgress.watchedSeconds
      setGuestPreviewWatchedSeconds(storedProgress.watchedSeconds)
      lastGuestPreviewPositionRef.current = sec
    }
    setElapsedSeconds(sec)
    resumeRef.current = sec

    if (v.buffered && v.buffered.length > 0 && Number.isFinite(v.duration) && v.duration > 0) {
      const bufferedEnd = v.buffered.end(v.buffered.length - 1)
      setBufferedPercent(Math.min(100, (bufferedEnd / v.duration) * 100))
    }

    const previewLimitReached = hasGuestPlayback
      ? guestPreviewWatchedSecondsRef.current >= GUEST_PREVIEW_LIMIT_SECONDS
      : sec >= GUEST_PREVIEW_LIMIT_SECONDS
    if (!hasFullPlaybackAccess && previewLimitReached) {
      if (hasGuestPlayback && v.currentTime > GUEST_PREVIEW_LIMIT_SECONDS) {
        v.currentTime = GUEST_PREVIEW_LIMIT_SECONDS
      }
      v.pause()
      setPlaying(false)
      setCheckoutStep((step) => step || 'prompt')
      return
    }

    if (
      hasFullPlaybackAccess
      && episodeId
      && streamInfo?.nextEpisodeId
      && !autoUpNextTriggeredRef.current
      && durationSeconds > 30
    ) {
      const creditsAt = Number(streamInfo.creditsStartSeconds)
      const triggerAt = Number.isFinite(creditsAt) && creditsAt > 0
        ? creditsAt
        : durationSeconds - 10
      if (sec >= triggerAt) {
        autoUpNextTriggeredRef.current = true
        setShowNextEpisodePrompt(true)
        if (autoplayNextEpisode) setNextEpCountdown(8)
      }
    }
  }

  const subFontClass = SUBTITLE_FONT_SIZES[subtitleStyle.fontSize]?.className || SUBTITLE_FONT_SIZES.medium.className
  const subColorHex = SUBTITLE_COLORS[subtitleStyle.color]?.hex || SUBTITLE_COLORS.white.hex
  const subBgCss = SUBTITLE_BACKGROUNDS[subtitleStyle.background]?.css || SUBTITLE_BACKGROUNDS.translucent.css
  const resolvedQualityLabel = formatQualityOptionLabel(quality, streamInfo?.qualities, activeAutoLabel)

  return (
    <div
      className={`fixed inset-0 z-50 flex flex-col bg-black select-none ${playing && hlsActive && !showControls ? 'cursor-none' : ''}`}
      onMouseMove={bumpControls}
      onTouchStart={bumpControls}
      ref={containerRef}
    >
      <div
        className="relative flex-1 overflow-hidden"
        onClick={handleSurfaceInteraction}
        onTouchEnd={handleTouchTap}
      >
        {guestPreviewUrl ? (
          <video
            autoPlay={playing && !previewExpired}
            className="h-full w-full bg-black object-contain"
            onCanPlay={() => setBuffering(false)}
            onError={() => {
              setBuffering(false)
              setPlaybackError('Guest preview is not available yet. Please try again later.')
            }}
            onLoadedMetadata={(e) => {
              if (Number.isFinite(e.currentTarget.duration) && e.currentTarget.duration > 0) {
                setVideoDuration(Math.round(e.currentTarget.duration))
              }
              if (elapsedSeconds > 0 && elapsedSeconds < GUEST_PREVIEW_LIMIT_SECONDS) {
                e.currentTarget.currentTime = elapsedSeconds
                lastGuestPreviewPositionRef.current = elapsedSeconds
              }
            }}
            onPlaying={() => setBuffering(false)}
            onTimeUpdate={handleVideoTimeUpdate}
            playsInline
            ref={videoRef}
            src={guestPreviewUrl}
          />
        ) : hlsActive ? (
          <video
            className="h-full w-full bg-black object-contain"
            onCanPlay={() => setBuffering(false)}
            onEnded={(e) => {
              const actualDur = Number.isFinite(e.currentTarget.duration) && e.currentTarget.duration > 0
                ? Math.round(e.currentTarget.duration)
                : durationSeconds
              persistProgress(actualDur)
              if (streamInfo?.nextEpisodeId && onPlayNextEpisode) {
                setShowNextEpisodePrompt(true)
                if (autoplayNextEpisode) setNextEpCountdown((c) => c ?? 5)
              } else {
                setPlaying(false)
                setShowControls(true)
              }
            }}
            onLoadedMetadata={(e) => {
              if (Number.isFinite(e.currentTarget.duration) && e.currentTarget.duration > 0) {
                setVideoDuration(Math.round(e.currentTarget.duration))
              }
            }}
            onPlaying={() => setBuffering(false)}
            onProgress={handleVideoTimeUpdate}
            onTimeUpdate={handleVideoTimeUpdate}
            onWaiting={() => setBuffering(true)}
            playsInline
            ref={videoRef}
          />
        ) : (
          <div className="relative h-full w-full bg-slate-950">
            {media.backdropUrl || media.image ? (
              <img
                src={media.backdropUrl || media.image}
                alt={media.title}
                className="h-full w-full object-cover opacity-35 blur-[1px]"
              />
            ) : (
              <div className={`h-full w-full bg-gradient-to-br ${media.color || 'from-slate-900 via-slate-950 to-black'}`} />
            )}
            <div className="absolute inset-0 bg-gradient-to-t from-black via-black/40 to-black/70" />
          </div>
        )}

        {/* Loading & Buffering Spinner */}
        {buffering && !playbackError && !checkoutStep && (
          <div className="pointer-events-none absolute inset-0 z-10 flex flex-col items-center justify-center gap-3 bg-black/35">
            <div className="h-12 w-12 animate-spin rounded-full border-4 border-blue-500/25 border-t-orange-400" />
            <span className="text-xs font-medium tracking-wide text-slate-300">Buffering stream...</span>
          </div>
        )}

        {/* Double-tap / Keyboard Seek Feedback Pulse */}
        {seekFeedback && (
          <div className="pointer-events-none absolute inset-0 z-20 flex items-center justify-center">
            <div className="rounded-full border border-white/15 bg-black/75 px-5 py-2.5 text-sm font-extrabold text-white shadow-2xl backdrop-blur-md">
              {seekFeedback.label}
            </div>
          </div>
        )}

        {/* Error & Retry Overlay */}
        {(playbackError || missingVideoStream) && !checkoutStep && (
          <div
            className="absolute inset-0 z-20 flex flex-col items-center justify-center gap-4 bg-black/85 p-6 text-center backdrop-blur-sm"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="grid h-14 w-14 place-items-center rounded-full border border-red-500/30 bg-red-500/15 text-red-300">
              <Icon name="wifi" className="h-7 w-7" />
            </div>
            <div>
              <h3 className="text-lg font-bold text-white">Playback Unavailable</h3>
              <p className="mt-1 max-w-md text-xs leading-relaxed text-slate-300">
                {playbackError || (
                  !streamInfo?.processingStatus || streamInfo.processingStatus === 'NO_VIDEO'
                    ? 'No video file has been uploaded for this title yet. Only poster and details are saved.'
                    : `Stream is currently unavailable (status: ${streamInfo.processingStatus}).`
                )}
              </p>
            </div>
            <div className="flex flex-wrap items-center justify-center gap-3">
              <button
                className="rounded-xl bg-gradient-to-r from-orange-500 to-blue-600 px-5 py-2.5 text-xs font-bold text-white shadow-lg shadow-blue-900/40 transition hover:from-orange-400 hover:to-blue-500"
                onClick={() => {
                  setPlaybackError('')
                  setBuffering(true)
                  setStreamRefreshNonce((n) => n + 1)
                  setHlsRetryNonce((n) => n + 1)
                }}
                type="button"
              >
                Retry Playback
              </button>
              <button
                className="rounded-xl border border-white/15 bg-white/5 px-5 py-2.5 text-xs font-semibold text-slate-200 transition hover:bg-white/10"
                onClick={handleClosePlayer}
                type="button"
              >
                Back to Catalog
              </button>
            </div>
          </div>
        )}

        {/* Continue Watching Resumed Pill with Restart Option */}
        {resumedBannerSec !== null && !checkoutStep && !playbackError && (
          <div
            className="absolute left-5 top-20 z-20 flex items-center gap-3 rounded-xl border border-white/15 bg-black/80 px-3.5 py-2 text-xs text-white shadow-xl backdrop-blur-md sm:left-8"
            onClick={(e) => e.stopPropagation()}
          >
            <span className="text-slate-300">
              Resumed from <strong className="text-white">{formatPlayerTime(resumedBannerSec)}</strong>
            </span>
            <button
              className="flex items-center gap-1 rounded-lg bg-gradient-to-r from-orange-500 to-blue-600 px-2.5 py-1 text-[11px] font-bold text-white hover:from-orange-400 hover:to-blue-500"
              onClick={() => {
                setResumedBannerSec(null)
                seekToSeconds(0, 'Restarted')
              }}
              type="button"
            >
              <Icon name="restart" className="h-3 w-3" />
              Start Over
            </button>
            <button
              aria-label="Dismiss resume notice"
              className="text-slate-400 hover:text-white"
              onClick={() => setResumedBannerSec(null)}
              type="button"
            >
              <Icon name="close" className="h-3.5 w-3.5" />
            </button>
          </div>
        )}

        {/* Center Quick Transport (Rewind 10s · Play/Pause · Forward 10s) */}
        {!playbackError && !missingVideoStream && !checkoutStep && (
          <div
            className={`pointer-events-none absolute inset-0 z-10 flex items-center justify-center gap-8 transition-opacity duration-300 sm:gap-12 ${
              !playing || !hlsActive || showControls ? 'opacity-100' : 'opacity-0'
            }`}
          >
            <button
              aria-label="Rewind 10 seconds"
              className="pointer-events-auto grid h-12 w-12 place-items-center rounded-full bg-black/45 text-white backdrop-blur-md transition hover:scale-105 hover:bg-black/70"
              onClick={(e) => {
                e.stopPropagation()
                bumpControls()
                seekToSeconds((resumeRef.current || elapsedSeconds) - 10, '-10s')
              }}
              type="button"
            >
              <Icon name="rewind10" className="h-6 w-6" />
            </button>
            <button
              aria-label={playing ? 'Pause playback' : 'Play playback'}
              className="pointer-events-auto grid h-16 w-16 place-items-center rounded-full bg-gradient-to-br from-orange-500/95 to-blue-600/95 text-white shadow-2xl shadow-blue-950/60 backdrop-blur-md transition hover:scale-105 hover:from-orange-400 hover:to-blue-500 sm:h-20 sm:w-20"
              onClick={(e) => {
                e.stopPropagation()
                togglePlayback()
              }}
              type="button"
            >
              <Icon name={playing ? 'pause' : 'play'} className="h-8 w-8 sm:h-10 sm:w-10" />
            </button>
            <button
              aria-label="Forward 10 seconds"
              className="pointer-events-auto grid h-12 w-12 place-items-center rounded-full bg-black/45 text-white backdrop-blur-md transition hover:scale-105 hover:bg-black/70"
              onClick={(e) => {
                e.stopPropagation()
                bumpControls()
                seekToSeconds((resumeRef.current || elapsedSeconds) + 10, '+10s')
              }}
              type="button"
            >
              <Icon name="forward10" className="h-6 w-6" />
            </button>
          </div>
        )}

        {/* Top Header Chrome */}
        <div
          className={`absolute inset-x-0 top-0 z-20 flex items-center justify-between bg-gradient-to-b from-black/90 via-black/50 to-transparent px-4 py-4 transition-opacity duration-300 sm:px-7 sm:py-5 ${
            showControls || !playing || settingsOpen ? 'opacity-100' : 'pointer-events-none opacity-0'
          }`}
          onClick={(e) => e.stopPropagation()}
        >
          <button
            className="flex items-center gap-2 rounded-full bg-white/10 px-3 py-1.5 text-xs font-semibold text-white backdrop-blur transition hover:bg-white/20 sm:text-sm"
            onClick={handleClosePlayer}
            type="button"
          >
            <Icon name="chevronLeft" className="h-4 w-4 sm:h-5 sm:w-5" />
            Back
          </button>

          <div className="min-w-0 px-3 text-center">
            <p className="truncate text-xs font-bold text-white sm:text-sm">{media.title}</p>
            <p className="mt-0.5 truncate text-[10px] text-slate-300">
              {media.genre} · {resolvedQualityLabel} · {muted || volume === 0 ? 'Muted' : audio}
              {subs !== 'Off' ? ` · CC: ${subs}` : ''}
              {playbackSpeed !== 1 ? ` · ${playbackSpeed}x` : ''}
            </p>
          </div>

          <div className="flex items-center gap-2 sm:gap-3">
            {connectionStatus && (
              <span className="hidden rounded-full bg-emerald-500/20 px-2.5 py-0.5 text-[10px] font-semibold text-emerald-300 sm:inline">
                {connectionStatus}
              </span>
            )}
            {canShareToHomeTheatre && (
              <button
                aria-label="Home Theatre QR code"
                className="rounded-lg border border-amber-400/40 bg-amber-500/15 p-1.5 text-amber-200 transition hover:border-amber-300/70 hover:bg-amber-500/25 hover:text-amber-100"
                onClick={() => {
                  setShareLinkCopied(false)
                  setHomeTheatreOpen(true)
                }}
                title="Home Theatre"
                type="button"
              >
                <Icon name="tv" className="h-4 w-4 sm:h-5 sm:w-5" />
              </button>
            )}
            <button
              aria-label="Keyboard shortcuts"
              className={`hidden rounded-lg p-1.5 transition sm:block ${shortcutsOpen ? 'bg-white/20 text-white' : 'text-white/75 hover:text-white'}`}
              onClick={() => setShortcutsOpen((open) => !open)}
              title="Keyboard shortcuts"
              type="button"
            >
              <Icon name="info" className="h-4 w-4" />
            </button>
            <button
              aria-label="Connection status"
              className="rounded-lg p-1.5 text-white/75 transition hover:text-white"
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
              className={`rounded-lg p-1.5 transition ${settingsOpen ? 'bg-gradient-to-r from-orange-500 to-blue-600 text-white' : 'text-white/80 hover:bg-white/10 hover:text-white'}`}
              onClick={() => {
                setShortcutsOpen(false)
                setSettingsOpen((open) => !open)
              }}
              type="button"
            >
              <Icon name="settings" className="h-4 w-4 sm:h-5 sm:w-5" />
            </button>
          </div>
        </div>

        {/* Keyboard Shortcuts Reference */}
        {shortcutsOpen && (
          <div
            className="absolute right-6 top-16 z-30 w-64 rounded-2xl border border-white/15 bg-[#0f1324]/95 p-4 text-[11px] text-slate-200 shadow-2xl backdrop-blur-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mb-2 flex items-center justify-between border-b border-white/10 pb-2">
              <span className="font-bold text-white">Keyboard Shortcuts</span>
              <button className="text-slate-400 hover:text-white" onClick={() => setShortcutsOpen(false)} type="button">
                <Icon name="close" className="h-3.5 w-3.5" />
              </button>
            </div>
            <div className="grid grid-cols-2 gap-y-1.5 text-[10px]">
              <span className="text-slate-400">Play / Pause</span><span className="text-right font-mono text-white">Space / K</span>
              <span className="text-slate-400">Rewind 10s</span><span className="text-right font-mono text-white">← / J</span>
              <span className="text-slate-400">Forward 10s</span><span className="text-right font-mono text-white">→ / L</span>
              <span className="text-slate-400">Volume</span><span className="text-right font-mono text-white">↑ / ↓</span>
              <span className="text-slate-400">Mute</span><span className="text-right font-mono text-white">M</span>
              <span className="text-slate-400">Fullscreen</span><span className="text-right font-mono text-white">F</span>
              <span className="text-slate-400">Picture-in-Picture</span><span className="text-right font-mono text-white">P</span>
              <span className="text-slate-400">Captions Toggle</span><span className="text-right font-mono text-white">C</span>
              <span className="text-slate-400">Speed</span><span className="text-right font-mono text-white">&lt; / &gt;</span>
            </div>
          </div>
        )}

        {/* JioHotstar-Style Tabbed Settings Drawer */}
        {settingsOpen && (
          <div
            aria-label="Player settings menu"
            className="absolute bottom-24 right-4 z-30 w-80 max-w-[calc(100vw-2rem)] rounded-2xl border border-white/15 bg-[#0f1324]/95 p-4 text-xs shadow-2xl backdrop-blur-xl sm:right-6"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
          >
            <div className="mb-3 flex items-center justify-between border-b border-white/10 pb-2.5">
              <div className="flex gap-1">
                {[
                  ['quality', 'Quality'],
                  ['audio', 'Audio'],
                  ['subtitles', 'Subtitles'],
                  ['speed', 'Speed'],
                ].map(([tabId, label]) => (
                  <button
                    className={`rounded-lg px-2.5 py-1 text-[11px] font-bold transition ${
                      settingsTab === tabId ? 'bg-gradient-to-r from-orange-500 to-blue-600 text-white' : 'text-slate-400 hover:bg-white/10 hover:text-white'
                    }`}
                    key={tabId}
                    onClick={() => setSettingsTab(tabId)}
                    type="button"
                  >
                    {label}
                  </button>
                ))}
              </div>
              <button className="text-slate-400 hover:text-white" onClick={() => setSettingsOpen(false)} type="button">
                <Icon name="close" className="h-4 w-4" />
              </button>
            </div>

            {settingsTab === 'quality' && (
              <div className="space-y-1.5">
                <p className="mb-2 text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                  Streaming Quality
                </p>
                {qualityOptions.map((option) => (
                  <button
                    className={`flex w-full items-center justify-between rounded-xl px-3 py-2 text-left text-xs font-semibold transition ${
                      quality === option
                        ? 'bg-orange-500/20 text-orange-200 ring-1 ring-orange-400/50'
                        : 'text-slate-200 hover:bg-white/10'
                    }`}
                    key={option}
                    onClick={() => updateTracks({ quality: option })}
                    type="button"
                  >
                    <span>{formatQualityOptionLabel(option, streamInfo?.qualities, activeAutoLabel)}</span>
                    {quality === option && <Icon name="check" className="h-4 w-4 text-orange-300" />}
                  </button>
                ))}
              </div>
            )}

            {settingsTab === 'audio' && (
              <div className="space-y-1.5">
                <p className="mb-2 text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                  Audio Language
                </p>
                {audioOptions.map((language) => (
                  <button
                    className={`flex w-full items-center justify-between rounded-xl px-3 py-2 text-left text-xs font-semibold transition ${
                      audio === language
                        ? 'bg-orange-500/20 text-orange-200 ring-1 ring-orange-400/50'
                        : 'text-slate-200 hover:bg-white/10'
                    }`}
                    key={language}
                    onClick={() => updateTracks({ audio: language })}
                    type="button"
                  >
                    <span>{language}</span>
                    {audio === language && <Icon name="check" className="h-4 w-4 text-orange-300" />}
                  </button>
                ))}
              </div>
            )}

            {settingsTab === 'subtitles' && (
              <div className="space-y-3">
                <div>
                  <p className="mb-1.5 text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                    Subtitle Track
                  </p>
                  <div className="flex flex-wrap gap-1.5">
                    {subtitleOptions.map((option) => (
                      <button
                        className={`rounded-lg px-2.5 py-1 text-[11px] font-semibold transition ${
                          subs === option
                            ? 'bg-orange-500 text-white'
                            : 'bg-white/10 text-slate-300 hover:bg-white/20'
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

                {subtitleOptions.length > 1 && (
                  <>
                    <div className="border-t border-white/10 pt-2.5">
                      <div className="mb-1 flex items-center justify-between text-[10px] text-slate-400">
                        <span className="font-semibold uppercase tracking-wider">Sync Offset</span>
                        <span className="font-mono text-white">
                          {subtitleOffset > 0 ? `+${subtitleOffset}s` : `${subtitleOffset}s`}
                        </span>
                      </div>
                      <div className="flex items-center gap-2">
                        <button
                          className="rounded bg-white/10 px-2 py-1 text-[10px] font-bold hover:bg-white/20"
                          onClick={() => setSubtitleOffset((o) => Math.max(-5, Number((o - 0.5).toFixed(1))))}
                          type="button"
                        >
                          -0.5s
                        </button>
                        <button
                          className="flex-1 rounded bg-white/5 py-1 text-[10px] text-slate-300 hover:bg-white/15"
                          onClick={() => setSubtitleOffset(0)}
                          type="button"
                        >
                          Reset
                        </button>
                        <button
                          className="rounded bg-white/10 px-2 py-1 text-[10px] font-bold hover:bg-white/20"
                          onClick={() => setSubtitleOffset((o) => Math.min(5, Number((o + 0.5).toFixed(1))))}
                          type="button"
                        >
                          +0.5s
                        </button>
                      </div>
                    </div>

                    <div className="space-y-2 border-t border-white/10 pt-2.5">
                      <p className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">Appearance</p>
                      <div className="flex flex-wrap gap-1.5">
                        {Object.entries(SUBTITLE_FONT_SIZES).map(([key, cfg]) => (
                          <button
                            className={`rounded px-2 py-0.5 text-[10px] font-semibold ${
                              subtitleStyle.fontSize === key ? 'bg-orange-500 text-white' : 'bg-white/10 text-slate-300'
                            }`}
                            key={key}
                            onClick={() => handleUpdateSubtitleStyle({ fontSize: key })}
                            type="button"
                          >
                            {cfg.label}
                          </button>
                        ))}
                      </div>
                      <div className="flex flex-wrap gap-1.5">
                        {Object.entries(SUBTITLE_COLORS).map(([key, cfg]) => (
                          <button
                            className={`rounded px-2 py-0.5 text-[10px] font-semibold ${
                              subtitleStyle.color === key ? 'bg-orange-500 text-white' : 'bg-white/10 text-slate-300'
                            }`}
                            key={key}
                            onClick={() => handleUpdateSubtitleStyle({ color: key })}
                            type="button"
                          >
                            {cfg.label}
                          </button>
                        ))}
                      </div>
                      <div className="flex flex-wrap gap-1.5">
                        {Object.entries(SUBTITLE_BACKGROUNDS).map(([key, cfg]) => (
                          <button
                            className={`rounded px-2 py-0.5 text-[10px] font-semibold ${
                              subtitleStyle.background === key ? 'bg-orange-500 text-white' : 'bg-white/10 text-slate-300'
                            }`}
                            key={key}
                            onClick={() => handleUpdateSubtitleStyle({ background: key })}
                            type="button"
                          >
                            {cfg.label}
                          </button>
                        ))}
                      </div>
                    </div>
                  </>
                )}
              </div>
            )}

            {settingsTab === 'speed' && (
              <div className="grid grid-cols-3 gap-2">
                {PLAYBACK_SPEEDS.map((spd) => (
                  <button
                    className={`rounded-xl py-2 text-xs font-bold transition ${
                      playbackSpeed === spd
                        ? 'bg-orange-500 text-white'
                        : 'bg-white/10 text-slate-200 hover:bg-white/20'
                    }`}
                    key={spd}
                    onClick={() => setPlaybackSpeed(spd)}
                    type="button"
                  >
                    {spd}x
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        {/* Active WebVTT Subtitles Overlay (Visible Inside Fullscreen Too) */}
        {subs !== 'Off' && activeCue?.text && (
          <div className="pointer-events-none absolute inset-x-0 bottom-28 z-20 flex justify-center px-6">
            <span
              className={`max-w-2xl whitespace-pre-line rounded-lg px-4 py-1.5 text-center font-medium shadow-xl ${subFontClass}`}
              style={{
                color: subColorHex,
                backgroundColor: subBgCss,
                textShadow: '0 1px 3px rgba(0,0,0,0.9)',
              }}
            >
              {activeCue.text}
            </span>
          </div>
        )}

        {/* Skip Intro / Skip Recap / Skip Credits (Backend Timestamps Only) */}
        {activeSkip && !checkoutStep && (
          <div
            className="absolute bottom-28 right-5 z-20 sm:right-8"
            onClick={(e) => e.stopPropagation()}
          >
            <button
              className="flex items-center gap-2 rounded-xl border border-white/25 bg-black/80 px-4 py-2 text-xs font-bold text-white shadow-2xl backdrop-blur-md transition hover:border-orange-400 hover:bg-orange-500"
              onClick={() => {
                if (activeSkip.type === 'CREDITS' && streamInfo?.nextEpisodeId && onPlayNextEpisode) {
                  setNextEpCountdown(null)
                  setShowNextEpisodePrompt(false)
                  onPlayNextEpisode(streamInfo)
                } else {
                  seekToSeconds(activeSkip.targetSeconds, activeSkip.label)
                }
              }}
              type="button"
            >
              {activeSkip.label}
              <Icon name="chevronRight" className="h-3.5 w-3.5" />
            </button>
          </div>
        )}

        {/* Bottom Controls Chrome */}
        <div
          className={`absolute inset-x-0 bottom-0 z-20 bg-gradient-to-t from-black/95 via-black/75 to-transparent px-4 pb-4 pt-16 transition-opacity duration-300 sm:px-7 sm:pb-6 ${
            showControls || !playing || settingsOpen ? 'opacity-100' : 'pointer-events-none opacity-0'
          }`}
          onClick={(e) => e.stopPropagation()}
        >
          {/* Progress Timeline with Buffered Track & Hover Time Tooltip */}
          <div className="mb-3">
            <div
              aria-label="Seek timeline"
              aria-valuemax={durationSeconds}
              aria-valuemin={0}
              aria-valuenow={elapsedSeconds}
              className="group relative h-2 w-full cursor-pointer rounded-full bg-white/25 transition-all hover:h-2.5"
              onClick={handleTimelineSeek}
              onMouseLeave={() => setHoverSeek(null)}
              onMouseMove={handleTimelineHover}
              role="slider"
              tabIndex={0}
            >
              {bufferedPercent > 0 && (
                <div
                  className="pointer-events-none absolute inset-y-0 left-0 rounded-full bg-white/30"
                  style={{ width: `${bufferedPercent}%` }}
                />
              )}
              <div
                className="pointer-events-none relative h-full rounded-full bg-gradient-to-r from-orange-400 via-orange-500 to-blue-500 transition-all"
                style={{ width: `${playbackProgress}%` }}
              >
                <span className="absolute -right-1.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 rounded-full bg-white opacity-0 shadow-md transition-opacity group-hover:opacity-100" />
              </div>
              {hoverSeek && (
                <span
                  className="pointer-events-none absolute -top-7 -translate-x-1/2 rounded bg-black/90 px-2 py-0.5 font-mono text-[10px] font-bold text-white shadow"
                  style={{ left: `${hoverSeek.pct}%` }}
                >
                  {formatPlayerTime(hoverSeek.sec)}
                </span>
              )}
            </div>
            <div className="mt-1.5 flex items-center justify-between text-[11px] font-medium text-slate-300">
              <span>
                {formatPlayerTime(elapsedSeconds)}
                {(hasGuestPlayback || (!hasFullPlaybackAccess && !isLiveOrSports)) ? ' · Preview (30s)' : ''}
              </span>
              <span>{formatDurationFromSeconds(durationSeconds)}</span>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2 sm:gap-3.5">
            <button
              aria-label={playing ? 'Pause' : 'Play'}
              className="rounded-lg p-1.5 text-white transition hover:bg-white/10 hover:text-orange-300"
              onClick={togglePlayback}
              type="button"
            >
              <Icon name={playing ? 'pause' : 'play'} className="h-5 w-5 sm:h-6 sm:w-6" />
            </button>
            <button
              aria-label="Rewind 10s"
              className="hidden rounded-lg p-1.5 text-white/85 transition hover:bg-white/10 hover:text-white sm:inline-flex"
              onClick={() => seekToSeconds((resumeRef.current || elapsedSeconds) - 10, '-10s')}
              type="button"
            >
              <Icon name="rewind10" className="h-5 w-5" />
            </button>
            <button
              aria-label="Forward 10s"
              className="hidden rounded-lg p-1.5 text-white/85 transition hover:bg-white/10 hover:text-white sm:inline-flex"
              onClick={() => seekToSeconds((resumeRef.current || elapsedSeconds) + 10, '+10s')}
              type="button"
            >
              <Icon name="forward10" className="h-5 w-5" />
            </button>

            <div className="flex items-center gap-2">
              <button
                aria-label={muted || volume === 0 ? 'Unmute' : 'Mute'}
                className="rounded-lg p-1.5 text-white/80 transition hover:bg-white/10 hover:text-white"
                onClick={() => setMuted((m) => !m)}
                type="button"
              >
                <Icon name={muted || volume === 0 ? 'mute' : 'volume'} className="h-5 w-5" />
              </button>
              <input
                aria-label="Volume"
                className="hidden h-1 w-20 cursor-pointer accent-orange-500 sm:block"
                max={1}
                min={0}
                onChange={(e) => {
                  const val = Number(e.target.value)
                  setVolume(val)
                  setMuted(val === 0)
                }}
                step={0.05}
                type="range"
                value={muted ? 0 : volume}
              />
            </div>

            <div className="flex-1" />

            <button
              aria-label="Playback speed"
              className="rounded-lg bg-white/10 px-2.5 py-1 text-[11px] font-bold text-white hover:bg-white/20"
              onClick={() => {
                const idx = PLAYBACK_SPEEDS.indexOf(playbackSpeed)
                setPlaybackSpeed(PLAYBACK_SPEEDS[(idx + 1) % PLAYBACK_SPEEDS.length])
              }}
              type="button"
            >
              {playbackSpeed}x
            </button>

            {qualityOptions.length > 0 && (
              <button
                aria-label="Video quality menu"
                className="hidden rounded-lg bg-white/10 px-2.5 py-1 text-[11px] font-semibold text-white hover:bg-white/20 md:inline-flex"
                onClick={() => {
                  setSettingsTab('quality')
                  setSettingsOpen(true)
                }}
                type="button"
              >
                {resolvedQualityLabel}
              </button>
            )}

            <button
              aria-label="Audio & subtitles"
              className={`rounded-lg p-1.5 transition ${subs !== 'Off' ? 'bg-orange-500 text-white' : 'bg-white/10 text-white/80 hover:bg-white/20 hover:text-white'}`}
              onClick={() => {
                setSettingsTab('subtitles')
                setSettingsOpen((open) => !open)
              }}
              title="Audio & Subtitles"
              type="button"
            >
              <Icon name="subtitles" className="h-4 w-4 sm:h-5 sm:w-5" />
            </button>

            {canPip && hlsActive && (
              <button
                aria-label={isPip ? 'Exit Picture in Picture' : 'Picture in Picture'}
                className={`rounded-lg p-1.5 transition ${isPip ? 'bg-orange-500 text-white' : 'bg-white/10 text-white/80 hover:bg-white/20 hover:text-white'}`}
                onClick={togglePip}
                type="button"
              >
                <Icon name="pip" className="h-4 w-4 sm:h-5 sm:w-5" />
              </button>
            )}

            <button
              aria-label={isFullscreen ? 'Exit fullscreen' : 'Enter fullscreen'}
              className="rounded-lg bg-white/10 p-1.5 text-white hover:bg-white/20"
              onClick={toggleFullscreen}
              type="button"
            >
              <Icon name={isFullscreen ? 'fullscreenExit' : 'fullscreen'} className="h-4 w-4 sm:h-5 sm:w-5" />
            </button>
          </div>
        </div>

        {/* Rich Next Episode Card with Thumbnail, Duration & Countdown */}
        {(showNextEpisodePrompt || nextEpCountdown !== null) && streamInfo?.nextEpisodeId && (
          <div
            className="absolute bottom-24 right-4 z-30 w-80 max-w-[calc(100vw-2rem)] overflow-hidden rounded-2xl border border-white/15 bg-[#0f1324]/95 shadow-2xl backdrop-blur-xl sm:right-6"
            onClick={(e) => e.stopPropagation()}
          >
            {(streamInfo.nextEpisodeThumbnailUrl || media.image) && (
              <div className="relative h-28 w-full overflow-hidden bg-slate-900">
                <img
                  alt={streamInfo.nextEpisodeTitle || 'Next episode'}
                  className="h-full w-full object-cover opacity-80"
                  src={streamInfo.nextEpisodeThumbnailUrl || media.image}
                />
                <div className="absolute inset-0 bg-gradient-to-t from-[#0f1324] via-transparent to-black/40" />
                {streamInfo.nextEpisodeDuration && (
                  <span className="absolute bottom-2 right-3 rounded bg-black/80 px-2 py-0.5 text-[10px] font-bold text-slate-200">
                    {streamInfo.nextEpisodeDuration}
                  </span>
                )}
              </div>
            )}
            <div className="p-4">
              <p className="text-[10px] font-bold uppercase tracking-wider text-orange-300">
                {autoplayNextEpisode && nextEpCountdown !== null
                  ? `Up Next in ${nextEpCountdown}s`
                  : 'Next Episode Ready'}
              </p>
              <p className="mt-1 text-sm font-bold text-white">
                S{streamInfo.nextSeasonNumber}:E{streamInfo.nextEpisodeNumber} · {streamInfo.nextEpisodeTitle}
              </p>
              <div className="mt-3 flex gap-2">
                <button
                  className="flex-1 rounded-xl bg-gradient-to-r from-orange-500 to-blue-600 py-2 text-xs font-bold text-white transition hover:from-orange-400 hover:to-blue-500"
                  onClick={() => {
                    setNextEpCountdown(null)
                    setShowNextEpisodePrompt(false)
                    onPlayNextEpisode(streamInfo)
                  }}
                  type="button"
                >
                  Play Next Episode
                </button>
                <button
                  className="rounded-xl border border-white/15 px-3 py-2 text-xs font-semibold text-slate-300 hover:text-white"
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
          </div>
        )}

        {/* Subscription / Purchase Gate & Razorpay Checkout Integration */}
        {checkoutStep && (
          <div
            aria-label="Subscription checkout"
            aria-modal="true"
            className="absolute inset-0 z-20 grid place-items-center overflow-y-auto bg-black/75 p-4 backdrop-blur-sm"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
          >
            <div className="w-full max-w-lg rounded-3xl border border-white/10 bg-[#111116] p-6 shadow-2xl sm:p-8">
              {checkoutStep === 'prompt' && (
                <div className="text-center">
                  <span className="mx-auto grid h-14 w-14 place-items-center rounded-full bg-blue-500/15 text-blue-300">
                    <Icon name="crown" className="h-6 w-6" />
                  </span>
                  <h2 className="mt-5 text-2xl font-black text-white">
                    {serverRequiresPayment ? `Unlock ${media.title}` : `Enjoying ${media.title}?`}
                  </h2>
                  <p className="mt-3 text-sm leading-6 text-slate-400">
                    {hasGuestPlayback
                      ? 'Sign in to keep watching this title and continue from where your preview stopped.'
                      : serverRequiresPayment
                      ? 'This title requires an active subscription or purchase via Razorpay to stream.'
                      : 'Your 30-second preview is over. Choose a subscription to keep watching the full title.'}
                  </p>
                  <button
                    className="mt-6 w-full rounded-xl bg-gradient-to-r from-orange-500 to-blue-600 py-3 text-sm font-bold text-white transition hover:from-orange-400 hover:to-blue-500"
                    onClick={() => {
                      if (hasGuestPlayback) {
                        onSubscribe?.({
                          elapsedSeconds: Math.min(elapsedSeconds, GUEST_PREVIEW_LIMIT_SECONDS),
                        })
                      } else {
                        setCheckoutStep('plans')
                      }
                    }}
                    type="button"
                  >
                    {hasGuestPlayback ? 'Sign In to Continue' : 'Subscribe to Continue'}
                  </button>
                  {!hasGuestPlayback && streamInfo?.rentalPrice > 0 && (
                    <button
                      className="mt-2.5 w-full rounded-xl border border-amber-400/40 bg-amber-500/15 py-3 text-sm font-bold text-amber-200 transition hover:bg-amber-500/25"
                      onClick={() => setPaymentModalMode('MOVIE_RENTAL')}
                      type="button"
                    >
                      Rent for ₹{streamInfo.rentalPrice} ({streamInfo.rentalHours || 48} hours)
                    </button>
                  )}
                  {!hasGuestPlayback && streamInfo?.purchasePrice > 0 && (
                    <button
                      className="mt-2.5 w-full rounded-xl border border-white/15 bg-white/[0.06] py-3 text-sm font-bold text-white transition hover:bg-white/15"
                      onClick={() => setPaymentModalMode('MOVIE_PURCHASE')}
                      type="button"
                    >
                      Buy Movie for ₹{streamInfo.purchasePrice}
                    </button>
                  )}
                  <button
                    className="mt-3 w-full rounded-xl border border-white/10 py-3 text-sm font-semibold text-slate-300 transition hover:bg-white/[0.05]"
                    onClick={() => {
                      if (serverRequiresPayment) {
                        handleClosePlayer()
                      } else {
                        setCheckoutStep(null)
                      }
                    }}
                    type="button"
                  >
                    {serverRequiresPayment ? 'Back to Catalog' : 'Not now'}
                  </button>
                </div>
              )}

              {checkoutStep === 'plans' && (
                <>
                  <p className="text-[10px] font-bold uppercase tracking-[0.22em] text-orange-300">Choose a plan</p>
                  <h2 className="mt-2 text-2xl font-black text-white">Watch without limits</h2>
                  <p className="mt-2 text-sm text-slate-400">Select a plan to open Razorpay Checkout.</p>
                  <div className="mt-5 grid gap-3">
                    {(plans?.length ? plans : defaultPlans).map((plan) => (
                      <button
                        className={`flex items-center justify-between gap-4 rounded-xl border p-4 text-left transition ${
                          selectedPlan?.id === plan.id
                            ? 'border-orange-400 bg-gradient-to-r from-orange-500/15 to-blue-500/15'
                            : 'border-white/10 bg-white/[0.03] hover:border-white/25'
                        }`}
                        key={plan.id}
                        onClick={() => {
                          setSelectedPlan(plan)
                          setPaymentModalMode('SUBSCRIPTION')
                        }}
                        type="button"
                      >
                        <span>
                          <span className="block text-sm font-bold text-white">{plan.name}</span>
                          <span className="mt-1 block text-[10px] text-slate-400">{plan.quality} · {plan.devices}</span>
                        </span>
                        <span className="shrink-0 text-sm font-extrabold text-white">
                          {plan.price}<span className="text-[10px] font-medium text-slate-400">{plan.period || '/month'}</span>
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

              {checkoutStep === 'success' && (
                <div className="text-center">
                  <span className="mx-auto grid h-14 w-14 place-items-center rounded-full bg-green-500/15 text-green-300">
                    <Icon name="check" className="h-7 w-7" />
                  </span>
                  <h2 className="mt-5 text-2xl font-black text-white">Access Verified</h2>
                  <p className="mt-3 text-sm leading-6 text-slate-400">
                    Your payment is verified and access is now active. Enjoy streaming!
                  </p>
                  <button
                    className="mt-6 w-full rounded-xl bg-gradient-to-r from-orange-500 to-blue-600 py-3 text-sm font-bold text-white transition hover:from-orange-400 hover:to-blue-500"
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

        {homeTheatreOpen && (
          <div
            className="fixed inset-0 z-[70] grid place-items-center bg-black/80 p-4 backdrop-blur-sm"
            onClick={(event) => {
              event.stopPropagation()
              setHomeTheatreOpen(false)
            }}
          >
            <section
              aria-labelledby="player-home-theatre-title"
              aria-modal="true"
              className="relative w-full max-w-sm rounded-2xl border border-amber-400/25 bg-[#16181f] p-5 text-center shadow-2xl shadow-amber-950/30"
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
              <Icon className="mx-auto h-6 w-6 text-amber-300" name="tv" />
              <h2 className="mt-2 text-lg font-bold text-white" id="player-home-theatre-title">
                Continue on another device
              </h2>
              <p className="mt-1 text-xs text-slate-400">
                Scan to open {media.title}. The other device will resume from your latest saved progress.
              </p>
              <div className="mx-auto mt-4 grid min-h-[256px] w-[256px] place-items-center rounded-xl bg-white p-2">
                {homeTheatreQr?.link === homeTheatreLink ? (
                  <img alt={`QR code to continue watching ${media.title}`} className="h-60 w-60" src={homeTheatreQr.dataUrl} />
                ) : homeTheatreQrError?.link === homeTheatreLink ? (
                  <p className="px-4 text-xs text-red-600" role="alert">{homeTheatreQrError.message}</p>
                ) : (
                  <p className="text-xs text-slate-600">Generating QR code…</p>
                )}
              </div>
              <div className="mt-4 text-left">
                <label className="text-xs font-semibold text-slate-300" htmlFor="player-home-theatre-link">
                  Or share this link
                </label>
                <div className="mt-1.5 flex gap-2">
                  <input
                    className="min-w-0 flex-1 rounded-lg border border-white/10 bg-black/30 px-2.5 py-2 text-[11px] text-slate-200"
                    id="player-home-theatre-link"
                    onFocus={(event) => event.target.select()}
                    readOnly
                    value={homeTheatreLink}
                  />
                  <button
                    className="shrink-0 rounded-lg border border-amber-300/50 bg-gradient-to-r from-amber-600 via-amber-400 to-yellow-200 px-3 py-2 text-xs font-bold text-[#211807] transition hover:brightness-110"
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

        <RazorpayPaymentModal
          media={media}
          mode={paymentModalMode || 'SUBSCRIPTION'}
          onClose={() => setPaymentModalMode(null)}
          onVerified={handlePaymentVerified}
          open={Boolean(paymentModalMode)}
          plan={selectedPlan}
        />
      </div>
    </div>
  )
}

export default VideoPlayer
