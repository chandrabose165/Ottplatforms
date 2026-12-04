                                                                      import { useRef } from 'react'
import Icon from './Icon.jsx'
import MediaCard from './MediaCard.jsx'

function ContentRow({
  title,
  emoji,
  description,
  items = [],
  favorites = [],
  onFavorite,
  onSelect,
  onPlay,
  onSeeAll,
  emptyMessage,
  seeAllLabel,
  variant = 'portrait',
  hideEmoji = false,
  ottStyle = false,
}) {
  const rowRef = useRef(null)

  function scrollRow(direction) {
    const row = rowRef.current
    if (!row) return
    const firstCard = row.firstElementChild
    if (!firstCard) return
    const gap = Number.parseFloat(window.getComputedStyle(row).columnGap) || 0
    row.scrollBy({
      left: direction * (firstCard.getBoundingClientRect().width + gap),
      behavior: 'smooth',
    })
  }

  return (
    <section className={`group/row ${ottStyle ? 'mb-8 sm:mb-10' : 'mb-10'}`}>
      {/* Row header */}
      <div className="mb-3 flex items-end justify-between gap-4">
        <div>
          <h2
            className={`flex items-center gap-2 font-bold tracking-tight text-white ${
              ottStyle ? 'text-[18px] sm:text-[21px]' : 'text-lg sm:text-xl'
            }`}
          >
            {!hideEmoji && !ottStyle && emoji && <span>{emoji}</span>}
            {title}
          </h2>
          {!ottStyle && description && (
            <p className="mt-0.5 text-xs text-slate-400">{description}</p>
          )}
        </div>
        {items.length > 0 && onSeeAll && (
          <button
            className={`group flex shrink-0 items-center gap-1 text-xs font-semibold transition ${
              ottStyle
                ? 'text-slate-400 hover:text-white'
                : 'text-[#38bdf8] hover:text-[#7dd3fc]'
            }`}
            onClick={onSeeAll}
            type="button"
          >
            {seeAllLabel || 'View All'}
            <Icon className="h-3.5 w-3.5 transition group-hover:translate-x-0.5" name="chevronRight" />
          </button>
        )}
      </div>

      {/* Cards carousel */}
      {items.length > 0 ? (
        <div className="relative">
          <button
            aria-label={`Scroll ${title} left`}
            className={`absolute left-0 top-0 bottom-2 z-30 hidden w-12 items-center justify-center text-white opacity-0 transition group-hover/row:opacity-100 md:flex ${
              ottStyle
                ? 'bg-gradient-to-r from-[#0f1014]/90 via-[#0f1014]/55 to-transparent'
                : 'rounded-full border border-white/15 bg-[#0f1014]/85 h-10 w-10 top-[38%] -left-2 -translate-y-1/2 backdrop-blur-md'
            }`}
            onClick={() => scrollRow(-1)}
            type="button"
          >
            <Icon className="h-6 w-6" name="chevronLeft" />
          </button>

          <div
            aria-label={`${title} titles`}
            className={`hotstar-scroll-hide -mx-1 -my-4 flex snap-x snap-proximity overflow-x-auto scroll-smooth px-1 py-5 ${
              ottStyle ? 'gap-2.5 sm:gap-3.5' : 'gap-3.5 sm:gap-4'
            }`}
            ref={rowRef}
            tabIndex={0}
          >
            {items.map((media) => (
              <MediaCard
                isFavorite={favorites.includes(media.id)}
                key={media.id}
                media={media}
                onFavorite={onFavorite ? () => onFavorite(media.id) : undefined}
                onSelect={() => onSelect(media)}
                onPlay={onPlay ? () => onPlay(media) : undefined}
                ottStyle={ottStyle}
                variant={variant}
              />
            ))}
          </div>

          <button
            aria-label={`Scroll ${title} right`}
            className={`absolute right-0 top-0 bottom-2 z-30 hidden w-12 items-center justify-center text-white opacity-0 transition group-hover/row:opacity-100 md:flex ${
              ottStyle
                ? 'bg-gradient-to-l from-[#0f1014]/90 via-[#0f1014]/55 to-transparent'
                : 'rounded-full border border-white/15 bg-[#0f1014]/85 h-10 w-10 top-[38%] -right-2 -translate-y-1/2 backdrop-blur-md'
            }`}
            onClick={() => scrollRow(1)}
            type="button"
          >
            <Icon className="h-6 w-6" name="chevronRight" />
          </button>
        </div>
      ) : (
        <div className="grid min-h-36 place-items-center rounded-2xl border border-dashed border-white/10 bg-[#16181f]/60 px-5 text-center text-sm text-slate-500">
          {emptyMessage || 'No titles here yet.'}
        </div>
      )}
    </section>
  )
}

export default ContentRow
