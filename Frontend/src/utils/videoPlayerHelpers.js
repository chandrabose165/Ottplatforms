import { parseDurationSeconds } from './duration.js'

export const PLAYBACK_SPEEDS = [0.5, 0.75, 1, 1.25, 1.5, 2]
export const GUEST_PREVIEW_LIMIT_SECONDS = 30

const GUEST_PREVIEW_PROGRESS_PREFIX = 'cineflick.guestPreviewProgress.'

function resolveGuestPreviewStorage(storage) {
  if (storage !== undefined) return storage
  try {
    return typeof localStorage === 'undefined' ? null : localStorage
  } catch (error) {
    console.warn('Guest preview progress storage is unavailable.', error)
    return null
  }
}

function guestPreviewProgressKey(assetKey) {
  return `${GUEST_PREVIEW_PROGRESS_PREFIX}${encodeURIComponent(String(assetKey))}`
}

export function loadGuestPreviewProgress(assetKey, storage) {
  const exhaustedProgress = {
    watchedSeconds: GUEST_PREVIEW_LIMIT_SECONDS,
    resumeSeconds: GUEST_PREVIEW_LIMIT_SECONDS,
  }
  if (!assetKey) return exhaustedProgress
  const targetStorage = resolveGuestPreviewStorage(storage)
  if (!targetStorage) return exhaustedProgress

  try {
    const raw = targetStorage.getItem(guestPreviewProgressKey(assetKey))
    if (raw === null) return { watchedSeconds: 0, resumeSeconds: 0 }
    const parsed = JSON.parse(raw)
    const watchedSeconds = Number(parsed?.watchedSeconds)
    const resumeSeconds = Number(parsed?.resumeSeconds)
    if (
      !Number.isFinite(watchedSeconds)
      || watchedSeconds < 0
      || !Number.isFinite(resumeSeconds)
      || resumeSeconds < 0
    ) {
      console.warn('Invalid guest preview progress; requiring sign-in.')
      return exhaustedProgress
    }
    return {
      watchedSeconds: Math.min(GUEST_PREVIEW_LIMIT_SECONDS, Math.floor(watchedSeconds)),
      resumeSeconds: Math.min(GUEST_PREVIEW_LIMIT_SECONDS, Math.floor(resumeSeconds)),
    }
  } catch (error) {
    console.warn('Could not read guest preview progress; requiring sign-in.', error)
    return exhaustedProgress
  }
}

export function saveGuestPreviewProgress(assetKey, progress, storage) {
  if (!assetKey) return null
  const targetStorage = resolveGuestPreviewStorage(storage)
  if (!targetStorage) return null

  try {
    const key = guestPreviewProgressKey(assetKey)
    const raw = targetStorage.getItem(key)
    const previous = raw === null
      ? { watchedSeconds: 0, resumeSeconds: 0 }
      : JSON.parse(raw)
    const previousWatchedSeconds = Number(previous?.watchedSeconds)
    const previousResumeSeconds = Number(previous?.resumeSeconds)
    if (
      !Number.isFinite(previousWatchedSeconds)
      || previousWatchedSeconds < 0
      || !Number.isFinite(previousResumeSeconds)
      || previousResumeSeconds < 0
    ) {
      return null
    }
    const requestedWatchedSeconds = Number(progress?.watchedSeconds)
    const requestedResumeSeconds = Number(progress?.resumeSeconds)
    const storedProgress = {
      watchedSeconds: Math.min(
        GUEST_PREVIEW_LIMIT_SECONDS,
        Math.max(previousWatchedSeconds, Math.floor(Number.isFinite(requestedWatchedSeconds) ? requestedWatchedSeconds : 0)),
      ),
      resumeSeconds: Math.min(
        GUEST_PREVIEW_LIMIT_SECONDS,
        Math.max(0, Math.floor(Number.isFinite(requestedResumeSeconds) ? requestedResumeSeconds : 0)),
      ),
    }
    targetStorage.setItem(key, JSON.stringify(storedProgress))
    return storedProgress
  } catch (error) {
    console.warn('Could not save guest preview progress; requiring sign-in.', error)
    return null
  }
}

