import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'

const inputCls =
  'h-9 rounded-xl border border-white/10 bg-white/[0.04] px-3 text-xs text-white outline-none placeholder:text-slate-500 focus:border-red-500/60'
const selectCls =
  'h-9 rounded-xl border border-white/10 bg-[#18181f] px-3 text-xs text-white outline-none focus:border-red-500/60'

export function AdminSeriesSeasonsManager({ series, onClose }) {
  const [seasons, setSeasons] = useState([])
  const [seasonTitle, setSeasonTitle] = useState('')
  const [seasonNum, setSeasonNum] = useState('')
  const [activeSeasonId, setActiveSeasonId] = useState(null)
  const [epForm, setEpForm] = useState({ title: '', episodeNumber: '', description: '', originalLanguage: 'English' })
  const [epVideo, setEpVideo] = useState(null)
  const [epThumb, setEpThumb] = useState(null)
  const [epProgress, setEpProgress] = useState(null)
  const [activeEpTracksId, setActiveEpTracksId] = useState(null)
  const [epTrackLangCode, setEpTrackLangCode] = useState('hi')
  const [epTrackName, setEpTrackName] = useState('Hindi')
  const [epSkipForm, setEpSkipForm] = useState({
    introStartSeconds: '', introEndSeconds: '', recapStartSeconds: '', recapEndSeconds: '', creditsStartSeconds: '',
  })
  const [statusMsg, setStatusMsg] = useState('')

  useEffect(() => {
    let cancelled = false
    cineflickApi.getAdminSeasons(series.id)
      .then((res) => {
        if (cancelled || !Array.isArray(res)) return
        setSeasons(res)
        if (res[0]) setActiveSeasonId((curr) => curr || res[0].id)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [series.id])

  async function reloadSeasons() {
    const res = await cineflickApi.getAdminSeasons(series.id)
    if (Array.isArray(res)) setSeasons(res)
  }

  async function handleCreateSeason(e) {
    e.preventDefault()
    if (!seasonTitle.trim()) return
    setStatusMsg('')
    try {
      const created = await cineflickApi.createAdminSeason(series.id, {
        title: seasonTitle.trim(),
        seasonNumber: seasonNum ? Number(seasonNum) : undefined,
        published: true,
      })
      setSeasonTitle('')
      setSeasonNum('')
      await reloadSeasons()
      if (created?.id) setActiveSeasonId(created.id)
    } catch (err) {
      setStatusMsg(err?.message || 'Failed to add season')
    }
  }

  async function handleCreateEpisode(e) {
    e.preventDefault()
    if (!activeSeasonId || !epForm.title.trim()) return
    setStatusMsg('')
    try {
      setEpProgress(0)
      const fd = new FormData()
      fd.append('title', epForm.title.trim())
      if (epForm.episodeNumber) fd.append('episodeNumber', epForm.episodeNumber)
      if (epForm.description) fd.append('description', epForm.description.trim())
      fd.append('originalLanguage', epForm.originalLanguage)
      fd.append('published', 'true')
      if (epThumb) fd.append('thumbnailFile', epThumb)
      if (epVideo) fd.append('videoFile', epVideo)

      await cineflickApi.createAdminEpisode(activeSeasonId, fd, setEpProgress)
      setEpForm({ title: '', episodeNumber: '', description: '', originalLanguage: 'English' })
      setEpVideo(null)
      setEpThumb(null)
      await reloadSeasons()
    } catch (err) {
      setStatusMsg(err?.message || 'Failed to create episode')
    } finally {
      setEpProgress(null)
    }
  }

  const activeSeason = seasons.find((s) => s.id === activeSeasonId)

  return (
    <div className="mt-5 rounded-2xl border border-blue-500/30 bg-white/[0.02] p-4">
      <div className="mb-3 flex items-center justify-between">
        <div>
          <p className="text-[10px] font-bold uppercase tracking-wider text-blue-400">Series Structure Manager</p>
          <h4 className="text-sm font-bold text-white">{series.title} · Seasons &amp; Episodes</h4>
        </div>
        <button className="rounded-lg border border-white/10 px-3 py-1 text-[11px] text-slate-300 hover:text-white" onClick={onClose} type="button">
          Close
        </button>
      </div>

      {statusMsg && <p className="mb-3 text-xs text-red-300">{statusMsg}</p>}

      <form className="mb-4 flex flex-wrap gap-2" onSubmit={handleCreateSeason}>
        <input className={inputCls} onChange={(e) => setSeasonNum(e.target.value)} placeholder="Season #" type="number" value={seasonNum} />
        <input className={`${inputCls} min-w-[200px] flex-1`} onChange={(e) => setSeasonTitle(e.target.value)} placeholder="Season title (e.g. Season 1)" required value={seasonTitle} />
        <button className="rounded-lg bg-blue-500 px-3 py-1.5 text-[11px] font-bold text-white hover:bg-blue-400" type="submit">
          + Add Season
        </button>
      </form>

      <div className="mb-3 flex flex-wrap gap-2">
        {seasons.map((s) => (
          <div className="flex items-center gap-1" key={s.id}>
            <button
              className={`rounded-lg border px-3 py-1 text-[11px] font-semibold ${activeSeasonId === s.id ? 'border-blue-500 bg-blue-500/20 text-white' : 'border-white/10 text-slate-400'}`}
              onClick={() => setActiveSeasonId(s.id)}
              type="button"
            >
              S{s.seasonNumber}: {s.title} ({s.episodes?.length || 0})
            </button>
            <button
              className="text-[10px] text-red-400 hover:text-red-300"
              onClick={async () => { await cineflickApi.deleteAdminSeason(s.id); reloadSeasons() }}
              type="button"
            >
              ×
            </button>
          </div>
        ))}
      </div>

      {activeSeason && (
        <div className="space-y-3 border-t border-white/10 pt-3">
          <form className="grid gap-2 sm:grid-cols-2" onSubmit={handleCreateEpisode}>
            <input className={inputCls} onChange={(e) => setEpForm((p) => ({ ...p, episodeNumber: e.target.value }))} placeholder="Episode #" type="number" value={epForm.episodeNumber} />
            <input className={inputCls} onChange={(e) => setEpForm((p) => ({ ...p, title: e.target.value }))} placeholder="Episode title" required value={epForm.title} />
            <input className={`${inputCls} sm:col-span-2`} onChange={(e) => setEpForm((p) => ({ ...p, description: e.target.value }))} placeholder="Episode description" value={epForm.description} />
            <label className="text-[10px] text-slate-400">
              Thumbnail (optional)
              <input accept="image/*" className="mt-1 block text-[11px] text-slate-300" onChange={(e) => setEpThumb(e.target.files?.[0] || null)} type="file" />
            </label>
            <label className="text-[10px] text-slate-400">
              Episode Video (FFmpeg HLS)
              <input accept="video/*" className="mt-1 block text-[11px] text-slate-300" onChange={(e) => setEpVideo(e.target.files?.[0] || null)} type="file" />
            </label>
            <div className="flex items-center justify-end gap-2 sm:col-span-2">
              <button className="rounded-lg bg-red-600 px-3 py-1.5 text-[11px] font-bold text-white hover:bg-red-500" disabled={epProgress !== null} type="submit">
                {epProgress !== null ? `Uploading ${epProgress}%` : `+ Add Episode to S${activeSeason.seasonNumber}`}
              </button>
            </div>
          </form>

          <div className="space-y-1.5">
            {(activeSeason.episodes || []).map((ep) => (
              <div className="rounded-xl border border-white/[0.06] bg-white/[0.03] px-3 py-2 text-xs" key={ep.id}>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="font-bold text-white">E{ep.episodeNumber}. {ep.title}</span>
                    <span className="ml-2 text-[10px] text-slate-400">
                      {ep.duration} · {ep.processingStatus} ({ep.processingProgress}%) · Audio: {ep.audioTracks?.length || 0} · Subs: {ep.subtitleTracks?.length || 0}
                    </span>
                  </div>
                  <div className="flex gap-2">
                    <button
                      className="text-[11px] text-blue-300 hover:text-blue-200"
                      onClick={() => {
                        setActiveEpTracksId((cur) => {
                          if (cur === ep.id) return null
                          setEpSkipForm({
                            introStartSeconds: ep.introStartSeconds != null ? String(ep.introStartSeconds) : '',
                            introEndSeconds: ep.introEndSeconds != null ? String(ep.introEndSeconds) : '',
                            recapStartSeconds: ep.recapStartSeconds != null ? String(ep.recapStartSeconds) : '',
                            recapEndSeconds: ep.recapEndSeconds != null ? String(ep.recapEndSeconds) : '',
                            creditsStartSeconds: ep.creditsStartSeconds != null ? String(ep.creditsStartSeconds) : '',
                          })
                          return ep.id
                        })
                      }}
                      type="button"
                    >
                      Tracks
                    </button>
                    <button
                      className="text-[11px] text-slate-300 hover:text-white"
                      onClick={async () => { await cineflickApi.toggleAdminEpisodePublish(ep.id); reloadSeasons() }}
                      type="button"
                    >
                      {ep.published ? 'Unpublish' : 'Publish'}
                    </button>
                    <button
                      className="text-[11px] text-red-400 hover:text-red-300"
                      onClick={async () => { await cineflickApi.deleteAdminEpisode(ep.id); reloadSeasons() }}
                      type="button"
                    >
                      Delete
                    </button>
                  </div>
                </div>
                {activeEpTracksId === ep.id && (
                  <div className="mt-2 flex flex-wrap items-center gap-2 border-t border-white/10 pt-2 text-[11px]">
                    <input
                      className={`${inputCls} w-20`}
                      onChange={(e) => setEpTrackLangCode(e.target.value)}
                      placeholder="Code (hi)"
                      value={epTrackLangCode}
                    />
                    <input
                      className={`${inputCls} w-32`}
                      onChange={(e) => setEpTrackName(e.target.value)}
                      placeholder="Language (Hindi)"
                      value={epTrackName}
                    />
                    <label className="cursor-pointer rounded-lg border border-white/15 px-2.5 py-1 text-slate-200 hover:border-white/30">
                      + Audio
                      <input
                        accept="audio/*"
                        className="hidden"
                        onChange={async (e) => {
                          const f = e.target.files?.[0]
                          e.target.value = ''
                          if (!f) return
                          const fd = new FormData()
                          fd.append('file', f)
                          fd.append('languageCode', epTrackLangCode.trim() || 'en')
                          fd.append('languageName', epTrackName.trim() || 'English')
                          fd.append('trackName', epTrackName.trim() || 'English')
                          await cineflickApi.addAdminEpisodeAudio(ep.id, fd)
                          await reloadSeasons()
                        }}
                        type="file"
                      />
                    </label>
                    <label className="cursor-pointer rounded-lg border border-white/15 px-2.5 py-1 text-slate-200 hover:border-white/30">
                      + Subtitle (.srt/.vtt)
                      <input
                        accept=".srt,.vtt"
                        className="hidden"
                        onChange={async (e) => {
                          const f = e.target.files?.[0]
                          e.target.value = ''
                          if (!f) return
                          const fd = new FormData()
                          fd.append('file', f)
                          fd.append('languageCode', epTrackLangCode.trim() || 'en')
                          fd.append('languageName', epTrackName.trim() || 'English')
                          fd.append('displayName', epTrackName.trim() || 'English')
                          await cineflickApi.addAdminEpisodeSubtitle(ep.id, fd)
                          await reloadSeasons()
                        }}
                        type="file"
                      />
                    </label>
                    <div className="mt-2 flex w-full flex-wrap items-center gap-1.5 border-t border-white/5 pt-2">
                      <span className="text-[10px] font-semibold text-slate-400">Skip Timestamps (sec):</span>
                      {[
                        ['introStartSeconds', 'Intro Start'],
                        ['introEndSeconds', 'Intro End'],
                        ['recapStartSeconds', 'Recap Start'],
                        ['recapEndSeconds', 'Recap End'],
                        ['creditsStartSeconds', 'Credits Start'],
                      ].map(([field, label]) => (
                        <input
                          className={`${inputCls} w-24`}
                          key={field}
                          min="0"
                          onChange={(e) => setEpSkipForm((p) => ({ ...p, [field]: e.target.value }))}
                          placeholder={label}
                          type="number"
                          value={epSkipForm[field]}
                        />
                      ))}
                      <button
                        className="rounded-lg bg-blue-600 px-2.5 py-1 text-[10px] font-bold text-white hover:bg-blue-500"
                        onClick={async () => {
                          const toSec = (val) => (String(val ?? '').trim() === '' ? -1 : Number(val))
                          await cineflickApi.updateAdminEpisode(ep.id, {
                            introStartSeconds: toSec(epSkipForm.introStartSeconds),
                            introEndSeconds: toSec(epSkipForm.introEndSeconds),
                            recapStartSeconds: toSec(epSkipForm.recapStartSeconds),
                            recapEndSeconds: toSec(epSkipForm.recapEndSeconds),
                            creditsStartSeconds: toSec(epSkipForm.creditsStartSeconds),
                          })
                          await reloadSeasons()
                        }}
                        type="button"
                      >
                        Save Timestamps
                      </button>
                    </div>
                  </div>
                )}
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}

export function AdminLiveTvManager() {
  const [channels, setChannels] = useState([])
  const [form, setForm] = useState({ name: '', category: 'News', language: 'English', streamFormat: 'HLS', streamUrl: '', viewers: 'Live', live: true, published: true })
  const [progChannelId, setProgChannelId] = useState(null)
  const [progForm, setProgForm] = useState({ title: '', description: '', category: 'Show', startTime: '18:00', endTime: '19:00', currentProgram: true })
  const [error, setError] = useState('')

  useEffect(() => {
    cineflickApi.getAdminLiveChannels().then((res) => { if (Array.isArray(res)) setChannels(res) }).catch(() => {})
  }, [])

  async function reload() {
    const res = await cineflickApi.getAdminLiveChannels()
    if (Array.isArray(res)) setChannels(res)
  }

  async function createChannel(e) {
    e.preventDefault()
    setError('')
    try {
      await cineflickApi.createAdminLiveChannel(form)
      setForm({ name: '', category: 'News', language: 'English', streamFormat: 'HLS', streamUrl: '', viewers: 'Live', live: true, published: true })
      await reload()
    } catch (err) {
      setError(err?.message || 'Failed to add channel')
    }
  }

  async function createProgram(e) {
    e.preventDefault()
    if (!progChannelId) return
    await cineflickApi.createAdminLiveProgram(progChannelId, progForm)
    setProgForm({ title: '', description: '', category: 'Show', startTime: '19:00', endTime: '20:00', currentProgram: false })
    await reload()
  }

  return (
    <div className="space-y-4">
      <h3 className="text-sm font-bold text-white">Live TV Channels &amp; EPG Schedules</h3>
      {error && <p className="text-xs text-red-300">{error}</p>}

      <form className="grid gap-2.5 rounded-2xl border border-white/[0.08] bg-white/[0.02] p-4 sm:grid-cols-3" onSubmit={createChannel}>
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))} placeholder="Channel Name" required value={form.name} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, category: e.target.value }))} placeholder="Category (News, Sports, Movies)" required value={form.category} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, language: e.target.value }))} placeholder="Language" value={form.language} />
        <select className={selectCls} onChange={(e) => setForm((p) => ({ ...p, streamFormat: e.target.value }))} value={form.streamFormat}>
          <option value="HLS">HLS (.m3u8)</option>
          <option value="DASH">DASH</option>
          <option value="MP4">Direct Stream</option>
        </select>
        <input className={`${inputCls} sm:col-span-2`} onChange={(e) => setForm((p) => ({ ...p, streamUrl: e.target.value }))} placeholder="Authorized Live Stream URL (protected on backend)" value={form.streamUrl} />
        <div className="flex justify-end sm:col-span-3">
          <button className="rounded-lg bg-red-600 px-4 py-2 text-[11px] font-bold text-white hover:bg-red-500" type="submit">+ Add Live Channel</button>
        </div>
      </form>

      <div className="space-y-2.5">
        {channels.map((ch) => (
          <div className="rounded-xl border border-white/[0.07] bg-white/[0.03] p-4" key={ch.id}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <p className="text-xs font-bold text-white">{ch.name} <span className="text-slate-400">({ch.category} · {ch.language} · {ch.streamFormat})</span></p>
                <p className="text-[10px] text-slate-500">Programs: {ch.programs?.length || 0}</p>
              </div>
              <div className="flex flex-wrap gap-2">
                <label className="cursor-pointer rounded-lg border border-white/10 px-2.5 py-1 text-[11px] text-slate-300 hover:text-white">
                  Logo
                  <input
                    accept="image/*"
                    className="hidden"
                    onChange={async (e) => {
                      const f = e.target.files?.[0]
                      e.target.value = ''
                      if (!f) return
                      const fd = new FormData()
                      fd.append('file', f)
                      await cineflickApi.uploadAdminChannelLogo(ch.id, fd)
                      await reload()
                    }}
                    type="file"
                  />
                </label>
                <button
                  className="rounded-lg border border-white/10 px-2.5 py-1 text-[11px] text-slate-300 hover:text-white"
                  onClick={async () => {
                    await cineflickApi.updateAdminLiveChannel(ch.id, {
                      name: ch.name,
                      category: ch.category,
                      language: ch.language,
                      viewers: ch.viewers,
                      color: ch.color,
                      streamFormat: ch.streamFormat,
                      streamUrl: ch.streamUrl,
                      live: !ch.live,
                      published: ch.published,
                    })
                    await reload()
                  }}
                  type="button"
                >
                  {ch.live ? 'Set Offline' : 'Set Live'}
                </button>
                <button className="rounded-lg border border-white/10 px-2.5 py-1 text-[11px] text-slate-300" onClick={() => setProgChannelId(progChannelId === ch.id ? null : ch.id)} type="button">
                  Schedule
                </button>
                <button className="rounded-lg border border-red-500/25 px-2.5 py-1 text-[11px] text-red-300" onClick={async () => { await cineflickApi.deleteAdminLiveChannel(ch.id); reload() }} type="button">
                  Delete
                </button>
              </div>
            </div>

            {progChannelId === ch.id && (
              <div className="mt-3 border-t border-white/10 pt-3">
                <form className="mb-3 grid gap-2 sm:grid-cols-4" onSubmit={createProgram}>
                  <input className={`${inputCls} sm:col-span-2`} onChange={(e) => setProgForm((p) => ({ ...p, title: e.target.value }))} placeholder="Program title" required value={progForm.title} />
                  <input className={inputCls} onChange={(e) => setProgForm((p) => ({ ...p, startTime: e.target.value }))} placeholder="Start (18:00)" required value={progForm.startTime} />
                  <input className={inputCls} onChange={(e) => setProgForm((p) => ({ ...p, endTime: e.target.value }))} placeholder="End (19:00)" required value={progForm.endTime} />
                  <label className="flex items-center gap-2 text-[11px] text-slate-300">
                    <input checked={progForm.currentProgram} onChange={(e) => setProgForm((p) => ({ ...p, currentProgram: e.target.checked }))} type="checkbox" />
                    Current Program
                  </label>
                  <button className="rounded-lg bg-blue-500 px-3 py-1.5 text-[11px] font-bold text-white sm:col-span-3 sm:justify-self-end" type="submit">+ Add Program</button>
                </form>
                {(ch.programs || []).map((pr) => (
                  <div className="flex items-center justify-between py-1 text-[11px] text-slate-300" key={pr.id}>
                    <span>{pr.currentProgram ? '[NOW] ' : ''}{pr.startTime}-{pr.endTime}: {pr.title}</span>
                    <button className="text-red-400" onClick={async () => { await cineflickApi.deleteAdminLiveProgram(pr.id); reload() }} type="button">Remove</button>
                  </div>
                ))}
              </div>
            )}
          </div>
        ))}
        {channels.length === 0 && <p className="text-xs text-slate-500">No live channels added yet.</p>}
      </div>
    </div>
  )
}

