import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import Icon from '../components/Icon.jsx'
import PageHeader from '../components/PageHeader.jsx'

function SportsPage({ onPlay }) {
  const [events, setEvents] = useState([])
  const [activeSport, setActiveSport] = useState('All')
  const [selectedEvent, setSelectedEvent] = useState(null)

  function handleWatchEvent(event) {
    if (onPlay) {
      onPlay({
        id: event.id,
        title: event.title,
        genre: event.sport,
        type: 'Sports',
        year: 2026,
        duration: '2h 30m',
        languages: ['English', 'Hindi', 'Telugu', 'Tamil'],
        color: event.color,
      })
      return
    }
    setSelectedEvent(event)
  }

  useEffect(() => {
    let cancelled = false
    cineflickApi.getSports()
      .then((res) => {
        if (!cancelled && Array.isArray(res)) setEvents(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  const sports = ['All', ...new Set(events.map((e) => e.sport))]
  const filtered = activeSport === 'All'
    ? events
    : events.filter((e) => e.sport === activeSport)

  return (
    <>
      <PageHeader title="Sports" icon="sports" />
      {events.length > 0 ? (
        <>
          <div className="mb-6 flex flex-wrap gap-2">
            {sports.map((sport) => (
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

          {selectedEvent && (
            <div className={`mb-6 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-white/15 bg-gradient-to-r ${selectedEvent.color} p-5`}>
              <div>
                <p className="text-[10px] font-bold uppercase tracking-widest text-white/75">
                  {selectedEvent.league} · {selectedEvent.status}
                </p>
                <h2 className="mt-1 text-xl font-black text-white">{selectedEvent.title}</h2>
                <p className="mt-0.5 text-xs text-white/80">{selectedEvent.venue} · {selectedEvent.scheduleTime}</p>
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

          <div className="grid gap-4 sm:grid-cols-2">
            {filtered.map((event) => (
              <article
                className={`relative overflow-hidden rounded-2xl bg-gradient-to-br ${event.color} p-6 transition-transform hover:-translate-y-1`}
                key={event.id}
              >
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="text-xs font-medium text-white/70">{event.league} · {event.sport}</p>
                    <h2 className="mt-1 text-lg font-black text-white">{event.title}</h2>
                    <p className="mt-1 text-xs text-white/80">{event.teams} · {event.venue}</p>
                  </div>
                  <span className={`rounded-full px-2.5 py-1 text-[9px] font-bold uppercase tracking-wide text-white ${
                    event.status === 'Live' ? 'bg-red-500' : 'bg-black/40'
                  }`}>
                    {event.status}
                  </span>
                </div>
                <div className="mt-6 flex items-center justify-between">
                  <span className="text-xs text-white/75">{event.scheduleTime} · {event.viewers}</span>
                  <button
                    aria-label={`Watch ${event.title}`}
                    className="flex items-center gap-1.5 rounded-full bg-white/20 px-4 py-2 text-xs font-bold text-white hover:bg-white/30"
                    onClick={() => handleWatchEvent(event)}
                    type="button"
                  >
                    <Icon name="play" className="h-3.5 w-3.5" />
                    {event.status === 'Live' ? 'Watch Live' : 'Preview'}
                  </button>
                </div>
              </article>
            ))}
          </div>
        </>
      ) : (
        <div className="grid min-h-60 place-items-center rounded-2xl border border-dashed border-white/10 text-slate-500">
          Live sports coming soon 🏏
        </div>
      )}
    </>
  )
}

export default SportsPage
