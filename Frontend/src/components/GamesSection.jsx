import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import Icon from './Icon.jsx'
const categories = ['All games', 'Action', 'Adventure', 'Puzzle', 'Racing', 'Strategy']

function GamesSection({ search }) {
  const [games, setGames] = useState([])
  const [activeCategory, setActiveCategory] = useState('All games')
  const [selectedGame, setSelectedGame] = useState(null)
  const [launchStatus, setLaunchStatus] = useState('')

  async function launchSelectedGame(game) {
    setLaunchStatus('')
    try {
      const res = await cineflickApi.launchGame(game.id)
      setLaunchStatus(`${res.title} · ${res.status} (${res.sessionId})`)
      if (res.launchUrl) {
        window.open(res.launchUrl, '_blank', 'noopener,noreferrer')
      }
    } catch (err) {
      setLaunchStatus(err?.message || `${game.title} is currently unavailable`)
    }
  }

  useEffect(() => {
    let cancelled = false
    cineflickApi.getGames()
      .then((res) => {
        if (!cancelled && Array.isArray(res)) setGames(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  const query = search.trim().toLowerCase()
  const filteredGames = games.filter((game) => {
    const matchesCategory =
      activeCategory === 'All games' || game.category === activeCategory
    const matchesSearch =
      !query ||
      `${game.title} ${game.category} ${game.description}`
        .toLowerCase()
        .includes(query)

    return matchesCategory && matchesSearch
  })

  return (
    <section className="mx-auto w-full max-w-[1440px]">
      <div className="mb-7">
        <p className="mb-2 text-[10px] font-bold uppercase tracking-[0.22em] text-blue-400">
          Cineflick Play
        </p>
        <h1 className="text-2xl font-black tracking-tight text-white sm:text-3xl">
          A new way to play.
        </h1>
        <p className="mt-2 max-w-xl text-sm leading-6 text-slate-400">
          Take a break between episodes. Discover games made for quick escapes
          and big adventures.
        </p>
      </div>

      {!query && games[0] && (
        <div className="relative mb-8 min-h-[245px] overflow-hidden rounded-2xl border border-white/10 bg-midnight-800 sm:min-h-[290px]">
          <img
            alt=""
            className="absolute inset-0 h-full w-full object-cover opacity-55"
            src={games[0].image}
          />
          <div className="absolute inset-0 bg-gradient-to-r from-midnight-950 via-midnight-950/80 to-transparent" />
          <div className="relative flex min-h-[245px] max-w-lg flex-col justify-center p-6 sm:min-h-[290px] sm:p-9">
            <span className="mb-3 w-fit rounded-full border border-blue-300/25 bg-blue-400/10 px-3 py-1 text-[9px] font-bold uppercase tracking-[0.16em] text-blue-200">
              Just added · {games[0].category}
            </span>
            <h2 className="text-3xl font-black tracking-tight text-white sm:text-4xl">
              {games[0].title}
            </h2>
            <p className="mt-2 max-w-sm text-xs leading-5 text-slate-300">
              {games[0].description}
            </p>
            <button
              className="mt-5 flex w-fit items-center gap-2 rounded-xl bg-blue-500 px-4 py-2.5 text-xs font-bold text-white transition hover:bg-blue-400"
              onClick={() => setSelectedGame(games[0])}
              type="button"
            >
              <Icon className="h-4 w-4" name="play" />
              Game details
            </button>
          </div>
        </div>
      )}

      <div className="mb-5 flex items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-white">
            {query ? 'Game results' : 'Explore games'}
          </h2>
          <p className="mt-1 text-[11px] text-slate-500">
            {filteredGames.length} games to discover
          </p>
        </div>
        <span className="hidden items-center gap-1.5 text-[10px] text-slate-500 sm:flex">
          <span className="h-1.5 w-1.5 rounded-full bg-green-400" />
          No downloads needed
        </span>
      </div>

      <div className="mb-5 flex gap-2 overflow-x-auto pb-2 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
        {categories.map((category) => (
          <button
            aria-pressed={activeCategory === category}
            className={`shrink-0 rounded-full border px-3.5 py-2 text-[11px] font-semibold transition ${
              activeCategory === category
                ? 'border-blue-500 bg-blue-500 text-white'
                : 'border-white/10 bg-white/[0.04] text-slate-400 hover:border-white/25 hover:text-white'
            }`}
            key={category}
            onClick={() => setActiveCategory(category)}
            type="button"
          >
            {category}
          </button>
        ))}
      </div>

      {filteredGames.length > 0 ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {filteredGames.map((game) => (
            <article
              className="group overflow-hidden rounded-2xl border border-white/[0.08] bg-midnight-900 transition hover:-translate-y-0.5 hover:border-blue-400/30"
              key={game.id}
            >
              <button
                aria-label={`View ${game.title} details`}
                className="relative block aspect-[1.7/1] w-full overflow-hidden text-left"
                onClick={() => setSelectedGame(game)}
                type="button"
              >
                <img
                  alt=""
                  className="h-full w-full object-cover transition duration-500 group-hover:scale-105"
                  loading="lazy"
                  src={game.image}
                />
                <span className={`absolute inset-0 bg-gradient-to-t ${game.accent} via-transparent to-black/10 opacity-70`} />
                <span className="absolute left-3 top-3 rounded-full border border-white/15 bg-black/35 px-2.5 py-1 text-[9px] font-semibold text-white backdrop-blur">
                  {game.category}
                </span>
                <span className="absolute bottom-3 right-3 grid h-9 w-9 place-items-center rounded-full bg-white/15 text-white opacity-0 backdrop-blur transition group-hover:opacity-100">
                  <Icon className="h-4 w-4" name="play" />
                </span>
              </button>
              <div className="p-4">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <h3 className="text-sm font-bold text-white">{game.title}</h3>
                    <p className="mt-1 text-[10px] text-slate-500">{game.players}</p>
                  </div>
                  <button
                    className="rounded-lg border border-white/10 px-3 py-1.5 text-[10px] font-semibold text-slate-300 transition hover:border-blue-400/40 hover:text-white"
                    onClick={() => setSelectedGame(game)}
                    type="button"
                  >
                    Details
                  </button>
                </div>
                <p className="mt-3 line-clamp-2 text-[11px] leading-5 text-slate-400">
                  {game.description}
                </p>
              </div>
            </article>
          ))}
        </div>
      ) : (
        <div className="grid min-h-40 place-items-center rounded-2xl border border-dashed border-white/10 text-center text-sm text-slate-500">
          {games.length === 0 ? 'No games available yet.' : 'No games match your search or category.'}
        </div>
      )}

      {selectedGame && (
        <div
          aria-label={`${selectedGame.title} game details`}
          aria-modal="true"
          className="fixed inset-0 z-[60] grid place-items-center bg-black/75 p-4 backdrop-blur-sm"
          onClick={() => { setSelectedGame(null); setLaunchStatus('') }}
          role="dialog"
        >
          <div
            className="w-full max-w-lg overflow-hidden rounded-2xl border border-white/10 bg-midnight-900 shadow-2xl"
            onClick={(event) => event.stopPropagation()}
          >
            <img
              alt=""
              className="h-52 w-full object-cover"
              src={selectedGame.image}
            />
            <div className="p-6">
              <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-blue-400">
                {selectedGame.category} · {selectedGame.players}
              </p>
              <h2 className="mt-2 text-xl font-black text-white">{selectedGame.title}</h2>
              <p className="mt-2 text-sm leading-6 text-slate-400">{selectedGame.description}</p>
              {launchStatus && (
                <p className="mt-3 rounded-lg bg-green-500/15 px-3 py-2 text-xs font-semibold text-green-300">
                  {launchStatus}
                </p>
              )}
              <div className="mt-5 flex items-center justify-between gap-3">
                <button
                  className="rounded-lg border border-white/15 px-4 py-2 text-xs font-semibold text-slate-300 transition hover:bg-white/10 hover:text-white"
                  onClick={() => launchSelectedGame(selectedGame)}
                  type="button"
                >
                  Launch game
                </button>
                <button
                  className="rounded-lg bg-blue-500 px-4 py-2 text-xs font-bold text-white transition hover:bg-blue-400"
                  onClick={() => { setSelectedGame(null); setLaunchStatus('') }}
                  type="button"
                >
                  Got it
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </section>
  )
}

export default GamesSection
