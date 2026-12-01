import Icon from './Icon.jsx'
import MediaCard from './MediaCard.jsx'

function ContentRow({ title, emoji, description, items, favorites, onFavorite, onSelect, onSeeAll, emptyMessage, seeAllLabel }) {
  return (
    <section className="mb-10">
      {/* Row header */}
      <div className="mb-4 flex items-end justify-between gap-4">
        <div>
          <h2 className="flex items-center gap-2 text-base font-bold tracking-tight text-white sm:text-lg">
            {emoji && <span>{emoji}</span>}
            {title}
          </h2>
          {description && (
            <p className="mt-0.5 text-[11px] text-slate-500">{description}</p>
          )}
        </div>
        {items.length > 0 && (
          <button
            onClick={onSeeAll}
            type="button"
            className="group flex shrink-0 items-center gap-1 text-xs font-semibold text-blue-400 transition hover:text-blue-300"
          >
            {seeAllLabel || 'See All'}
            <Icon name="chevronRight" className="h-3.5 w-3.5 transition group-hover:translate-x-0.5" />
          </button>
        )}
      </div>

      {/* Cards */}
      {items.length > 0 ? (
        <div className="-mx-1 flex gap-4 overflow-x-auto px-1 pb-3 [scrollbar-color:#b91c1c_transparent] [scrollbar-width:thin]">
          {items.map((media) => (
            <MediaCard
              key={media.id}
              media={media}
              isFavorite={favorites.includes(media.id)}
              onFavorite={() => onFavorite(media.id)}
              onSelect={() => onSelect(media)}
            />
          ))}
        </div>
      ) : (
        <div className="grid min-h-40 place-items-center rounded-2xl border border-dashed border-white/10 bg-white/[0.02] px-5 text-center text-sm text-slate-600">
          {emptyMessage || 'No titles here yet.'}
        </div>
      )}
    </section>
  )
}

export default ContentRow