const PLAYBACK_RESUME_PREFIX = 'cineflick.playbackResume.'

function playbackResumeKey(profileId, assetKey) {
  const safeProfile = encodeURIComponent(String(profileId || 'Person'))
  const safeAsset = encodeURIComponent(String(assetKey))
  return `${PLAYBACK_RESUME_PREFIX}${safeProfile}.${safeAsset}`
}

export function loadPlaybackResume(profileId, assetKey, storage) {
  if (!assetKey) return null
  const targetStorage = resolveGuestPreviewStorage(storage)
  if (!targetStorage) return null
  try {
    const raw = targetStorage.getItem(playbackResumeKey(profileId, assetKey))
    if (!raw) return null
    const parsed = JSON.parse(raw)
    const elapsedSeconds = Number(parsed?.elapsedSeconds)
    const progress = Number(parsed?.progress)
    if (!Number.isFinite(elapsedSeconds) || elapsedSeconds <= 0) return null
    return {
      elapsedSeconds: Math.floor(elapsedSeconds),
      progress: Number.isFinite(progress) && progress > 0 ? Math.min(100, Math.round(progress)) : 1,
      updatedAt: Number(parsed?.updatedAt) || 0,
    }
  } catch {
    return null
  }
}

export function savePlaybackResume(profileId, assetKey, { elapsedSeconds, progress }, storage) {
  if (!assetKey) return
  const targetStorage = resolveGuestPreviewStorage(storage)
  if (!targetStorage) return
  const sec = Math.floor(Number(elapsedSeconds) || 0)
  if (sec <= 0) return
  try {
    targetStorage.setItem(
      playbackResumeKey(profileId, assetKey),
      JSON.stringify({
        elapsedSeconds: sec,
        progress: Math.max(1, Math.min(100, Math.round(Number(progress) || 1))),
        updatedAt: Date.now(),
      }),
    )
  } catch {
    // Ignore storage quota errors
  }
}

export function clearPlaybackResume(profileId, assetKey, storage) {
  if (!assetKey) return
  const targetStorage = resolveGuestPreviewStorage(storage)
  if (!targetStorage) return
  try {
    targetStorage.removeItem(playbackResumeKey(profileId, assetKey))
  } catch {
    // Ignore storage errors
  }
}

export function clearAllPlaybackResumes(storage) {
  const targetStorage = resolveGuestPreviewStorage(storage)
  if (!targetStorage) return
  try {
    const keys = []
    for (let i = 0; i < targetStorage.length; i += 1) {
      const k = targetStorage.key(i)
      if (k && k.startsWith(PLAYBACK_RESUME_PREFIX)) keys.push(k)
    }
    keys.forEach((k) => targetStorage.removeItem(k))
  } catch {
    // Ignore storage errors
  }
}

export const SUBTITLE_FONT_SIZES = {
  small: { label: 'Small', className: 'text-xs sm:text-sm' },
  medium: { label: 'Medium', className: 'text-sm sm:text-base' },
  large: { label: 'Large', className: 'text-base sm:text-xl' },
}

export const SUBTITLE_COLORS = {
  white: { label: 'White', hex: '#ffffff' },
  yellow: { label: 'Yellow', hex: '#fde047' },
  cyan: { label: 'Cyan', hex: '#67e8f9' },
}

export const SUBTITLE_BACKGROUNDS = {
  translucent: { label: 'Shadow Box', css: 'rgba(0, 0, 0, 0.78)' },
  solid: { label: 'Solid Black', css: '#000000' },
  transparent: { label: 'Clear', css: 'transparent' },
}

export const DEFAULT_SUBTITLE_STYLE = {
  fontSize: 'medium',
  color: 'white',
  background: 'translucent',
}

const SUBTITLE_STYLE_STORAGE_KEY = 'cineflick.subtitleStyle'

