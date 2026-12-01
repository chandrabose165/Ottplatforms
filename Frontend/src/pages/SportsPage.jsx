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

  return (
    <>
      <PageHeader title="Sports" icon="sports" />

      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-2">
          {DEFAULT_SPORTS.map((sport) => (
            <button
              key={sport}
              onClick={() => setActiveSport(sport)}
              type="button"
              className={`rounded-full border px-4 py-1.5 text-xs font-semibold transition ${
                activeSport === sport
                  ? 'border-blue-500 bg-blue-500 text-white'
                  : 'border-white/10 bg-white/[0.04] text-slate-400 hover:border-white/25 hover:text-white'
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
              className={`rounded-lg border px-3 py-1.5 text-[11px] font-semibold transition ${
                activeStatus === st
                  ? 'border-red-500 bg-red-500/15 text-white'
                  : 'border-white/10 text-slate-400 hover:text-white'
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
        <div className="grid gap-4 sm:grid-cols-2">
          {events.map((event) => (
            <article
              className={`relative overflow-hidden rounded-2xl bg-gradient-to-br ${event.color || 'from-blue-900/60 to-slate-900'} p-6 transition-transform hover:-translate-y-1`}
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
                <span className={`rounded-full px-2.5 py-1 text-[9px] font-bold uppercase tracking-wide text-white ${
                  event.status === 'Live' ? 'bg-red-500' : 'bg-black/40'
                }`}>
                  {event.status}
                </span>
              </div>
              <div className="mt-6 flex items-center justify-between gap-3">
                <span className="text-xs text-white/70">{event.scheduleTime} · {event.viewers}</span>
                <button
                  className="inline-flex items-center gap-1.5 rounded-lg bg-white/15 px-3 py-1.5 text-xs font-bold text-white hover:bg-white/25"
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
    </>
  )
}

export default SportsPage
