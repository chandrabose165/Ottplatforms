function parseClockParts(value) {
  const match = String(value || '').trim().match(/^(\d*):(\d*):(\d*)$/)
  return match ? match.slice(1) : null
}

export function parseDurationSeconds(value) {
  const raw = String(value ?? '').trim().toLowerCase()
  if (!raw) return 0

  const clockParts = parseClockParts(raw)
  if (clockParts) {
    if (clockParts.some((part) => part && !/^\d+$/.test(part))) return 0
    const [hours, minutes, seconds] = clockParts.map((part) => Number(part || 0))
    return hours * 3600 + minutes * 60 + seconds
  }

  const hasUnits = /(?:h|hr|hrs|hour|hours|min|mins|minute|minutes|sec|secs|second|seconds|m|s)\b/i.test(raw)
  if (hasUnits) {
    const hours = Number(raw.match(/(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hour|hours)\b/i)?.[1] || 0)
    const minutes = Number(raw.match(/(\d+(?:\.\d+)?)\s*(?:m|min|mins|minute|minutes)\b/i)?.[1] || 0)
    const seconds = Number(raw.match(/(\d+(?:\.\d+)?)\s*(?:s|sec|secs|second|seconds)\b/i)?.[1] || 0)
    return Math.round(hours * 3600 + minutes * 60 + seconds)
  }

  if (/^\d+(?:\.\d+)?$/.test(raw)) return Math.round(Number(raw) * 60)
  return 0
}

export function splitDurationInput(value) {
  const raw = String(value ?? '').trim()
  if (!raw) return ['', '', '']

  const clockParts = parseClockParts(raw)
  if (clockParts) return clockParts

  const totalSeconds = parseDurationSeconds(raw)
  if (totalSeconds <= 0) return ['', '', '']

  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  return [String(hours), String(minutes).padStart(2, '0'), String(seconds).padStart(2, '0')]
}

export function updateDurationPart(value, index, nextValue) {
  if (![0, 1, 2].includes(index)) throw new RangeError('Duration part index must be 0, 1, or 2.')
  const parts = splitDurationInput(value)
  parts[index] = String(nextValue)
  return parts.join(':')
}

export function formatDurationInput(value) {
  const parts = splitDurationInput(value)
  if (!parts.some(Boolean)) return ''

  const [hours, minutes, seconds] = parts.map((part) => Number(part || 0))
  if (hours * 3600 + minutes * 60 + seconds <= 0) return ''

  return `${hours}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
}

export function isValidDurationInput(value) {
  const parts = splitDurationInput(value)
  if (!parts.some(Boolean) || parts.some((part) => part && !/^\d+$/.test(part))) return false

  const [hours, minutes, seconds] = parts.map((part) => Number(part || 0))
  return minutes < 60 && seconds < 60 && hours * 3600 + minutes * 60 + seconds > 0
}

export function formatDurationFromSeconds(value) {
  const totalSeconds = Math.max(0, Math.floor(Number(value) || 0))
  if (totalSeconds === 0) return '0m'

  const totalMinutes = Math.max(1, Math.floor(totalSeconds / 60))
  const hours = Math.floor(totalMinutes / 60)
  const minutes = totalMinutes % 60
  return [hours ? `${hours}h` : '', minutes ? `${minutes}m` : ''].filter(Boolean).join(' ')
}

export function formatDurationLabel(value) {
  const seconds = parseDurationSeconds(value)
  return seconds > 0 ? formatDurationFromSeconds(seconds) : String(value ?? '')
}

export function formatDurationStorage(value) {
  const totalSeconds = parseDurationSeconds(value)
  if (totalSeconds <= 0) return ''

  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  return [
    hours ? `${hours}h` : '',
    minutes || hours ? `${minutes}m` : '',
    seconds ? `${seconds}s` : '',
  ].filter(Boolean).join(' ')
}