export function loadSubtitleStyle(storage = typeof localStorage !== 'undefined' ? localStorage : null) {
  try {
    const raw = storage?.getItem(SUBTITLE_STYLE_STORAGE_KEY)
    if (!raw) return DEFAULT_SUBTITLE_STYLE
    const parsed = JSON.parse(raw)
    return {
      fontSize: SUBTITLE_FONT_SIZES[parsed?.fontSize] ? parsed.fontSize : DEFAULT_SUBTITLE_STYLE.fontSize,
      color: SUBTITLE_COLORS[parsed?.color] ? parsed.color : DEFAULT_SUBTITLE_STYLE.color,
      background: SUBTITLE_BACKGROUNDS[parsed?.background] ? parsed.background : DEFAULT_SUBTITLE_STYLE.background,
    }
  } catch {
    return DEFAULT_SUBTITLE_STYLE
  }
}

export function saveSubtitleStyle(style, storage = typeof localStorage !== 'undefined' ? localStorage : null) {
  try {
    storage?.setItem(SUBTITLE_STYLE_STORAGE_KEY, JSON.stringify(style))
  } catch {
    // ignore storage quota errors
  }
}

export function formatPlayerTime(seconds) {
  const safe = Math.max(0, Math.floor(seconds || 0))
  const hours = Math.floor(safe / 3600)
  const minutes = Math.floor((safe % 3600) / 60)
  const remainingSeconds = safe % 60

  return hours
    ? `${hours}:${String(minutes).padStart(2, '0')}:${String(remainingSeconds).padStart(2, '0')}`
    : `${minutes}:${String(remainingSeconds).padStart(2, '0')}`
}

export function resolveDurationSeconds(duration, explicitDurationSeconds) {
  if (Number.isFinite(explicitDurationSeconds) && explicitDurationSeconds > 0) {
    return Math.round(explicitDurationSeconds)
  }
  return Math.max(parseDurationSeconds(duration || '120 min'), 60)
}

export function parseVttTimeToSeconds(raw) {
  const parts = String(raw || '').trim().replace(',', '.').split(':')
  if (parts.length === 3) {
    return Number(parts[0]) * 3600 + Number(parts[1]) * 60 + Number(parts[2])
  }
  if (parts.length === 2) {
    return Number(parts[0]) * 60 + Number(parts[1])
  }
  return 0
}

