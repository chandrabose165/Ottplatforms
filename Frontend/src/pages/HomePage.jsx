import { useMemo, useRef, useState } from 'react'
import ContentRow from '../components/ContentRow.jsx'
import GenrePills from '../components/GenrePills.jsx'
import HeroBanner from '../components/HeroBanner.jsx'
import SubscriptionPlans from '../components/SubscriptionPlans.jsx'

const genres = [
  { label: 'Action', emoji: '💥' },
  { label: 'Romance', emoji: '💕' },
  { label: 'Horror', emoji: '👻' },
  { label: 'Drama', emoji: '🎭' },
  { label: 'Sci-fi', emoji: '🚀' },
  { label: 'Documentary', emoji: '🎬' },
  { label: 'Thriller', emoji: '🔪' },
]

function HomePage({ catalog, featuredTitles, favorites, watchCounts, onFavorite, onSelect, onPlay }) {
  const [activeGenre, setActiveGenre] = useState('All')
  const topTenRef = useRef(null)
  const visibleCatalog = useMemo(
    () => catalog.filter((media) =>
      activeGenre === 'All' || media.genre.toLowerCase() === activeGenre.toLowerCase()
    ),
    [activeGenre, catalog],
  )
  const continueWatching = catalog.filter((media) => media.progress > 0)
  const mostWatched = catalog
    .filter((media) => watchCounts[media.id] > 0)
    .sort((a, b) => watchCounts[b.id] - watchCounts[a.id])
  const trending = visibleCatalog.filter((media) => media.progress === 0)
  const topRated = [...catalog].sort((a, b) => Number(b.rating) - Number(a.rating)).slice(0, 10)
  const topTenMovies = [...catalog]
    .filter((media) => media.type === 'Movie')
    .sort((a, b) => Number(b.rating) - Number(a.rating))
    .slice(0, 10)
  const sharedRowProps = { favorites, onFavorite, onSelect }

  function scrollTopTen(direction) {
    topTenRef.current?.scrollBy({ left: direction * 300, behavior: 'smooth' })
  }

  return (
    <>
      <HeroBanner
        slides={featuredTitles}
        favorites={favorites}
        onPlay={onPlay}
        onFavorite={onFavorite}
      />

      <div className="mb-6 mt-8">
        <GenrePills active={activeGenre} onChange={setActiveGenre} />
      </div>

      <ContentRow
        title="Continue Watching"
        emoji="▶️"
        description="Pick up where you left off"
        items={continueWatching}
        emptyMessage="Start watching something to see it here."
        {...sharedRowProps}
      />
      <ContentRow
        title="Most Watched on This Profile"
        emoji="📊"
        description="Your most-played movies and series"
        items={mostWatched}
        emptyMessage="Play a movie or series to build this profile’s Most Watched list."
        {...sharedRowProps}
      />
      <ContentRow
        title="Trending Now"
        emoji="🔥"
        description="What everyone is watching"
        items={trending.slice(0, 8)}
        seeAllLabel="See All →"
        {...sharedRowProps}
      />
      <section aria-labelledby="top-ten-heading" className="mb-10 overflow-hidden">
        <div className="mb-5 flex items-center justify-between gap-4">
          <div>
            <p className="mb-1 text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">
              Most watched
            </p>
            <h2 className="text-2xl font-black tracking-tight sm:text-3xl" id="top-ten-heading">
              Top 10 Movies Today
            </h2>
          </div>
          <div className="flex gap-2">
            {[-1, 1].map((direction) => (
              <button
                aria-label={direction < 0 ? 'Scroll top movies left' : 'Scroll top movies right'}
                className="grid h-9 w-9 place-items-center rounded-full border border-white/15 bg-white/[0.06] text-lg font-bold text-white transition hover:bg-white/15"
                key={direction}
                onClick={() => scrollTopTen(direction)}
                type="button"
              >
                {direction < 0 ? '‹' : '›'}
              </button>
            ))}
          </div>
        </div>

        <div
          className="flex gap-2 overflow-x-auto pb-5 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
          ref={topTenRef}
        >
          {topTenMovies.map((media, index) => (
            <button
              aria-label={`Number ${index + 1}: ${media.title}`}
              className="group relative h-[220px] w-[205px] shrink-0 overflow-hidden text-left sm:w-[225px]"
              key={media.id}
              onClick={() => onSelect(media)}
              type="button"
            >
              <span
                aria-hidden="true"
                className={`absolute bottom-[-20px] z-0 select-none font-black leading-none text-transparent drop-shadow-[0_3px_8px_rgba(0,0,0,0.8)] [-webkit-text-stroke:2px_#858585] transition-colors group-hover:[-webkit-text-stroke-color:#ef4444] ${
                  index === 9
                    ? 'left-[-4px] text-[118px] tracking-[-0.16em]'
                    : 'left-0 text-[138px] tracking-[-0.12em]'
                }`}
              >
                {index + 1}
              </span>
              <img
                alt={media.title}
                className="absolute right-2 top-1 z-10 h-[185px] w-[130px] rounded-md border border-white/10 object-cover shadow-xl shadow-black/50 transition duration-300 group-hover:-translate-y-1 group-hover:scale-[1.03] sm:right-3 sm:w-[140px]"
                loading="lazy"
                src={media.image}
              />
              <span className="absolute bottom-2 right-2 z-20 rounded-sm bg-red-600 px-2 py-1 text-[9px] font-extrabold text-white sm:right-3">
                Recently added
              </span>
            </button>
          ))}
        </div>
      </section>
      <ContentRow
        title="Top Rated"
        emoji="⭐"
        description="Highest rated on Cineflick"
        items={topRated.slice(0, 8)}
        {...sharedRowProps}
      />
      {genres.map(({ label, emoji }) => (
        <ContentRow
          key={label}
          title={label}
          emoji={emoji}
          description={`Popular ${label.toLowerCase()} movies and shows`}
          items={catalog.filter((media) => media.genre.toLowerCase() === label.toLowerCase())}
          emptyMessage={`More ${label.toLowerCase()} titles coming soon.`}
          {...sharedRowProps}
        />
      ))}
      <SubscriptionPlans />
    </>
  )
}

export default HomePage
