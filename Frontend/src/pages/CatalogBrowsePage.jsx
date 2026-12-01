import { useEffect, useMemo, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import ContentRow from '../components/ContentRow.jsx'
import GenrePills from '../components/GenrePills.jsx'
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

function CatalogBrowsePage({ type, items, profileId = 'Person', favorites, onFavorite, onSelect }) {
  const [activeGenre, setActiveGenre] = useState('All')
  const [activeLanguage, setActiveLanguage] = useState('All')
  const [activeYear, setActiveYear] = useState('All')
  const [remoteState, setRemoteState] = useState({ key: '', items: null })

  const pageTitle = type === 'Movie' ? 'Movies' : 'Series'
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

  return (
    <>
      <PageHeader title={pageTitle} icon={icon} />
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <div className="min-w-0 flex-1">
          <GenrePills active={activeGenre} onChange={setActiveGenre} />
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select
            aria-label="Filter by language"
            className="h-9 rounded-full border border-white/10 bg-[#18181f] px-3.5 text-xs font-medium text-slate-300 outline-none focus:border-blue-500"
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
            className="h-9 rounded-full border border-white/10 bg-[#18181f] px-3.5 text-xs font-medium text-slate-300 outline-none focus:border-blue-500"
            onChange={(e) => setActiveYear(e.target.value)}
            value={activeYear}
          >
            {yearOptions.map((yr) => (
              <option key={yr} value={yr}>
                {yr === 'All' ? 'All Years' : yr}
              </option>
            ))}
          </select>
        </div>
      </div>
      <ContentRow
        title={`All ${pageTitle}`}
        items={filteredItems}
        emptyMessage={items.length === 0
          ? (type === 'Movie' ? 'No movies available yet.' : 'No series available yet.')
          : `No ${pageTitle.toLowerCase()} found for the selected filters.`}
        favorites={favorites}
        onFavorite={onFavorite}
        onSelect={onSelect}
      />
    </>
  )
}

export default CatalogBrowsePage
