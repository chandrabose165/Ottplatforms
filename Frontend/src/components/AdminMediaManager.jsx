import { useEffect, useRef, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import {
  ALLOWED_AUDIO_EXTS,
  ALLOWED_SUBTITLE_EXTS,
  ALLOWED_VIDEO_EXTS,
  LANGUAGE_CATALOG,
  formatFileSize,
  getExtension,
  previewSubtitleFile,
  statusBadgeClass,
} from '../utils/mediaHelpers.js'
import Icon from './Icon.jsx'

const inputClass =
  'h-10 rounded-xl border border-white/10 bg-white/[0.04] px-3 text-xs text-white outline-none placeholder:text-slate-500 focus:border-red-500/60'
const secondaryBtnClass =
  'rounded-lg border border-white/10 px-3 py-1.5 text-[11px] font-semibold text-slate-300 transition hover:border-white/25 hover:bg-white/[0.05] hover:text-white disabled:opacity-50'
const dangerBtnClass =
  'rounded-lg border border-red-500/25 px-3 py-1.5 text-[11px] font-semibold text-red-300 transition hover:border-red-500/50 hover:bg-red-500/10 disabled:opacity-50'

const IN_PROGRESS_STATUSES = new Set(['PENDING', 'UPLOADING', 'UPLOADED', 'ANALYZING', 'PROCESSING', 'TRANSCODING', 'GENERATING_HLS', 'PACKAGING'])

function AdminMediaManager({ mediaId, onMediaUpdated, onClose }) {
  const [assets, setAssets] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [actionBusy, setActionBusy] = useState(false)
  const [videoUploadPct, setVideoUploadPct] = useState(null)

  // Audio upload state
  const [audioLangKey, setAudioLangKey] = useState('hi')
  const [audioCustomCode, setAudioCustomCode] = useState('')
  const [audioCustomName, setAudioCustomName] = useState('')
  const [audioTrackName, setAudioTrackName] = useState('Hindi')
  const [audioDefault, setAudioDefault] = useState(false)
  const [audioReplace, setAudioReplace] = useState(false)
  const [audioUploadPct, setAudioUploadPct] = useState(null)
  const [audioFile, setAudioFile] = useState(null)

  // Subtitle upload state
  const [subLangKey, setSubLangKey] = useState('en')
  const [subCustomCode, setSubCustomCode] = useState('')
  const [subCustomName, setSubCustomName] = useState('')
  const [subDisplayName, setSubDisplayName] = useState('English')
  const [subDefault, setSubDefault] = useState(false)
  const [subFile, setSubFile] = useState(null)
  const [subPreview, setSubPreview] = useState(null)
  const [viewedVtt, setViewedVtt] = useState(null)
  const [editingMeta, setEditingMeta] = useState(false)
  const [metaForm, setMetaForm] = useState({
    title: '', genre: '', year: '', country: '', ageRating: 'UA 13+', kidsFriendly: false, description: '',
    accessTier: 'FREE', purchasePrice: '', rentalPrice: '', rentalHours: '48',
    introStartSeconds: '', introEndSeconds: '', recapStartSeconds: '', recapEndSeconds: '', creditsStartSeconds: '',
  })
  const onMediaUpdatedRef = useRef(onMediaUpdated)
  useEffect(() => {
    onMediaUpdatedRef.current = onMediaUpdated
  }, [onMediaUpdated])

  useEffect(() => {
    let cancelled = false
    cineflickApi.getAdminMediaAssets(mediaId)
      .then((res) => {
        if (cancelled) return
        setAssets(res)
        if (res?.media) onMediaUpdatedRef.current?.(res.media)
      })
      .catch((err) => {
        if (!cancelled) setError(err?.message || 'Unable to load media details')
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => { cancelled = true }
  }, [mediaId])

  const statusUpper = String(assets?.processingStatus || '').toUpperCase()
  const hasProcessingAudio = Array.isArray(assets?.audioTracks)
    && assets.audioTracks.some((t) => IN_PROGRESS_STATUSES.has(String(t.status || '').toUpperCase()))
  const isProcessing = IN_PROGRESS_STATUSES.has(statusUpper) || hasProcessingAudio

  useEffect(() => {
    if (!isProcessing) return undefined
    const timer = setInterval(() => {
      cineflickApi.getAdminMediaAssets(mediaId)
        .then((res) => {
          setAssets(res)
          if (res?.media) onMediaUpdatedRef.current?.(res.media)
        })
        .catch(() => {})
    }, 2000)
    return () => clearInterval(timer)
  }, [isProcessing, mediaId])

  async function refreshAssets() {
    const res = await cineflickApi.getAdminMediaAssets(mediaId)
    setAssets(res)
    if (res?.media) onMediaUpdated?.(res.media)
    return res
  }

  async function handleReplaceVideo(e) {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    const ext = getExtension(file.name)
    if (!ALLOWED_VIDEO_EXTS.includes(ext)) {
      setError(`Unsupported video format '.${ext}'. Supported: ${ALLOWED_VIDEO_EXTS.join(', ')}`)
      return
    }
    setError('')
    setActionBusy(true)
    setVideoUploadPct(0)
    try {
      const fd = new FormData()
      fd.append('file', file)
      const res = await cineflickApi.uploadAdminContentVideo(mediaId, fd, setVideoUploadPct)
      setAssets(res)
      if (res?.media) onMediaUpdated?.(res.media)
    } catch (err) {
      setError(err?.message || 'Video upload failed')
    } finally {
      setActionBusy(false)
      setVideoUploadPct(null)
    }
  }

  async function handleAssetImageOrVideo(uploadFn, file) {
    if (!file) return
    setError('')
    setActionBusy(true)
    try {
      const fd = new FormData()
      fd.append('file', file)
      const res = await uploadFn(mediaId, fd)
      setAssets(res)
      if (res?.media) onMediaUpdated?.(res.media)
    } catch (err) {
      setError(err?.message || 'Upload failed')
    } finally {
      setActionBusy(false)
    }
  }

  function openMetaEditor() {
    const m = assets?.media || {}
    setMetaForm({
      title: m.title || '',
      genre: m.genre || 'Action',
      year: m.year ? String(m.year) : String(new Date().getFullYear()),
      country: m.country || '',
      ageRating: m.ageRating || 'UA 13+',
      kidsFriendly: Boolean(m.kidsFriendly),
      description: m.description || '',
      accessTier: m.accessTier || 'FREE',
      purchasePrice: m.purchasePrice ? String(m.purchasePrice) : '',
      rentalPrice: m.rentalPrice ? String(m.rentalPrice) : '',
      rentalHours: m.rentalHours ? String(m.rentalHours) : '48',
      introStartSeconds: assets?.introStartSeconds != null ? String(assets.introStartSeconds) : '',
      introEndSeconds: assets?.introEndSeconds != null ? String(assets.introEndSeconds) : '',
      recapStartSeconds: assets?.recapStartSeconds != null ? String(assets.recapStartSeconds) : '',
      recapEndSeconds: assets?.recapEndSeconds != null ? String(assets.recapEndSeconds) : '',
      creditsStartSeconds: assets?.creditsStartSeconds != null ? String(assets.creditsStartSeconds) : '',
    })
    setEditingMeta((v) => !v)
  }

  async function saveMetadata(e) {
    e.preventDefault()
    setError('')
    setActionBusy(true)
    const toOptionalSec = (val) => (String(val ?? '').trim() === '' ? -1 : Number(val))
    try {
      const res = await cineflickApi.updateAdminContent(mediaId, {
        ...metaForm,
        year: metaForm.year ? Number(metaForm.year) : undefined,
        purchasePrice: metaForm.purchasePrice ? Number(metaForm.purchasePrice) : 0,
        rentalPrice: metaForm.rentalPrice ? Number(metaForm.rentalPrice) : 0,
        rentalHours: metaForm.rentalHours ? Number(metaForm.rentalHours) : 48,
        introStartSeconds: toOptionalSec(metaForm.introStartSeconds),
        introEndSeconds: toOptionalSec(metaForm.introEndSeconds),
        recapStartSeconds: toOptionalSec(metaForm.recapStartSeconds),
        recapEndSeconds: toOptionalSec(metaForm.recapEndSeconds),
        creditsStartSeconds: toOptionalSec(metaForm.creditsStartSeconds),
      })
      setAssets(res)
      if (res?.media) onMediaUpdated?.(res.media)
      setEditingMeta(false)
    } catch (err) {
      setError(err?.message || 'Failed to save metadata')
    } finally {
      setActionBusy(false)
    }
  }

  async function handleRetry() {
    setError('')
    setActionBusy(true)
    try {
      const res = await cineflickApi.retryAdminProcessing(mediaId)
      setAssets(res)
      if (res?.media) onMediaUpdated?.(res.media)
    } catch (err) {
      setError(err?.message || 'Retry failed')
    } finally {
      setActionBusy(false)
    }
  }

  function selectAudioLang(val) {
    setAudioLangKey(val)
    if (val !== 'custom') {
      const match = LANGUAGE_CATALOG.find((l) => l.code === val)
      if (match) setAudioTrackName(match.name)
    }
  }

  async function handleAddAudio(e) {
    e.preventDefault()
    if (!audioFile) {
      setError('Select a dubbed audio file to upload.')
      return
    }
    const ext = getExtension(audioFile.name)
    if (!ALLOWED_AUDIO_EXTS.includes(ext)) {
      setError(`Unsupported audio format '.${ext}'. Supported: ${ALLOWED_AUDIO_EXTS.join(', ')}`)
      return
    }
    const langEntry = LANGUAGE_CATALOG.find((l) => l.code === audioLangKey)
    const code = (audioLangKey === 'custom' ? audioCustomCode : audioLangKey).trim().toLowerCase()
    const name = (audioLangKey === 'custom' ? audioCustomName : (langEntry?.name || '')).trim()
    if (!code || !name) {
      setError('Enter both language code and language name.')
      return
    }
    setError('')
    setActionBusy(true)
    setAudioUploadPct(0)
    try {
      const fd = new FormData()
      fd.append('file', audioFile)
      fd.append('languageCode', code)
      fd.append('languageName', name)
      fd.append('trackName', audioTrackName.trim() || name)
      fd.append('defaultTrack', String(audioDefault))
      fd.append('replace', String(audioReplace))
      const res = await cineflickApi.addAdminAudioTrack(mediaId, fd, setAudioUploadPct)
      setAssets(res)
      if (res?.media) onMediaUpdated?.(res.media)
      setAudioFile(null)
      setAudioDefault(false)
      setAudioReplace(false)
    } catch (err) {
      setError(err?.message || 'Failed to upload dubbed audio track')
    } finally {
      setActionBusy(false)
      setAudioUploadPct(null)
    }
  }

  async function handleSetDefaultAudio(trackId) {
    setError('')
    setActionBusy(true)
    try {
      const res = await cineflickApi.setAdminDefaultAudio(mediaId, trackId)
      setAssets(res)
    } catch (err) {
      setError(err?.message || 'Unable to set default audio track')
    } finally {
      setActionBusy(false)
    }
  }

  async function handleRemoveAudio(trackId) {
    setError('')
    setActionBusy(true)
    try {
      await cineflickApi.deleteAdminMovieAudioTrack(mediaId, trackId)
      await refreshAssets()
    } catch (err) {
      setError(err?.message || 'Unable to remove audio track')
    } finally {
      setActionBusy(false)
    }
  }

  async function handleReplaceAudioFile(trackId, file) {
    if (!file) return
    const ext = getExtension(file.name)
    if (!ALLOWED_AUDIO_EXTS.includes(ext)) {
      setError(`Unsupported audio format '.${ext}'. Supported: ${ALLOWED_AUDIO_EXTS.join(', ')}`)
      return
    }
    setError('')
    setActionBusy(true)
    setAudioUploadPct(0)
    try {
      const fd = new FormData()
      fd.append('file', file)
      await cineflickApi.replaceAdminMovieAudioTrack(mediaId, trackId, fd, setAudioUploadPct)
      await refreshAssets()
    } catch (err) {
      setError(err?.message || 'Unable to replace audio track')
    } finally {
      setActionBusy(false)
      setAudioUploadPct(null)
    }
  }

  async function handleRetryAudio(trackId) {
    setError('')
    setActionBusy(true)
    try {
      await cineflickApi.retryAdminMovieAudioTrack(mediaId, trackId)
      await refreshAssets()
    } catch (err) {
      setError(err?.message || 'Unable to retry audio track processing')
    } finally {
      setActionBusy(false)
    }
  }

  function selectSubLang(val) {
    setSubLangKey(val)
    if (val !== 'custom') {
      const match = LANGUAGE_CATALOG.find((l) => l.code === val)
      if (match) setSubDisplayName(match.name)
    }
  }

  function handleSubFileChange(e) {
    const file = e.target.files?.[0] || null
    setSubFile(file)
    setSubPreview(null)
    if (!file) return
    const ext = getExtension(file.name)
    if (!ALLOWED_SUBTITLE_EXTS.includes(ext)) {
      setSubPreview({ valid: false, error: `Unsupported format '.${ext}'. Upload .srt or .vtt`, cues: [] })
      return
    }
    const reader = new FileReader()
    reader.onload = () => {
      setSubPreview(previewSubtitleFile(String(reader.result || ''), ext))
    }
    reader.readAsText(file, 'utf-8')
  }

  async function handleAddSubtitle(e) {
    e.preventDefault()
    if (!subFile) {
      setError('Select an .srt or .vtt subtitle file to upload.')
      return
    }
    if (subPreview && !subPreview.valid) {
      setError(subPreview.error || 'Subtitle validation failed.')
      return
    }
    const langEntry = LANGUAGE_CATALOG.find((l) => l.code === subLangKey)
    const code = (subLangKey === 'custom' ? subCustomCode : subLangKey).trim().toLowerCase()
    const name = (subLangKey === 'custom' ? subCustomName : (langEntry?.name || '')).trim()
    if (!code || !name) {
      setError('Enter both subtitle language code and language name.')
      return
    }
    setError('')
    setActionBusy(true)
    try {
      const fd = new FormData()
      fd.append('file', subFile)
      fd.append('languageCode', code)
      fd.append('languageName', name)
      fd.append('displayName', subDisplayName.trim() || name)
      fd.append('defaultTrack', String(subDefault))
      const res = await cineflickApi.addAdminSubtitleTrack(mediaId, fd)
      setAssets(res)
      setSubFile(null)
      setSubPreview(null)
      setSubDefault(false)
    } catch (err) {
      setError(err?.message || 'Failed to upload subtitle track')
    } finally {
      setActionBusy(false)
    }
  }

  async function handleSetDefaultSubtitle(subId) {
    setError('')
    setActionBusy(true)
    try {
      const res = await cineflickApi.setAdminDefaultSubtitle(mediaId, subId)
      setAssets(res)
    } catch (err) {
      setError(err?.message || 'Unable to set default subtitle')
    } finally {
      setActionBusy(false)
    }
  }

  async function handleRemoveSubtitle(subId) {
    setError('')
    setActionBusy(true)
    try {
      const res = await cineflickApi.removeAdminSubtitleTrack(mediaId, subId)
      setAssets(res)
    } catch (err) {
      setError(err?.message || 'Unable to remove subtitle track')
    } finally {
      setActionBusy(false)
    }
  }

  async function handlePreviewStoredSubtitle(sub) {
    setError('')
    try {
      const text = await cineflickApi.getSubtitleVttText(sub.subtitleUrl)
      setViewedVtt({ title: `${sub.displayName} (${sub.languageCode})`, text })
    } catch (err) {
      setError(err?.message || 'Unable to load subtitle preview')
    }
  }

  if (loading) {
    return (
      <div className="mb-5 rounded-xl border border-white/10 bg-white/[0.03] p-5 text-xs text-slate-400">
        Loading movie media metadata...
      </div>
    )
  }

  return (
    <div className="mb-5 space-y-5 rounded-xl border border-white/10 bg-[#121218] p-4 sm:p-5">
      {/* Header & Source Video Metadata */}
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-white/[0.07] pb-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h4 className="text-sm font-bold text-white">{assets?.media?.title}</h4>
            <span className={`rounded-full border px-2.5 py-0.5 text-[10px] font-bold ${statusBadgeClass(assets?.processingStatus)}`}>
              {assets?.processingStatus || 'READY'}
              {isProcessing && assets?.processingProgress > 0 ? ` · ${assets.processingProgress}%` : ''}
            </span>
          </div>
          <p className="mt-1 text-[11px] text-slate-400">
            Original language: <strong className="text-slate-200">{assets?.originalLanguage || assets?.media?.languages?.[0] || 'N/A'}</strong>
            {' · '}Resolution: <strong className="text-slate-200">{assets?.originalResolution || 'Seeded / Not uploaded'}</strong>
            {assets?.durationSeconds ? <> · Duration: <strong className="text-slate-200">{Math.floor(assets.durationSeconds / 60)}m {assets.durationSeconds % 60}s</strong></> : null}
            {assets?.videoCodec ? <> · Codec: <strong className="text-slate-200">{assets.videoCodec} / {assets.audioCodec}</strong></> : null}
            {assets?.frameRate ? <> · {assets.frameRate} fps</> : null}
            {assets?.sourceFileSize ? <> · {formatFileSize(assets.sourceFileSize)}</> : null}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            className={secondaryBtnClass}
            disabled={actionBusy}
            onClick={openMetaEditor}
            type="button"
          >
            {editingMeta ? 'Cancel Edit' : 'Edit Details'}
          </button>
          <label className={`${secondaryBtnClass} cursor-pointer`}>
            Poster
            <input
              accept="image/png,image/jpeg,image/webp"
              className="hidden"
              disabled={actionBusy}
              onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ''; handleAssetImageOrVideo(cineflickApi.uploadAdminContentPoster, f) }}
              type="file"
            />
          </label>
          <label className={`${secondaryBtnClass} cursor-pointer`}>
            Backdrop
            <input
              accept="image/png,image/jpeg,image/webp"
              className="hidden"
              disabled={actionBusy}
              onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ''; handleAssetImageOrVideo(cineflickApi.uploadAdminContentBackdrop, f) }}
              type="file"
            />
          </label>
          <label className={`${secondaryBtnClass} cursor-pointer`}>
            Trailer
            <input
              accept={ALLOWED_VIDEO_EXTS.map((e) => `.${e}`).join(',')}
              className="hidden"
              disabled={actionBusy}
              onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ''; handleAssetImageOrVideo(cineflickApi.uploadAdminContentTrailer, f) }}
              type="file"
            />
          </label>
          <label className={`${secondaryBtnClass} cursor-pointer`}>
            {assets?.originalFilename ? 'Replace Video' : 'Upload Movie Video'}
            <input
              accept={ALLOWED_VIDEO_EXTS.map((e) => `.${e}`).join(',')}
              className="hidden"
              disabled={actionBusy}
              onChange={handleReplaceVideo}
              type="file"
            />
          </label>
          {(statusUpper === 'FAILED' || assets?.originalFilename) && (
            <button
              className={secondaryBtnClass}
              disabled={actionBusy || isProcessing}
              onClick={handleRetry}
              type="button"
            >
              Retry Processing
            </button>
          )}
          <button
            className={secondaryBtnClass}
            onClick={refreshAssets}
            type="button"
          >
            Refresh
          </button>
          <button
            aria-label="Close media details"
            className="grid h-8 w-8 place-items-center rounded-lg border border-white/10 text-slate-400 hover:text-white"
            onClick={onClose}
            type="button"
          >
            <Icon name="close" className="h-3.5 w-3.5" />
          </button>
        </div>
      </div>

      {videoUploadPct !== null && (
        <div className="space-y-1">
          <div className="flex justify-between text-[11px] text-slate-300">
            <span>Uploading movie file...</span>
            <span>{videoUploadPct}%</span>
          </div>
          <div className="h-1.5 overflow-hidden rounded-full bg-white/10">
            <div className="h-full bg-red-500 transition-all" style={{ width: `${videoUploadPct}%` }} />
          </div>
        </div>
      )}

      {isProcessing && (
        <div className="space-y-1.5 rounded-lg border border-amber-500/20 bg-amber-500/5 p-3">
          <div className="flex justify-between text-[11px] text-amber-200">
            <span>FFmpeg pipeline running: {assets?.processingStatus}</span>
            <span>{assets?.processingProgress || 0}%</span>
          </div>
          <div className="h-1.5 overflow-hidden rounded-full bg-white/10">
            <div className="h-full bg-amber-400 transition-all" style={{ width: `${assets?.processingProgress || 10}%` }} />
          </div>
        </div>
      )}

      {editingMeta && (
        <form className="grid gap-2.5 rounded-xl border border-white/10 bg-white/[0.02] p-3 sm:grid-cols-3" onSubmit={saveMetadata}>
          <input className={inputClass} onChange={(e) => setMetaForm((p) => ({ ...p, title: e.target.value }))} placeholder="Title" required value={metaForm.title} />
          <input className={inputClass} onChange={(e) => setMetaForm((p) => ({ ...p, genre: e.target.value }))} placeholder="Genre" value={metaForm.genre} />
          <input className={inputClass} onChange={(e) => setMetaForm((p) => ({ ...p, year: e.target.value }))} placeholder="Year" type="number" value={metaForm.year} />
          <input className={inputClass} onChange={(e) => setMetaForm((p) => ({ ...p, country: e.target.value }))} placeholder="Country" value={metaForm.country} />
          <select className={`${inputClass} bg-[#18181f]`} onChange={(e) => setMetaForm((p) => ({ ...p, ageRating: e.target.value }))} value={metaForm.ageRating}>
            {['U', 'UA 7+', 'UA 13+', 'UA 16+', 'A'].map((r) => <option key={r} value={r}>{r}</option>)}
          </select>
          <label className="flex items-center gap-2 text-[11px] text-slate-300">
            <input checked={metaForm.kidsFriendly} onChange={(e) => setMetaForm((p) => ({ ...p, kidsFriendly: e.target.checked }))} type="checkbox" />
            Kids-Friendly
          </label>
          <select className={`${inputClass} bg-[#18181f]`} onChange={(e) => setMetaForm((p) => ({ ...p, accessTier: e.target.value }))} value={metaForm.accessTier}>
            <option value="FREE">Unsubscription (Free — Every user)</option>
            <option value="PREMIUM">Subscription (Paid — Subscribers only)</option>
          </select>
          <input className={inputClass} min="0" onChange={(e) => setMetaForm((p) => ({ ...p, purchasePrice: e.target.value }))} placeholder="Buy Price INR (optional)" type="number" value={metaForm.purchasePrice} />
          <input className={inputClass} min="0" onChange={(e) => setMetaForm((p) => ({ ...p, rentalPrice: e.target.value }))} placeholder="Rent Price INR (optional)" type="number" value={metaForm.rentalPrice} />
          <input className={inputClass} min="1" onChange={(e) => setMetaForm((p) => ({ ...p, rentalHours: e.target.value }))} placeholder="Rental Hours (48)" type="number" value={metaForm.rentalHours} />
          <input className={inputClass} min="0" onChange={(e) => setMetaForm((p) => ({ ...p, introStartSeconds: e.target.value }))} placeholder="Intro Start (sec, optional)" type="number" value={metaForm.introStartSeconds} />
          <input className={inputClass} min="0" onChange={(e) => setMetaForm((p) => ({ ...p, introEndSeconds: e.target.value }))} placeholder="Intro End (sec, optional)" type="number" value={metaForm.introEndSeconds} />
          <input className={inputClass} min="0" onChange={(e) => setMetaForm((p) => ({ ...p, recapStartSeconds: e.target.value }))} placeholder="Recap Start (sec, optional)" type="number" value={metaForm.recapStartSeconds} />
          <input className={inputClass} min="0" onChange={(e) => setMetaForm((p) => ({ ...p, recapEndSeconds: e.target.value }))} placeholder="Recap End (sec, optional)" type="number" value={metaForm.recapEndSeconds} />
          <input className={inputClass} min="0" onChange={(e) => setMetaForm((p) => ({ ...p, creditsStartSeconds: e.target.value }))} placeholder="Credits Start (sec, optional)" type="number" value={metaForm.creditsStartSeconds} />
          <textarea className="min-h-16 rounded-xl border border-white/10 bg-white/[0.04] px-3 py-2 text-xs text-white outline-none sm:col-span-3" onChange={(e) => setMetaForm((p) => ({ ...p, description: e.target.value }))} placeholder="Description" value={metaForm.description} />
          <div className="flex justify-end gap-2 sm:col-span-3">
            <button className={secondaryBtnClass} onClick={() => setEditingMeta(false)} type="button">Cancel</button>
            <button className="rounded-lg bg-red-600 px-3 py-1.5 text-[11px] font-bold text-white hover:bg-red-500" disabled={actionBusy} type="submit">Save Details</button>
          </div>
        </form>
      )}

      {assets?.processingError && (
        <div className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-xs text-red-200">
          <strong>Processing Error:</strong> {assets.processingError}
        </div>
      )}

      {error && (
        <div className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-xs text-red-200">
          {error}
        </div>
      )}

      {/* Generated Video Qualities */}
      <div>
        <h5 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-400">
          Generated Streaming Qualities (HLS · Auto-scaled without upscaling)
        </h5>
        {assets?.qualities?.length > 0 ? (
          <div className="flex flex-wrap gap-2">
            {assets.qualities.map((q) => (
              <div
                className="rounded-lg border border-white/10 bg-white/[0.03] px-3 py-2 text-[11px]"
                key={q.id}
              >
                <span className="font-bold text-white">{q.displayLabel}</span>
                <span className="ml-2 text-slate-400">{q.width}x{q.height}</span>
                <span className="ml-2 text-slate-500">{q.bitrateKbps} kbps</span>
                <span className={`ml-2 rounded px-1.5 py-0.5 text-[9px] font-bold ${statusBadgeClass(q.status)}`}>
                  {q.status}
                </span>
              </div>
            ))}
          </div>
        ) : (
          <p className="text-[11px] text-slate-500">
            No transcoded HLS qualities generated yet. Upload a source video file to automatically generate supported qualities.
          </p>
        )}
      </div>

      {/* Audio Tracks */}
      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-xl border border-white/[0.07] bg-white/[0.02] p-4">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
            <h5 className="text-xs font-bold uppercase tracking-wider text-slate-300">
              Add Audio Languages ({assets?.audioTracks?.length || 0})
            </h5>
            {assets?.audioTracks?.length > 0 && (
              <span className="text-[10px] text-slate-400">
                Ready: {assets.audioTracks.filter((t) => String(t.status || '').toUpperCase() === 'READY').length}
                {assets.audioTracks.some((t) => IN_PROGRESS_STATUSES.has(String(t.status || '').toUpperCase()))
                  ? ` · Processing: ${assets.audioTracks.filter((t) => IN_PROGRESS_STATUSES.has(String(t.status || '').toUpperCase())).length}`
                  : ''}
                {assets.audioTracks.some((t) => String(t.status || '').toUpperCase() === 'FAILED')
                  ? ` · Failed: ${assets.audioTracks.filter((t) => String(t.status || '').toUpperCase() === 'FAILED').length}`
                  : ''}
              </span>
            )}
          </div>
          {assets?.audioTracks?.length > 0 ? (
            <ul className="mb-4 space-y-2">
              {assets.audioTracks.map((track) => (
                <li
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-white/[0.07] bg-white/[0.03] px-3 py-2 text-[11px]"
                  key={track.id}
                >
                  <div className="min-w-0">
                    <p className="font-semibold text-white">
                      {track.trackName}
                      {track.originalTrack && (
                        <span className="ml-1.5 rounded bg-blue-500/20 px-1.5 py-0.5 text-[9px] text-blue-300">Original</span>
                      )}
                      {track.defaultTrack && (
                        <span className="ml-1.5 rounded bg-green-500/20 px-1.5 py-0.5 text-[9px] text-green-300">Default</span>
                      )}
                      <span className={`ml-1.5 rounded border px-1.5 py-0.5 text-[9px] font-bold ${statusBadgeClass(track.status)}`}>
                        {track.status}
                      </span>
                    </p>
                    <p className="text-[10px] text-slate-400">
                      {track.languageName} ({track.languageCode}) · {track.codec} {track.channels}
                    </p>
                    {track.errorMessage && (
                      <p className="mt-0.5 text-[10px] text-red-300">{track.errorMessage}</p>
                    )}
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    {!track.defaultTrack && String(track.status || '').toUpperCase() === 'READY' && (
                      <button
                        className={secondaryBtnClass}
                        disabled={actionBusy}
                        onClick={() => handleSetDefaultAudio(track.id)}
                        type="button"
                      >
                        Set Default
                      </button>
                    )}
                    <label className={`${secondaryBtnClass} cursor-pointer`}>
                      Replace
                      <input
                        accept={ALLOWED_AUDIO_EXTS.map((e) => `.${e}`).join(',')}
                        aria-label={`Replace ${track.languageName} audio file`}
                        className="hidden"
                        disabled={actionBusy}
                        onChange={(e) => {
                          const f = e.target.files?.[0]
                          e.target.value = ''
                          handleReplaceAudioFile(track.id, f)
                        }}
                        type="file"
                      />
                    </label>
                    {String(track.status || '').toUpperCase() === 'FAILED' && (
                      <button
                        className={secondaryBtnClass}
                        disabled={actionBusy}
                        onClick={() => handleRetryAudio(track.id)}
                        type="button"
                      >
                        Retry
                      </button>
                    )}
                    <button
                      className={dangerBtnClass}
                      disabled={actionBusy}
                      onClick={() => handleRemoveAudio(track.id)}
                      type="button"
                    >
                      Remove
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          ) : (
            <p className="mb-4 text-[11px] text-slate-500">No separate audio tracks stored yet.</p>
          )}

          <form className="space-y-2.5 border-t border-white/[0.06] pt-3" onSubmit={handleAddAudio}>
            <p className="text-[11px] font-semibold text-slate-300">Add Dubbed Audio Track</p>
            <div className="grid gap-2 sm:grid-cols-2">
              <select
                aria-label="Audio language"
                className={inputClass}
                onChange={(e) => selectAudioLang(e.target.value)}
                value={audioLangKey}
              >
                {LANGUAGE_CATALOG.map((l) => (
                  <option className="bg-slate-900" key={l.code} value={l.code}>
                    {l.name} ({l.code})
                  </option>
                ))}
                <option className="bg-slate-900" value="custom">Other / Custom Language...</option>
              </select>
              <input
                aria-label="Audio track display name"
                className={inputClass}
                onChange={(e) => setAudioTrackName(e.target.value)}
                placeholder="Track name (e.g. Hindi Dubbed)"
                value={audioTrackName}
              />
            </div>
            {audioLangKey === 'custom' && (
              <div className="grid gap-2 sm:grid-cols-2">
                <input
                  className={inputClass}
                  onChange={(e) => setAudioCustomCode(e.target.value)}
                  placeholder="Language code (e.g. it)"
                  required
                  value={audioCustomCode}
                />
                <input
                  className={inputClass}
                  onChange={(e) => setAudioCustomName(e.target.value)}
                  placeholder="Language name (e.g. Italian)"
                  required
                  value={audioCustomName}
                />
              </div>
            )}
            <div className="flex flex-wrap items-center justify-between gap-2">
              <input
                accept={ALLOWED_AUDIO_EXTS.map((e) => `.${e}`).join(',')}
                aria-label="Upload dubbed audio file"
                className="max-w-[230px] text-[11px] text-slate-300 file:mr-2 file:rounded-lg file:border-0 file:bg-white/10 file:px-2.5 file:py-1 file:text-[11px] file:font-semibold file:text-white"
                onChange={(e) => setAudioFile(e.target.files?.[0] || null)}
                type="file"
              />
              <label className="flex items-center gap-1.5 text-[11px] text-slate-300">
                <input
                  checked={audioDefault}
                  onChange={(e) => setAudioDefault(e.target.checked)}
                  type="checkbox"
                />
                Default
              </label>
              <label className="flex items-center gap-1.5 text-[11px] text-slate-300">
                <input
                  checked={audioReplace}
                  onChange={(e) => setAudioReplace(e.target.checked)}
                  type="checkbox"
                />
                Replace existing
              </label>
              <button
                className="rounded-lg bg-red-600 px-3 py-1.5 text-[11px] font-bold text-white hover:bg-red-500 disabled:opacity-50"
                disabled={actionBusy}
                type="submit"
              >
                {audioUploadPct !== null ? `Uploading ${audioUploadPct}%` : 'Upload Audio'}
              </button>
            </div>
          </form>
        </div>

        {/* Subtitle Tracks */}
        <div className="rounded-xl border border-white/[0.07] bg-white/[0.02] p-4">
          <h5 className="mb-3 text-xs font-bold uppercase tracking-wider text-slate-300">
            Subtitles ({assets?.subtitleTracks?.length || 0})
          </h5>
          {assets?.subtitleTracks?.length > 0 ? (
            <ul className="mb-4 space-y-2">
              {assets.subtitleTracks.map((sub) => (
                <li
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-white/[0.07] bg-white/[0.03] px-3 py-2 text-[11px]"
                  key={sub.id}
                >
                  <div>
                    <p className="font-semibold text-white">
                      {sub.displayName}
                      {sub.defaultTrack && (
                        <span className="ml-1.5 rounded bg-green-500/20 px-1.5 py-0.5 text-[9px] text-green-300">Default</span>
                      )}
                    </p>
                    <p className="text-[10px] text-slate-400">
                      {sub.languageName} ({sub.languageCode}) · Source: {sub.subtitleFormat?.toUpperCase()} → VTT
                    </p>
                  </div>
                  <div className="flex gap-1.5">
                    <button
                      className={secondaryBtnClass}
                      onClick={() => handlePreviewStoredSubtitle(sub)}
                      type="button"
                    >
                      Preview
                    </button>
                    {!sub.defaultTrack && (
                      <button
                        className={secondaryBtnClass}
                        disabled={actionBusy}
                        onClick={() => handleSetDefaultSubtitle(sub.id)}
                        type="button"
                      >
                        Set Default
                      </button>
                    )}
                    <button
                      className={dangerBtnClass}
                      disabled={actionBusy}
                      onClick={() => handleRemoveSubtitle(sub.id)}
                      type="button"
                    >
                      Remove
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          ) : (
            <p className="mb-4 text-[11px] text-slate-500">No subtitle files uploaded yet.</p>
          )}

          {viewedVtt && (
            <div className="mb-3 rounded-lg border border-white/10 bg-black/40 p-3">
              <div className="mb-1 flex items-center justify-between">
                <span className="text-[11px] font-bold text-slate-200">{viewedVtt.title} (WebVTT)</span>
                <button className="text-[10px] text-slate-400 hover:text-white" onClick={() => setViewedVtt(null)} type="button">
                  Close
                </button>
              </div>
              <pre className="max-h-28 overflow-auto whitespace-pre-wrap text-[10px] text-slate-400">{viewedVtt.text}</pre>
            </div>
          )}

          <form className="space-y-2.5 border-t border-white/[0.06] pt-3" onSubmit={handleAddSubtitle}>
            <p className="text-[11px] font-semibold text-slate-300">Upload Subtitle (.srt or .vtt)</p>
            <div className="grid gap-2 sm:grid-cols-2">
              <select
                aria-label="Subtitle language"
                className={inputClass}
                onChange={(e) => selectSubLang(e.target.value)}
                value={subLangKey}
              >
                {LANGUAGE_CATALOG.map((l) => (
                  <option className="bg-slate-900" key={l.code} value={l.code}>
                    {l.name} ({l.code})
                  </option>
                ))}
                <option className="bg-slate-900" value="custom">Other / Custom Language...</option>
              </select>
              <input
                aria-label="Subtitle display name"
                className={inputClass}
                onChange={(e) => setSubDisplayName(e.target.value)}
                placeholder="Display name (e.g. Telugu)"
                value={subDisplayName}
              />
            </div>
            {subLangKey === 'custom' && (
              <div className="grid gap-2 sm:grid-cols-2">
                <input
                  className={inputClass}
                  onChange={(e) => setSubCustomCode(e.target.value)}
                  placeholder="Language code (e.g. pt)"
                  required
                  value={subCustomCode}
                />
                <input
                  className={inputClass}
                  onChange={(e) => setSubCustomName(e.target.value)}
                  placeholder="Language name (e.g. Portuguese)"
                  required
                  value={subCustomName}
                />
              </div>
            )}
            <div className="flex flex-wrap items-center justify-between gap-2">
              <input
                accept=".srt,.vtt"
                aria-label="Upload subtitle file"
                className="max-w-[230px] text-[11px] text-slate-300 file:mr-2 file:rounded-lg file:border-0 file:bg-white/10 file:px-2.5 file:py-1 file:text-[11px] file:font-semibold file:text-white"
                onChange={handleSubFileChange}
                type="file"
              />
              <label className="flex items-center gap-1.5 text-[11px] text-slate-300">
                <input
                  checked={subDefault}
                  onChange={(e) => setSubDefault(e.target.checked)}
                  type="checkbox"
                />
                Default
              </label>
              <button
                className="rounded-lg bg-red-600 px-3 py-1.5 text-[11px] font-bold text-white hover:bg-red-500 disabled:opacity-50"
                disabled={actionBusy || (subPreview && !subPreview.valid)}
                type="submit"
              >
                Upload Subtitle
              </button>
            </div>
            {subPreview && (
              <div className={`rounded-lg border p-2.5 text-[10px] ${subPreview.valid ? 'border-green-500/30 bg-green-500/10 text-green-200' : 'border-red-500/30 bg-red-500/10 text-red-200'}`}>
                {subPreview.valid ? (
                  <>
                    <p className="font-semibold">Validated {subPreview.cues.length} subtitle cues (preview before save):</p>
                    <ul className="mt-1 space-y-0.5 text-slate-200">
                      {subPreview.cues.slice(0, 3).map((cue, idx) => (
                        <li className="truncate" key={idx}>[{cue.timing}] {cue.text}</li>
                      ))}
                    </ul>
                  </>
                ) : (
                  <p>{subPreview.error}</p>
                )}
              </div>
            )}
          </form>
        </div>
      </div>
    </div>
  )
}

export default AdminMediaManager