export function AdminSportsManager() {
  const [matches, setMatches] = useState([])
  const [form, setForm] = useState({ title: '', sport: 'Cricket', league: '', teams: '', status: 'Upcoming', scheduleTime: '', venue: '', scoreSummary: '', streamUrl: '', published: true })
  const [msg, setMsg] = useState('')

  useEffect(() => {
    cineflickApi.getAdminSportsMatches().then((res) => { if (Array.isArray(res)) setMatches(res) }).catch(() => {})
  }, [])

  async function reload() {
    const res = await cineflickApi.getAdminSportsMatches()
    if (Array.isArray(res)) setMatches(res)
  }

  async function addMatch(e) {
    e.preventDefault()
    setMsg('')
    try {
      await cineflickApi.createAdminSportsMatch(form)
      setForm({ title: '', sport: 'Cricket', league: '', teams: '', status: 'Upcoming', scheduleTime: '', venue: '', scoreSummary: '', streamUrl: '', published: true })
      await reload()
    } catch (err) {
      setMsg(err?.message || 'Failed to create match')
    }
  }

  async function syncExternal() {
    setMsg('')
    try {
      const synced = await cineflickApi.syncExternalSports()
      setMsg(`Synced ${synced?.length || 0} matches from external API.`)
      await reload()
    } catch (err) {
      setMsg(err?.message || 'External sync unavailable.')
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-bold text-white">Sports Matches &amp; Highlights</h3>
        <button className="rounded-lg border border-blue-500/40 bg-blue-500/15 px-3 py-1.5 text-[11px] font-semibold text-blue-300 hover:bg-blue-500/25" onClick={syncExternal} type="button">
          Sync External Sports API
        </button>
      </div>
      {msg && <p className="text-xs text-amber-300">{msg}</p>}

      <form className="grid gap-2.5 rounded-2xl border border-white/[0.08] bg-white/[0.02] p-4 sm:grid-cols-3" onSubmit={addMatch}>
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, title: e.target.value }))} placeholder="Match title" required value={form.title} />
        <select className={selectCls} onChange={(e) => setForm((p) => ({ ...p, sport: e.target.value }))} value={form.sport}>
          {['Cricket', 'Football', 'Tennis', 'Basketball', 'Other'].map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
        <select className={selectCls} onChange={(e) => setForm((p) => ({ ...p, status: e.target.value }))} value={form.status}>
          {['Live', 'Upcoming', 'Completed'].map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, league: e.target.value }))} placeholder="Tournament / League" value={form.league} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, teams: e.target.value }))} placeholder="Teams (Team A vs Team B)" value={form.teams} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, scheduleTime: e.target.value }))} placeholder="Schedule (e.g. Today 7:30 PM)" value={form.scheduleTime} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, venue: e.target.value }))} placeholder="Venue" value={form.venue} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, scoreSummary: e.target.value }))} placeholder="Score summary (optional)" value={form.scoreSummary} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, streamUrl: e.target.value }))} placeholder="Live Stream URL (optional)" value={form.streamUrl} />
        <div className="flex justify-end sm:col-span-3">
          <button className="rounded-lg bg-red-600 px-4 py-2 text-[11px] font-bold text-white hover:bg-red-500" type="submit">+ Add Sports Match</button>
        </div>
      </form>

      <div className="space-y-2">
        {matches.map((m) => (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-white/[0.07] bg-white/[0.03] p-3 text-xs" key={m.id}>
            <div>
              <p className="font-bold text-white">{m.title} <span className="text-slate-400">({m.sport} · {m.status})</span></p>
              <p className="text-[10px] text-slate-500">Highlight: {m.highlightStatus || 'None'}</p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <select
                aria-label={`Status for ${m.title}`}
                className="rounded-lg border border-white/10 bg-[#18181f] px-2 py-1 text-[10px] text-slate-200 outline-none"
                onChange={async (e) => {
                  await cineflickApi.updateAdminSportsMatch(m.id, {
                    title: m.title,
                    sport: m.sport,
                    league: m.league,
                    teams: m.teams,
                    status: e.target.value,
                    scheduleTime: m.scheduleTime,
                    viewers: m.viewers,
                    venue: m.venue,
                    color: m.color,
                    tournamentId: m.tournamentId,
                    homeTeamId: m.homeTeamId,
                    awayTeamId: m.awayTeamId,
                    scoreSummary: m.scoreSummary,
                    streamUrl: m.streamUrl,
                    published: m.published,
                  })
                  await reload()
                }}
                value={m.status}
              >
                {['Live', 'Upcoming', 'Completed'].map((st) => <option key={st} value={st}>{st}</option>)}
              </select>
              <label className="cursor-pointer rounded-lg border border-white/10 px-2.5 py-1 text-[10px] text-slate-300 hover:text-white">
                Upload Highlight
                <input
                  accept="video/*"
                  className="hidden"
                  onChange={async (e) => {
                    const f = e.target.files?.[0]
                    if (!f) return
                    const fd = new FormData()
                    fd.append('file', f)
                    await cineflickApi.uploadAdminSportsHighlight(m.id, fd)
                    await reload()
                  }}
                  type="file"
                />
              </label>
              <button className="rounded-lg border border-red-500/25 px-2.5 py-1 text-[10px] text-red-300" onClick={async () => { await cineflickApi.deleteAdminSportsMatch(m.id); reload() }} type="button">
                Delete
              </button>
            </div>
          </div>
        ))}
        {matches.length === 0 && <p className="text-xs text-slate-500">No sports matches configured yet.</p>}
      </div>
    </div>
  )
}

