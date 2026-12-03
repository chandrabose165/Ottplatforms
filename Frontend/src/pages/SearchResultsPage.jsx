import Icon from '../components/Icon.jsx'
import MediaCard from '../components/MediaCard.jsx'

const TYPE_OPTIONS = ['All', 'Movie', 'Series']
const GENRE_OPTIONS = ['All', 'Action', 'Comedy', 'Thriller', 'Drama', 'Romance', 'Horror', 'Sci-fi', 'Documentary']

function SearchResultsPage({
  query,
  onSearch,
  filters,
  onFiltersChange,
  items,
  trending = [],
  favorites = [],
  onFavorite,
  onSelect,
  onPlay,
  onClose,
}) {
  const trimmed = query.trim()
  const hasFilters = Object.values(filters || {}).some((value) => value !== 'All')
  const showResults = Boolean(trimmed || hasFilters)
  const displayItems = showResults ? items : trending.slice(0, 18)

  const popularQueries = ['Action', 'Thriller', 'Comedy', 'Sci-fi', 'Drama', 'Romance']

  function updateFilter(key, value) {
    onFiltersChange?.({ ...filters, [key]: value })
  }

  return (
    <section className="mx-auto w-full max-w-[1440px]">
      {/* Hotstar Full-Width Search Input Bar */}
      <div className="mb-6 flex items-center gap-3">
        <label className="flex h-14 flex-1 items-center gap-3.5 rounded-2xl border border-white/15 bg-[#16181f] px-5 shadow-xl shadow-black/40 transition focus-within:border-[#ef4444]/70">
          <Icon className="h-5 w-5 shrink-0 text-slate-400" name="search" />
          <input
            aria-label="Search movies, shows and more"
            autoFocus
            className="w-full min-w-0 bg-transparent text-base font-medium text-white placeholder-slate-400 outline-none sm:text-lg"
            onChange={(e) => onSearch?.(e.target.value)}
            placeholder="Movies, shows and more"
            type="search"
            value={query}
          />
          {query && (
            <button
              aria-label="Clear search"
              className="grid h-8 w-8 shrink-0 place-items-center rounded-full bg-white/10 text-slate-300 transition hover:bg-white/20 hover:text-white"
              onClick={() => onSearch?.('')}
              type="button"
            >
              <Icon className="h-4 w-4" name="close" />
            </button>
          )}
        </label>
        {onClose && (
          <button
            className="h-14 shrink-0 rounded-2xl border border-white/10 bg-[#16181f] px-5 text-xs font-bold text-slate-200 transition hover:border-white/25 hover:bg-white/10 hover:text-white"
            onClick={onClose}
            type="button"
          >
            Back
          </button>
        )}
      </div>

      {/* Inline Hotstar Search Filters */}
      <div className="mb-7 flex flex-wrap items-center justify-between gap-3">
        <div className="hotstar-scroll-hide flex items-center gap-2 overflow-x-auto pb-1">
          {TYPE_OPTIONS.map((typeOpt) => (
            <button
              className={`shrink-0 rounded-full border px-4 py-1.5 text-xs font-semibold transition ${
                filters?.type === typeOpt
                  ? 'border-[#f87171]/60 bg-gradient-to-r from-[#ef4444] to-[#dc2626] text-white shadow-md shadow-[#ef4444]/25'
                  : 'border-white/10 bg-white/[0.05] text-slate-300 hover:border-white/25 hover:text-white'
              }`}
              key={typeOpt}
              onClick={() => updateFilter('type', typeOpt)}
              type="button"
            >
              {typeOpt === 'All' ? 'All Titles' : `${typeOpt === 'Movie' ? 'Movies' : 'Web Series'}`}
            </button>
          ))}
          <span className="mx-1 h-4 w-px bg-white/10" />
          {GENRE_OPTIONS.map((genreOpt) => (
            <button
              className={`shrink-0 rounded-full border px-3.5 py-1.5 text-xs font-semibold transition ${
                filters?.genre === genreOpt
                  ? 'border-[#f87171]/60 bg-[#ef4444]/25 text-[#fecaca]'
                  : 'border-white/[0.08] bg-white/[0.03] text-slate-400 hover:border-white/20 hover:text-white'
              }`}
              key={genreOpt}
              onClick={() => updateFilter('genre', genreOpt)}
              type="button"
            >
              {genreOpt === 'All' ? 'All Genres' : genreOpt}
            </button>
          ))}
        </div>

        {hasFilters && (
          <button
            className="text-xs font-semibold text-[#38bdf8] transition hover:text-white"
            onClick={() => onFiltersChange?.({ type: 'All', genre: 'All', language: 'All' })}
            type="button"
          >
            Reset Filters
          </button>
        )}
      </div>

      {/* Popular Searches Quick Chips when query is empty */}
      {!showResults && (
        <div className="mb-8">
          <p className="mb-3 text-xs font-bold uppercase tracking-[0.18em] text-slate-400">
            Trending Searches
          </p>
          <div className="flex flex-wrap gap-2">
            {popularQueries.map((term) => (
              <button
                className="inline-flex items-center gap-1.5 rounded-full border border-white/10 bg-[#16181f] px-4 py-2 text-xs font-semibold text-slate-200 transition hover:border-[#ef4444]/50 hover:bg-[#1b1f2a] hover:text-white"
                key={term}
                onClick={() => onSearch?.(term)}
                type="button"
              >
                <Icon className="h-3.5 w-3.5 text-[#ef4444]" name="trendingUp" />
                {term}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Results Header */}
      <div className="mb-4 flex items-baseline justify-between gap-4">
        <h1 className="text-[19px] font-bold tracking-tight text-white sm:text-[22px]">
          {showResults ? (
            trimmed
              ? <>Top Results for <span className="text-[#ef4444]">"{trimmed}"</span></>
              : 'Filtered Results'
          ) : (
            'Trending in India'
          )}
        </h1>
        {showResults && (
          <span className="text-xs font-medium text-slate-400">{displayItems.length} titles found</span>
        )}
      </div>

      {/* Responsive Hotstar Poster Grid */}
      {displayItems.length > 0 ? (
        <div className="grid grid-cols-2 gap-3.5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6">
          {displayItems.map((media) => (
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
        <div className="grid min-h-60 place-items-center rounded-2xl border border-dashed border-white/10 bg-[#16181f]/60 p-8 text-center">
          <div>
            <p className="text-base font-bold text-white">No matches found</p>
            <p className="mt-1 text-xs text-slate-400">
              {trimmed
                ? `We couldn't find anything matching "${trimmed}". Try another title, genre, or language.`
                : 'No titles match the selected filters.'}
            </p>
          </div>
        </div>
      )}
    </section>
  )
}

export default SearchResultsPage
