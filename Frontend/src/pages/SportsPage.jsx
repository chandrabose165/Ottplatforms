import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import Icon from '../components/Icon.jsx'
import PageHeader from '../components/PageHeader.jsx'

const DEFAULT_SPORTS = ['All', 'Cricket', 'Football', 'Tennis', 'Basketball', 'Other']
const STATUS_FILTERS = ['All', 'Live', 'Upcoming', 'Completed']

function SportsPage({ onPlay }) {
  const [events, setEvents] = useState([])
  const [activeSport, setActiveSport] = useState('All')
  const [activeStatus, setActiveStatus] = useState('All')
  const [externalStatus, setExternalStatus] = useState(null)
  const [streamError, setStreamError] = useState('')
  const [selectedEvent, setSelectedEvent] = useState(null)

  useEffect(() => {
    let cancelled = false
    cineflickApi.getSports(activeSport, activeStatus)
      .then((res) => {
        if (!cancelled && Array.isArray(res)) setEvents(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [activeSport, activeStatus])

  useEffect(() => {
    let cancelled = false
    cineflickApi.getExternalSportsStatus()
      .then((res) => {
        if (!cancelled && res) setExternalStatus(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  async function handleWatchEvent(event) {
    setStreamError('')
    try {
      const stream = await cineflickApi.getSportsStream(event.id)
      const hasPlayable = stream?.highlightAvailable || stream?.hasLiveStream
      if (!hasPlayable) {
        setSelectedEvent(event)
        return
      }
      if (onPlay) {
        onPlay({
          id: event.id,
          sportsEventId: event.id,
          liveStreamUrl: stream.hasLiveStream ? stream.liveStreamUrl : stream.highlightPlaylistUrl,
          title: event.title,
          genre: event.sport,
          type: 'Sports',
          year: 2026,
          duration: '2h 30m',
          languages: ['English', 'Hindi'],
          color: event.color,
        })
      } else {
        setSelectedEvent(event)
      }
    } catch (err) {
      setStreamError(err?.message || 'Sign in to watch live sports streams and match highlights.')
    }
  }

  const spotlightEvent = events.find((ev) => ev.status === 'Live') || events[0]

  return (
    <div className="mx-auto w-full max-w-[1440px]">
      <PageHeader title="Sports" icon="sports" />

      {spotlightEvent && (
        <section className={`relative mb-7 overflow-hidden rounded-2xl border border-white/10 bg-gradient-to-r ${spotlightEvent.color || 'from-[#1b1f2a] via-[#16181f] to-[#0f1014]'} p-6 shadow-2xl sm:p-8`}>
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="max-w-xl">
              <div className="mb-2 flex items-center gap-2">
                <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider text-white ${
                  spotlightEvent.status === 'Live' ? 'bg-[#ef4444]' : 'bg-black/45'
                }`}>
                  {spotlightEvent.status === 'Live' && <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-white" />}
                  {spotlightEvent.status}
                </span>
                <span className="text-xs font-semibold text-white/80">
                  {spotlightEvent.league} · {spotlightEvent.sport}
                </span>
              </div>
              <h2 className="text-2xl font-black tracking-tight text-white sm:text-4xl">
                {spotlightEvent.title}
              </h2>
              <p className="mt-2 text-xs text-white/80 sm:text-sm">
                {spotlightEvent.teams} · {spotlightEvent.venue} · {spotlightEvent.scheduleTime}
              </p>
              {spotlightEvent.scoreSummary && (
                <p className="mt-2 text-sm font-bold text-amber-300">{spotlightEvent.scoreSummary}</p>
              )}
              <button
                className="mt-5 inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-[#ef4444] to-[#dc2626] px-6 py-3 text-xs font-bold text-white shadow-lg shadow-red-900/30 transition hover:from-[#f87171] hover:to-[#ef4444]"
                onClick={() => handleWatchEvent(spotlightEvent)}
                type="button"
              >
                <Icon name="play" className="h-4 w-4" />
                {spotlightEvent.status === 'Live' && spotlightEvent.hasLiveStream
                  ? 'Watch Live Now'
                  : spotlightEvent.highlightAvailable
                    ? 'Watch Highlights'
                    : 'Match Details'}
              </button>
            </div>
          </div>
        </section>
      )}

      <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
        <div className="hotstar-scroll-hide flex items-center gap-2 overflow-x-auto pb-1">
          {DEFAULT_SPORTS.map((sport) => (
            <button
              key={sport}
              onClick={() => setActiveSport(sport)}
              type="button"
              className={`shrink-0 rounded-full border px-4 py-1.5 text-xs font-semibold transition ${
                activeSport === sport
                  ? 'border-[#f87171]/60 bg-gradient-to-r from-[#ef4444] to-[#dc2626] text-white shadow-md shadow-[#ef4444]/25'
                  : 'border-white/10 bg-white/[0.05] text-slate-300 hover:border-white/25 hover:text-white'
              }`}
            >
              {sport}
            </button>
          ))}
        </div>

        <div className="flex flex-wrap gap-1.5">
          {STATUS_FILTERS.map((st) => (
            <button
              key={st}
              onClick={() => setActiveStatus(st)}
              type="button"
              className={`rounded-full border px-3.5 py-1.5 text-[11px] font-semibold transition ${
                activeStatus === st
                  ? 'border-[#ef4444] bg-[#ef4444]/20 text-white'
                  : 'border-white/10 bg-white/[0.04] text-slate-400 hover:text-white'
              }`}
            >
              {st}
            </button>
          ))}
        </div>
      </div>

      {externalStatus && (
        <p className="mb-4 text-[11px] text-slate-400">
          {externalStatus.message}
        </p>
      )}

      {streamError && (
        <div className="mb-5 rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-3 text-xs text-red-200">
          {streamError}
        </div>
      )}

      {selectedEvent && (
        <div className={`mb-6 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-white/15 bg-gradient-to-r ${selectedEvent.color} p-5`}>
          <div>
            <p className="text-[10px] font-bold uppercase tracking-widest text-white/75">
              {selectedEvent.league} · {selectedEvent.status}
            </p>
            <h2 className="mt-1 text-xl font-black text-white">{selectedEvent.title}</h2>
            <p className="mt-0.5 text-xs text-white/80">
              {selectedEvent.teams} · {selectedEvent.venue} · {selectedEvent.scheduleTime}
            </p>
            {selectedEvent.scoreSummary && (
              <p className="mt-1 text-xs font-semibold text-amber-300">{selectedEvent.scoreSummary}</p>
            )}
          </div>
          <button
            className="rounded-xl bg-black/40 px-4 py-2 text-xs font-bold text-white hover:bg-black/60"
            onClick={() => setSelectedEvent(null)}
            type="button"
          >
            Close
          </button>
        </div>
      )}

      {events.length > 0 ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {events.map((event) => (
            <article
              className={`relative overflow-hidden rounded-2xl border border-white/[0.08] bg-gradient-to-br ${event.color || 'from-[#1b1f2a] to-[#16181f]'} p-5 transition-all hover:-translate-y-1 hover:border-white/25 hover:shadow-2xl`}
              key={event.id}
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-xs font-medium text-white/70">{event.league} · {event.sport}</p>
                  <h2 className="mt-1 text-lg font-black text-white">{event.title}</h2>
                  <p className="mt-1 text-xs text-white/80">{event.teams} · {event.venue}</p>
                  {event.scoreSummary && (
                    <p className="mt-1.5 text-xs font-bold text-amber-300">{event.scoreSummary}</p>
                  )}
                </div>
                <span className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-[9px] font-bold uppercase tracking-wide text-white ${
                  event.status === 'Live' ? 'bg-red-500' : 'bg-black/40'
                }`}>
                  {event.status === 'Live' && <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-white" />}
                  {event.status}
                </span>
              </div>
              <div className="mt-6 flex items-center justify-between gap-3">
                <span className="text-xs text-white/70">{event.scheduleTime} · {event.viewers}</span>
                <button
                  className="inline-flex items-center gap-1.5 rounded-lg bg-white/15 px-3.5 py-1.5 text-xs font-bold text-white transition hover:bg-[#ef4444]"
                  onClick={() => handleWatchEvent(event)}
                  type="button"
                >
                  <Icon name="play" className="h-3.5 w-3.5" />
                  {event.status === 'Live' && event.hasLiveStream
                    ? 'Watch Live'
                    : event.highlightAvailable
                      ? 'Watch Highlights'
                      : 'Match Info'}
                </button>
              </div>
            </article>
          ))}
        </div>
      ) : (
        <div className="grid min-h-60 place-items-center rounded-2xl border border-dashed border-white/10 text-sm text-slate-500">
          No sports events available yet.
        </div>
      )}
    </div>
  )
}

export default SportsPage