export function AdminGamesManager() {
  const [games, setGames] = useState([])
  const [form, setForm] = useState({ title: '', category: 'Action', description: '', players: 'Single Player', image: '', launchUrl: '', available: true, published: true })

  useEffect(() => {
    cineflickApi.getAdminGames().then((res) => { if (Array.isArray(res)) setGames(res) }).catch(() => {})
  }, [])

  async function reload() {
    const res = await cineflickApi.getAdminGames()
    if (Array.isArray(res)) setGames(res)
  }

  async function addGame(e) {
    e.preventDefault()
    await cineflickApi.createAdminGame(form)
    setForm({ title: '', category: 'Action', description: '', players: 'Single Player', image: '', launchUrl: '', available: true, published: true })
    await reload()
  }

  return (
    <div className="space-y-4">
      <h3 className="text-sm font-bold text-white">Games Catalog Manager</h3>
      <form className="grid gap-2.5 rounded-2xl border border-white/[0.08] bg-white/[0.02] p-4 sm:grid-cols-3" onSubmit={addGame}>
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, title: e.target.value }))} placeholder="Game title" required value={form.title} />
        <select className={selectCls} onChange={(e) => setForm((p) => ({ ...p, category: e.target.value }))} value={form.category}>
          {['Action', 'Adventure', 'Puzzle', 'Racing', 'Strategy', 'Sports'].map((c) => <option key={c} value={c}>{c}</option>)}
        </select>
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, players: e.target.value }))} placeholder="Players (Single / Multi)" value={form.players} />
        <input className={`${inputCls} sm:col-span-2`} onChange={(e) => setForm((p) => ({ ...p, launchUrl: e.target.value }))} placeholder="Playable Game Launch URL (required to display on Games page)" required value={form.launchUrl} />
        <input className={inputCls} onChange={(e) => setForm((p) => ({ ...p, image: e.target.value }))} placeholder="Thumbnail URL (optional)" value={form.image} />
        <input className={`${inputCls} sm:col-span-3`} onChange={(e) => setForm((p) => ({ ...p, description: e.target.value }))} placeholder="Game description" required value={form.description} />
        <div className="flex justify-end sm:col-span-3">
          <button className="rounded-lg bg-red-600 px-4 py-2 text-[11px] font-bold text-white hover:bg-red-500" type="submit">+ Add Game</button>
        </div>
      </form>

      <div className="space-y-2">
        {games.map((g) => (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-white/[0.07] bg-white/[0.03] p-3 text-xs" key={g.id}>
            <div>
              <p className="font-bold text-white">{g.title} <span className="text-slate-400">({g.category} · {g.availabilityStatus})</span></p>
              <p className="text-[10px] text-slate-500">{g.launchUrl}</p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                className="rounded-lg border border-white/10 px-2.5 py-1 text-[10px] text-slate-300 hover:text-white"
                onClick={async () => {
                  await cineflickApi.updateAdminGame(g.id, {
                    title: g.title,
                    category: g.category,
                    description: g.description,
                    players: g.players,
                    accent: g.accent,
                    launchUrl: g.launchUrl,
                    available: !g.available,
                    published: g.published,
                  })
                  await reload()
                }}
                type="button"
              >
                {g.available ? 'Set Unavailable' : 'Set Available'}
              </button>
              <label className="cursor-pointer rounded-lg border border-white/10 px-2.5 py-1 text-[10px] text-slate-300 hover:text-white">
                Thumbnail
                <input
                  accept="image/*"
                  className="hidden"
                  onChange={async (e) => {
                    const f = e.target.files?.[0]
                    if (!f) return
                    const fd = new FormData()
                    fd.append('file', f)
                    await cineflickApi.uploadAdminGameThumbnail(g.id, fd)
                    await reload()
                  }}
                  type="file"
                />
              </label>
              <button className="rounded-lg border border-red-500/25 px-2.5 py-1 text-[10px] text-red-300" onClick={async () => { await cineflickApi.deleteAdminGame(g.id); reload() }} type="button">
                Delete
              </button>
            </div>
          </div>
        ))}
        {games.length === 0 && <p className="text-xs text-slate-500">No games added yet.</p>}
      </div>
    </div>
  )
}
