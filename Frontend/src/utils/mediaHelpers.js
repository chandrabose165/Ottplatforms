export const LANGUAGE_CATALOG = [
  { code: 'te', name: 'Telugu' },
  { code: 'hi', name: 'Hindi' },
  { code: 'en', name: 'English' },
  { code: 'ta', name: 'Tamil' },
  { code: 'kn', name: 'Kannada' },
  { code: 'ml', name: 'Malayalam' },
  { code: 'bn', name: 'Bengali' },
  { code: 'mr', name: 'Marathi' },
  { code: 'pa', name: 'Punjabi' },
  { code: 'es', name: 'Spanish' },
  { code: 'fr', name: 'French' },
  { code: 'de', name: 'German' },
  { code: 'ja', name: 'Japanese' },
  { code: 'ko', name: 'Korean' },
  { code: 'zh', name: 'Chinese' },
  { code: 'ar', name: 'Arabic' },
]

export const ALLOWED_VIDEO_EXTS = ['mp4', 'mkv', 'webm', 'mov', 'avi', 'm4v']
export const ALLOWED_AUDIO_EXTS = ['mp3', 'aac', 'm4a', 'wav', 'flac', 'ogg', 'opus']
export const ALLOWED_SUBTITLE_EXTS = ['srt', 'vtt']

export function formatFileSize(bytes) {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let idx = 0
  let val = bytes
  while (val >= 1024 && idx < units.length - 1) {
    val /= 1024
    idx += 1
  }
  return `${val >= 10 || idx === 0 ? val.toFixed(0) : val.toFixed(1)} ${units[idx]}`
}

export function getExtension(filename) {
  const parts = String(filename || '').split('.')
  return parts.length > 1 ? parts.pop().trim().toLowerCase() : ''
}

export function previewSubtitleFile(text, ext) {
  const clean = String(text || '').replace(/^\uFEFF/, '').replace(/\r\n/g, '\n').replace(/\r/g, '\n').trim()
  if (!clean) {
    return { valid: false, error: 'Subtitle file is empty.', cues: [] }
  }
  const timeRe = /^(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}\s+-->\s+(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}/
  const blocks = clean.split(/\n\s*\n/)
  const cues = []
  for (const block of blocks) {
    const lines = block.split('\n').map((l) => l.trim()).filter(Boolean)
    const timeIdx = lines.findIndex((l) => timeRe.test(l))
    if (timeIdx >= 0) {
      cues.push({
        timing: lines[timeIdx].replace(/,/g, '.'),
        text: lines.slice(timeIdx + 1).join(' '),
      })
    }
  }
  if (cues.length === 0) {
    return { valid: false, error: `No valid ${ext.toUpperCase()} subtitle timestamps found.`, cues: [] }
  }
  return { valid: true, error: null, cues }
}

export function statusBadgeClass(status) {
  switch (String(status || 'READY').toUpperCase()) {
    case 'READY':
      return 'bg-green-500/15 text-green-300 border-green-500/30'
    case 'FAILED':
      return 'bg-red-500/15 text-red-300 border-red-500/30'
    default:
      return 'bg-amber-500/15 text-amber-200 border-amber-500/30'
  }
}
