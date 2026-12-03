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
  const str = String(duration || '120 min')
  const hours = Number(str.match(/(\d+)\s*h/i)?.[1] || 0)
  const minutes = Number(str.match(/(\d+)\s*m(?:in)?/i)?.[1] || 0)
  return Math.max((hours * 60 + minutes) * 60, 60)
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
