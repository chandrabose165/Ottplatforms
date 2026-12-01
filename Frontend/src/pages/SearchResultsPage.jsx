import ContentRow from '../components/ContentRow.jsx'

function SearchResultsPage({ query, filters, items, favorites, onFavorite, onSelect }) {
  const activeFilters = Object.entries(filters)
    .filter(([, value]) => value !== 'All')
    .map(([key, value]) => `${key === 'type' ? 'Type' : key === 'genre' ? 'Genre' : 'Language'}: ${value}`)

  return (
    <>
      <div className="mb-6">
        <h1 className="text-xl font-bold text-white">
          {query.trim()
            ? <>Search results for <span className="text-blue-400">"{query}"</span></>
            : 'Filtered titles'}
        </h1>
        <div className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1">
          <p className="text-sm text-slate-500">{items.length} titles found</p>
          {activeFilters.map((filter) => (
            <span className="text-[11px] text-slate-400" key={filter}>{filter}</span>
          ))}
        </div>
      </div>
      <ContentRow
        title="Results"
        items={items}
        emptyMessage={query.trim() ? `No results for "${query}"` : 'No titles match the selected filters.'}
        favorites={favorites}
        onFavorite={onFavorite}
        onSelect={onSelect}
      />
    </>
  )
}

export default SearchResultsPage
