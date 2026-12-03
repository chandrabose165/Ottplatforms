import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import Icon from '../components/Icon.jsx'
import PageHeader from '../components/PageHeader.jsx'

function LiveTVPage({ onPlay }) {
  const [liveChannels, setLiveChannels] = useState([])
  const [search, setSearch] = useState('')
  const [category, setCategory] = useState('All')
  const [language, setLanguage] = useState('All')
  const [streamError, setStreamError] = useState('')
  const [activeStream, setActiveStream] = useState(null)

  useEffect(() => {
    let cancelled = false
    cineflickApi.getLiveChannels(category, language, search)
      .then((channels) => {
        if (!cancelled && Array.isArray(channels)) {
          setLiveChannels(channels)
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [category, language, search])

  const categories = ['All', ...new Set(liveChannels.map((c) => c.category).filter(Boolean))]
  const languages = ['All', ...new Set(liveChannels.map((c) => c.language).filter(Boolean))]

  async function playChannel(channel) {
    setStreamError('')
    try {
      const stream = await cineflickApi.watchLiveChannel(channel.id)
      if (!stream?.streamUrl) {
        setStreamError(`${channel.name}: ${stream?.status || 'Live stream source is currently offline or unavailable.'}`)
        return
      }
      if (onPlay) {
        onPlay({
          id: `live-${channel.id}`,
          liveChannelId: channel.id,
          liveStreamUrl: stream.streamUrl,
          streamFormat: stream.streamFormat || 'HLS',
          title: channel.name,
          genre: channel.category,
          type: 'Live TV',
          year: 2026,
          duration: '60 min',
          languages: [channel.language || 'English'],
          color: channel.color,
        })
      } else {
        setActiveStream(stream)
      }
    } catch (err) {
      setStreamError(err?.message || 'Sign in or check your network to play this live TV channel.')
    }
  }

  return (
    <div className="mx-auto w-full max-w-[1440px]">
      <PageHeader title="Live TV" icon="live" />

      <div className="mb-6 flex flex-wrap items-center gap-3">
        <input
          className="h-10 min-w-[220px] flex-1 rounded-full border border-white/10 bg-white/[0.04] px-4 text-xs text-white outline-none placeholder:text-slate-500 focus:border-blue-500"
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search live channels..."
          value={search}
        />
        <select
          aria-label="Filter channels by category"
          className="h-10 rounded-full border border-white/10 bg-[#18181f] px-4 text-xs text-slate-300 outline-none"
          onChange={(e) => setCategory(e.target.value)}
          value={category}
        >
          {categories.map((cat) => (
            <option key={cat} value={cat}>{cat === 'All' ? 'All Categories' : cat}</option>
          ))}
        </select>
        <select
          aria-label="Filter channels by language"
          className="h-10 rounded-full border border-white/10 bg-[#18181f] px-4 text-xs text-slate-300 outline-none"
          onChange={(e) => setLanguage(e.target.value)}
          value={language}
        >
          {languages.map((lang) => (
            <option key={lang} value={lang}>{lang === 'All' ? 'All Languages' : lang}</option>
          ))}
        </select>
      </div>

      {streamError && (
        <div className="mb-5 rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-3 text-xs text-red-200">
          {streamError}
        </div>
      )}

      {activeStream && (
        <div className={`mb-6 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-white/15 bg-gradient-to-r ${activeStream.color} p-5`}>
          <div>
            <p className="text-[10px] font-bold uppercase tracking-widest text-white/75">
              Now Streaming · {activeStream.streamQuality || '1080p HD'} · {activeStream.streamFormat}
            </p>
            <h2 className="mt-1 text-xl font-black text-white">{activeStream.name}</h2>
            <p className="mt-0.5 text-xs text-white/75">{activeStream.category} · {activeStream.viewers} watching</p>
          </div>
          <button
            className="rounded-xl bg-black/40 px-4 py-2 text-xs font-bold text-white hover:bg-black/60"
            onClick={() => setActiveStream(null)}
            type="button"
          >
            Stop Stream
          </button>
        </div>
      )}

      {liveChannels.length > 0 ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {liveChannels.map((channel) => (
            <article
              className={`relative overflow-hidden rounded-2xl bg-gradient-to-br ${channel.color || 'from-slate-800 to-slate-950'} p-6 transition-transform hover:-translate-y-1`}
              key={channel.id}
            >
              <div className="flex items-start justify-between gap-2">
                <div className="flex items-center gap-3">
                  {channel.logoUrl && (
                    <img alt={channel.name} className="h-10 w-10 rounded-lg bg-black/30 object-cover" src={channel.logoUrl} />
                  )}
                  <div>
                    <p className="text-xs font-medium text-white/60">
                      {channel.category}{channel.language ? ` · ${channel.language}` : ''}
                    </p>
                    <h2 className="mt-0.5 text-lg font-black text-white">{channel.name}</h2>
                  </div>
                </div>
                <span className={`flex items-center gap-1 rounded-full px-2 py-1 text-[9px] font-bold uppercase tracking-wide text-white ${channel.live ? 'bg-red-500' : 'bg-black/40'}`}>
                  {channel.live && <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-white" />}
                  {channel.live ? 'Live' : 'Offline'}
                </span>
              </div>

              {channel.currentProgram && (
                <div className="mt-4 rounded-xl bg-black/25 p-3 text-xs">
                  <p className="text-[10px] font-bold uppercase tracking-wider text-blue-300">
                    On Now · {channel.currentProgram.startTime} - {channel.currentProgram.endTime}
                  </p>
                  <p className="mt-0.5 font-semibold text-white">{channel.currentProgram.title}</p>
                  {channel.upcomingPrograms?.[0] && (
                    <p className="mt-1 text-[10px] text-white/60">
                      Up Next ({channel.upcomingPrograms[0].startTime}): {channel.upcomingPrograms[0].title}
                    </p>
                  )}
                </div>
              )}

              <div className="mt-5 flex items-center justify-between">
                <span className="text-xs text-white/70">{channel.viewers} watching</span>
                <button
                  aria-label={`Play ${channel.name}`}
                  className="flex h-9 w-9 items-center justify-center rounded-full bg-white/20 text-white hover:bg-white/30"
                  onClick={() => playChannel(channel)}
                  type="button"
                >
                  <Icon name="play" className="h-4 w-4" />
                </button>
              </div>
            </article>
          ))}
        </div>
      ) : (
        <div className="grid min-h-60 place-items-center rounded-2xl border border-dashed border-white/10 text-sm text-slate-500">
          No live channels available yet.
        </div>
      )}
    </div>
  )
}

export default LiveTVPage
