import { useEffect, useMemo, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import { formatDurationLabel } from '../utils/duration.js'
import ContentRow from '../components/ContentRow.jsx'
import GenrePills from '../components/GenrePills.jsx'
import Icon from '../components/Icon.jsx'
import MediaCard from '../components/MediaCard.jsx'
import PageHeader from '../components/PageHeader.jsx'

const DEFAULT_LANGUAGES = [
  'English',
  'Telugu',
  'Hindi',
  'Tamil',
  'Kannada',
  'Malayalam',
  'Bengali',
  'Marathi',
  'Spanish',
  'Korean',
  'Japanese',
]

function CatalogBrowsePage({ type, items, profileId = 'Person', favorites = [], onFavorite, onSelect, onPlay }) {
  const [activeGenre, setActiveGenre] = useState('All')
  const [activeLanguage, setActiveLanguage] = useState('All')
  const [activeYear, setActiveYear] = useState('All')
  const [remoteState, setRemoteState] = useState({ key: '', items: null })

  const pageTitle = type === 'Movie' ? 'Movies' : 'Web Series'
  const icon = type === 'Movie' ? 'movie' : 'tv'
  const filterKey = `${type}|${profileId}|${activeGenre}|${activeLanguage}|${activeYear}`

  useEffect(() => {
    let cancelled = false
    const params = {
      profileId,
      genre: activeGenre !== 'All' ? activeGenre : undefined,
      language: activeLanguage !== 'All' ? activeLanguage : undefined,
      year: activeYear !== 'All' ? activeYear : undefined,
    }
    const loader = activeGenre !== 'All'
      ? (type === 'Movie'
          ? cineflickApi.getMoviesByGenre(activeGenre, params)
          : cineflickApi.getSeriesByGenre(activeGenre, params))
      : (type === 'Movie'
          ? cineflickApi.getMovies(params)
          : cineflickApi.getSeries(params))
    loader
      .then((res) => {
        if (!cancelled && Array.isArray(res)) {
          setRemoteState({ key: filterKey, items: res })
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [activeGenre, activeLanguage, activeYear, filterKey, profileId, type])

  const languageOptions = useMemo(() => {
    const seen = new Map()
    for (const lang of DEFAULT_LANGUAGES) {
      seen.set(lang.toLowerCase(), lang)
    }
    items.forEach((media) => {
      if (media.originalLanguage) {
        const clean = media.originalLanguage.trim()
        if (clean && !seen.has(clean.toLowerCase())) seen.set(clean.toLowerCase(), clean)
      }
      ;(media.languages || []).forEach((l) => {
        const clean = String(l || '').trim()
        if (clean && !seen.has(clean.toLowerCase())) seen.set(clean.toLowerCase(), clean)
      })
    })
    return ['All', ...seen.values()]
  }, [items])

  const yearOptions = useMemo(() => {
    const currentYear = new Date().getFullYear()
    const yearSet = new Set(Array.from({ length: 15 }, (_, idx) => currentYear - idx))
    items.forEach((m) => {
      if (Number.isFinite(Number(m.year)) && Number(m.year) > 0) {
        yearSet.add(Number(m.year))
      }
    })
    const years = [...yearSet].sort((a, b) => b - a)
    return ['All', ...years.map(String)]
  }, [items])

  const filteredItems = useMemo(() => {
    const source = remoteState.key === filterKey && Array.isArray(remoteState.items)
      ? remoteState.items
      : items
    return source.filter((media) => {
      const matchGenre = activeGenre === 'All' || (media.genre || '').toLowerCase() === activeGenre.toLowerCase()
      const matchLang = activeLanguage === 'All'
        || (media.originalLanguage || '').toLowerCase() === activeLanguage.toLowerCase()
        || (media.languages || []).some((l) => l.toLowerCase() === activeLanguage.toLowerCase())
      const matchYear = activeYear === 'All' || String(media.year) === activeYear
      return matchGenre && matchLang && matchYear
    })
  }, [activeGenre, activeLanguage, activeYear, filterKey, items, remoteState])

  const spotlight = useMemo(() => {
    const pool = filteredItems.length > 0 ? filteredItems : items
    if (!pool.length) return null
    return [...pool].sort((a, b) => (Number(b.rating) || 0) - (Number(a.rating) || 0))[0]
  }, [filteredItems, items])

  const topPicks = useMemo(
    () => [...filteredItems].sort((a, b) => (Number(b.rating) || 0) - (Number(a.rating) || 0)).slice(0, 12),
    [filteredItems],
  )

  const hasFilters = activeGenre !== 'All' || activeLanguage !== 'All' || activeYear !== 'All'
  const spotlightFav = spotlight ? favorites.includes(spotlight.id) : false

  return (
    <div className="mx-auto w-full max-w-[1440px]">
      <PageHeader title={pageTitle} icon={icon} />

      {/* Hotstar Category Spotlight Banner */}
      {spotlight && (
        <section className="relative mb-8 overflow-hidden rounded-2xl border border-white/[0.08] bg-[#16181f] shadow-2xl shadow-black/60">
          <div className="relative flex min-h-[280px] items-end sm:min-h-[340px]">
            {(spotlight.backdropUrl || spotlight.image) && (
              <img
                alt={spotlight.title}
                className="absolute inset-0 h-full w-full object-cover object-[center_24%]"
                src={spotlight.backdropUrl || spotlight.image}
              />
            )}
            <div
              aria-hidden="true"
              className="absolute inset-0"
              style={{
                background:
                  'linear-gradient(90deg, #0f1014 0%, rgba(15,16,20,0.88) 38%, rgba(15,16,20,0.35) 75%, rgba(15,16,20,0.1) 100%)',
              }}
            />
            <div
              aria-hidden="true"
              className="absolute inset-0"
              style={{
                background: 'linear-gradient(0deg, #0f1014 0%, rgba(15,16,20,0.5) 40%, transparent 100%)',
              }}
            />

            <div className="relative z-10 max-w-xl p-6 sm:p-9">
              <div className="mb-2 flex flex-wrap items-center gap-2">
                <span className="text-[11px] font-bold uppercase tracking-[0.2em] text-[#38bdf8]">
                  Top {type === 'Movie' ? 'Movie' : 'Series'} Spotlight
                </span>
                {spotlight.originalResolution && (
                  <span className="rounded bg-white/15 px-1.5 py-0.5 text-[10px] font-bold text-white">
                    {spotlight.originalResolution}
                  </span>
                )}
              </div>
              <h2 className="text-3xl font-black tracking-tight text-white sm:text-4xl">
                {spotlight.title}
              </h2>
              <div className="mt-2.5 flex flex-wrap items-center gap-x-2 text-xs font-semibold text-slate-200">
                {spotlight.year && <span>{spotlight.year}</span>}
                {spotlight.duration && (
                  <>
                    <span className="text-white/35">•</span>
                    <span>{formatDurationLabel(spotlight.duration)}</span>
                  </>
                )}
                {spotlight.genre && (
                  <>
                    <span className="text-white/35">•</span>
                    <span>{spotlight.genre}</span>
                  </>
                )}
                {spotlight.rating && (
                  <>
                    <span className="text-white/35">•</span>
                    <span className="inline-flex items-center gap-1 text-amber-300">
                      <Icon className="h-3.5 w-3.5 fill-amber-300 text-amber-300" name="star" />
                      {spotlight.rating}
                    </span>
                  </>
                )}
              </div>
              {spotlight.description && (
                <p className="mt-2.5 line-clamp-2 text-xs leading-5 text-slate-300 sm:text-sm">
                  {spotlight.description}
                </p>
              )}
              <div className="mt-5 flex flex-wrap items-center gap-2.5">
                <button
                  className="flex h-11 items-center gap-2 rounded-xl bg-gradient-to-r from-[#ef4444] to-[#dc2626] px-6 text-xs font-bold text-white shadow-lg shadow-red-900/30 transition hover:from-[#f87171] hover:to-[#ef4444]"
                  onClick={() => (onPlay ? onPlay(spotlight) : onSelect(spotlight))}
                  type="button"
                >
                  <Icon className="h-4 w-4" name="play" />
                  Watch Now
                </button>
                {onFavorite && (
                  <button
                    aria-label={spotlightFav ? 'In Watchlist' : 'Add to Watchlist'}
                    className={`grid h-11 w-11 place-items-center rounded-xl backdrop-blur transition ${
                      spotlightFav
                        ? 'bg-[#ef4444]/35 text-[#fecaca] ring-1 ring-[#f87171]/70'
                        : 'bg-white/[0.12] text-white hover:bg-white/[0.22]'
                    }`}
                    onClick={() => onFavorite(spotlight.id)}
                    type="button"
                  >
                    <Icon className="h-4 w-4" name={spotlightFav ? 'check' : 'plus'} />
                  </button>
                )}
                <button
                  className="flex h-11 items-center gap-1.5 rounded-xl bg-white/[0.1] px-4 text-xs font-semibold text-white backdrop-blur transition hover:bg-white/[0.2]"
                  onClick={() => onSelect(spotlight)}
                  type="button"
                >
                  <Icon className="h-4 w-4" name="info" />
                  Details
                </button>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* Hotstar Filter Bar */}
      <div className="mb-7 flex flex-wrap items-center justify-between gap-3">
        <div className="min-w-0 flex-1">
          <GenrePills active={activeGenre} onChange={setActiveGenre} />
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select
            aria-label="Filter by language"
            className="h-9 rounded-full border border-white/10 bg-[#16181f] px-3.5 text-xs font-semibold text-slate-200 outline-none focus:border-[#ef4444]"
            onChange={(e) => setActiveLanguage(e.target.value)}
            value={activeLanguage}
          >
            {languageOptions.map((lang) => (
              <option key={lang} value={lang}>
                {lang === 'All' ? 'All Languages' : lang}
              </option>
            ))}
          </select>
          <select
            aria-label="Filter by release year"
            className="h-9 rounded-full border border-white/10 bg-[#16181f] px-3.5 text-xs font-semibold text-slate-200 outline-none focus:border-[#ef4444]"
            onChange={(e) => setActiveYear(e.target.value)}
            value={activeYear}
          >
            {yearOptions.map((yr) => (
              <option key={yr} value={yr}>
                {yr === 'All' ? 'All Years' : yr}
              </option>
            ))}
          </select>
          {hasFilters && (
            <button
              className="px-2 text-xs font-semibold text-[#38bdf8] hover:text-white"
              onClick={() => {
                setActiveGenre('All')
                setActiveLanguage('All')
                setActiveYear('All')
              }}
              type="button"
            >
              Reset
            </button>
          )}
        </div>
      </div>

      {topPicks.length > 0 && !hasFilters && (
        <ContentRow
          favorites={favorites}
          items={topPicks}
          onFavorite={onFavorite}
          onPlay={onPlay}
          onSelect={onSelect}
          ottStyle
          title={`Top Rated ${pageTitle}`}
        />
      )}

      {/* Full Browse Grid */}
      <section className="mb-10">
        <div className="mb-4 flex items-baseline justify-between gap-4">
          <h2 className="text-[18px] font-bold tracking-tight text-white sm:text-[21px]">
            All {pageTitle}
          </h2>
          <span className="text-xs text-slate-400">{filteredItems.length} titles</span>
        </div>

        {filteredItems.length > 0 ? (
          <div className="grid grid-cols-2 gap-3.5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6">
            {filteredItems.map((media) => (
              <MediaCard
                fluid
                isFavorite={favorites.includes(media.id)}
                key={media.id}
                media={media}
                onFavorite={onFavorite ? () => onFavorite(media.id) : undefined}
                onPlay={onPlay ? () => onPlay(media) : undefined}
                onSelect={() => onSelect(media)}
                ottStyle
              />
            ))}
          </div>
        ) : (
          <div className="grid min-h-40 place-items-center rounded-2xl border border-dashed border-white/10 bg-[#16181f]/60 px-5 text-center text-sm text-slate-500">
            {items.length === 0
              ? (type === 'Movie' ? 'No movies available yet.' : 'No series available yet.')
              : `No ${pageTitle.toLowerCase()} found for the selected filters.`}
          </div>
        )}
      </section>
    </div>
  )
}

export default CatalogBrowsePage