export function parseWebVttCues(vttText) {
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

export function findActiveSubtitleCue(cues, elapsedSeconds, offsetSeconds = 0) {
  if (!Array.isArray(cues) || cues.length === 0) return null
  const adjustedTime = Number(elapsedSeconds || 0) - Number(offsetSeconds || 0)
  return cues.find((cue) => adjustedTime >= cue.startSeconds && adjustedTime <= cue.endSeconds) || null
}

/**
 * Returns active Skip Intro, Skip Recap, or Skip Credits CTA only when
 * backend provided valid numeric timestamps for the current playback position.
 */
export function resolveActiveSkipSegment(streamInfo, elapsedSeconds, totalDurationSeconds) {
  if (!streamInfo || typeof elapsedSeconds !== 'number') return null

  const recapStart = Number(streamInfo.recapStartSeconds)
  const recapEnd = Number(streamInfo.recapEndSeconds)
  if (Number.isFinite(recapStart) && Number.isFinite(recapEnd) && recapEnd > recapStart && recapStart >= 0) {
    if (elapsedSeconds >= recapStart && elapsedSeconds < recapEnd) {
      return { type: 'RECAP', label: 'Skip Recap', targetSeconds: recapEnd }
    }
  }

  const introStart = Number(streamInfo.introStartSeconds)
  const introEnd = Number(streamInfo.introEndSeconds)
  if (Number.isFinite(introStart) && Number.isFinite(introEnd) && introEnd > introStart && introStart >= 0) {
    if (elapsedSeconds >= introStart && elapsedSeconds < introEnd) {
      return { type: 'INTRO', label: 'Skip Intro', targetSeconds: introEnd }
    }
  }

  const creditsStart = Number(streamInfo.creditsStartSeconds)
  if (Number.isFinite(creditsStart) && creditsStart > 0 && elapsedSeconds >= creditsStart) {
    const target = Number.isFinite(totalDurationSeconds) && totalDurationSeconds > creditsStart
      ? totalDurationSeconds
      : creditsStart + 15
    return { type: 'CREDITS', label: 'Skip Credits', targetSeconds: target }
  }

  return null
}

export function formatQualityOptionLabel(qualityLabel, qualitiesMeta = [], activeAutoLabel = '') {
  if (qualityLabel === 'Auto') {
    return activeAutoLabel ? `Auto (${activeAutoLabel})` : 'Auto'
  }
  const meta = Array.isArray(qualitiesMeta)
    ? qualitiesMeta.find((item) => item.qualityLabel === qualityLabel)
    : null
  return meta?.displayLabel || qualityLabel
}

export function isAudioTrackPlayable(track) {
  if (!track || typeof track !== 'object') return false
  if (track.available === false) return false
  const status = String(track.status || track.processingStatus || 'READY').toUpperCase()
  return status === 'READY' || status === 'COMPLETED'
}

export function resolvePlayableAudioTracks(streamInfo) {
  const raw = Array.isArray(streamInfo?.audioTracks) ? streamInfo.audioTracks : []
  return raw.filter(isAudioTrackPlayable)
}

export function findMatchingAudioOption(audioTracks = [], selector) {
  if (!Array.isArray(audioTracks) || audioTracks.length === 0 || !selector) return null
  const needle = String(selector).trim().toLowerCase()
  if (!needle) return null
  return audioTracks.find((track) => {
    const code = String(track.languageCode || '').trim().toLowerCase()
    const name = String(track.languageName || '').trim().toLowerCase()
    const label = String(track.trackName || '').trim().toLowerCase()
    return label === needle || name === needle || code === needle
  }) || null
}

export function findMatchingHlsAudioTrackIndex(hlsAudioTracks = [], targetSelector, audioTracksMeta = []) {
  if (!Array.isArray(hlsAudioTracks) || hlsAudioTracks.length === 0 || !targetSelector) return -1
  const needle = String(targetSelector).trim().toLowerCase()
  const metaTrack = findMatchingAudioOption(audioTracksMeta, targetSelector)
  const metaTrackName = String(metaTrack?.trackName || '').trim().toLowerCase()
  const metaLangCode = String(metaTrack?.languageCode || '').trim().toLowerCase()
  const metaLangName = String(metaTrack?.languageName || '').trim().toLowerCase()

  return hlsAudioTracks.findIndex((track) => {
    const tName = String(track?.name || '').trim().toLowerCase()
    const tLang = String(track?.lang || '').trim().toLowerCase()
    if (tName && (tName === needle || (metaTrackName && tName === metaTrackName) || (metaLangName && tName === metaLangName))) {
      return true
    }
    if (tLang && (tLang === needle || (metaLangCode && tLang === metaLangCode))) {
      return true
    }
    return false
  })
}

export function findMatchingNativeAudioTrackIndex(nativeAudioTracks, targetSelector, audioTracksMeta = []) {
  if (!nativeAudioTracks || nativeAudioTracks.length === 0 || !targetSelector) return -1
  const needle = String(targetSelector).trim().toLowerCase()
  const metaTrack = findMatchingAudioOption(audioTracksMeta, targetSelector)
  const metaTrackName = String(metaTrack?.trackName || '').trim().toLowerCase()
  const metaLangCode = String(metaTrack?.languageCode || '').trim().toLowerCase()
  const metaLangName = String(metaTrack?.languageName || '').trim().toLowerCase()

  for (let i = 0; i < nativeAudioTracks.length; i += 1) {
    const track = nativeAudioTracks[i]
    const label = String(track?.label || '').trim().toLowerCase()
    const lang = String(track?.language || '').trim().toLowerCase()
    if (label && (label === needle || (metaTrackName && label === metaTrackName) || (metaLangName && label === metaLangName))) {
      return i
    }
    if (lang && (lang === needle || (metaLangCode && lang === metaLangCode))) {
      return i
    }
  }
  return -1
}

export function resolveAudioLanguageDisplayLabel(audioTracksMeta = [], selectedAudio) {
  const matched = findMatchingAudioOption(audioTracksMeta, selectedAudio)
  if (matched) {
    return matched.languageName || matched.trackName || selectedAudio
  }
  return selectedAudio || 'Original'
}
