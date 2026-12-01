import { useEffect, useMemo, useRef, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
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

function getEffectiveTopScore(media, userRatings) {
  const stars = userRatings?.[media.id]
  if (stars > 0) {
    if (stars === 5) return 10
    if (stars === 4) return 9.5
    if (stars === 3) return 7.5
    if (stars === 2) return 4
    return 2
  }
  return Number(media.rating) || 0
}

function isGoodTrendingTitle(media, userRatings) {
  const stars = userRatings?.[media.id]
  if (stars > 0) return stars >= 4 || (stars === 3 && (Number(media.rating) || 0) >= 8.0)
  return (Number(media.rating) || 0) >= 8.0
}

function matchesGenre(media, genre) {
  if (!genre || genre === 'All') return true
  const target = genre.toLowerCase()
  if (media?.genre?.toLowerCase() === target) return true
  return Array.isArray(media?.tags) && media.tags.some((tag) => tag.toLowerCase() === target)
}

function HomePage({ profileId = 'Person', catalog, featuredTitles, extraTitles = [], continueWatching: continueWatchingProp, trending: trendingProp, plans, subscription, favorites, watchCounts, userRatings = {}, onFavorite, onSelect, onPlay, onSubscribe, onSeeAll }) {
  const [activeGenre, setActiveGenre] = useState('All')
  const [remoteGenreState, setRemoteGenreState] = useState({ key: '', items: null, home: null })
  const topTenRef = useRef(null)
  const isGenreFiltered = activeGenre !== 'All'
  const genreKey = `${profileId}|${activeGenre}`

  useEffect(() => {
    let cancelled = false
    Promise.all([
      cineflickApi.getByGenre(activeGenre, { profileId }),
      cineflickApi.getHomeFeed(profileId, activeGenre),
    ])
      .then(([genreItems, homeFeed]) => {
        if (!cancelled) {
          setRemoteGenreState({
            key: genreKey,
            items: Array.isArray(genreItems) ? genreItems : null,
            home: homeFeed || null,
          })
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [activeGenre, genreKey, profileId])

  const activeGenreMeta = genres.find((g) => g.label.toLowerCase() === activeGenre.toLowerCase())
  const activeRemote = remoteGenreState.key === genreKey ? remoteGenreState : null
  const baseContinueWatching = activeRemote?.home?.continueWatching ?? continueWatchingProp ?? catalog.filter((media) => media.progress > 0)
  const continueWatching = baseContinueWatching.filter((media) => matchesGenre(media, activeGenre))
  const topRatedPool = useMemo(() => {
    const map = new Map()
    for (const item of [...catalog, ...featuredTitles, ...extraTitles]) {
      if (item?.id && !map.has(item.id)) map.set(item.id, item)
    }
    return Array.from(map.values())
  }, [catalog, extraTitles, featuredTitles])
  const activeGenreItems = useMemo(() => {
    if (!isGenreFiltered) return []
    if (Array.isArray(activeRemote?.items)) return activeRemote.items
    return topRatedPool.filter((media) => matchesGenre(media, activeGenre))
  }, [activeGenre, activeRemote, isGenreFiltered, topRatedPool])
  const mostWatched = topRatedPool
    .filter((media) => (watchCounts[media.id] || 0) > 1 && matchesGenre(media, activeGenre))
    .sort((a, b) => (watchCounts[b.id] || 0) - (watchCounts[a.id] || 0))
  const trending = useMemo(() => {
    if (!isGenreFiltered && Array.isArray(trendingProp) && trendingProp.length > 0) {
      return trendingProp
    }
    const trendingRank = new Map((trendingProp || []).map((item, idx) => [item.id, idx]))
    return topRatedPool
      .filter((media) => matchesGenre(media, activeGenre))
      .sort((a, b) => {
        const aRank = trendingRank.has(a.id) ? 1000 - trendingRank.get(a.id) : 0
        const bRank = trendingRank.has(b.id) ? 1000 - trendingRank.get(b.id) : 0
        const aTier = isGoodTrendingTitle(a, userRatings) ? ((watchCounts[a.id] || 0) > 0 || aRank > 0 ? 2 : 1) : 0
        const bTier = isGoodTrendingTitle(b, userRatings) ? ((watchCounts[b.id] || 0) > 0 || bRank > 0 ? 2 : 1) : 0
        if (bTier !== aTier) return bTier - aTier
        const aScore = aRank + (watchCounts[a.id] || 0) * 100 + getEffectiveTopScore(a, userRatings)
        const bScore = bRank + (watchCounts[b.id] || 0) * 100 + getEffectiveTopScore(b, userRatings)
        return bScore - aScore
      })
  }, [activeGenre, isGenreFiltered, topRatedPool, trendingProp, userRatings, watchCounts])
  const topRated = topRatedPool
    .filter((media) => matchesGenre(media, activeGenre))
    .sort((a, b) => {
      const diff = getEffectiveTopScore(b, userRatings) - getEffectiveTopScore(a, userRatings)
      return diff !== 0 ? diff : (Number(b.rating) || 0) - (Number(a.rating) || 0)
    })
    .slice(0, 5)
  const topTenSource = isGenreFiltered ? topRatedPool : catalog
  const topTenMovies = topTenSource
    .filter((media) => media.type === 'Movie' && matchesGenre(media, activeGenre))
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

      {isGenreFiltered && (
        <ContentRow
          title={activeGenre}
          emoji={activeGenreMeta?.emoji}
          description={`Popular ${activeGenre.toLowerCase()} movies and shows`}
          items={activeGenreItems}
          emptyMessage={`More ${activeGenre.toLowerCase()} titles coming soon.`}
          {...sharedRowProps}
        />
      )}

      {(!isGenreFiltered || continueWatching.length > 0) && (
        <ContentRow
          title="Continue Watching"
          emoji="▶️"
          description="Pick up where you left off"
          items={continueWatching}
          emptyMessage="Start watching something to see it here."
          {...sharedRowProps}
          onSelect={onPlay || onSelect}
        />
      )}
      {(!isGenreFiltered || mostWatched.length > 0) && (
        <ContentRow
          title="Most Watched on This Profile"
          emoji="📊"
          description="Your most-played movies and series"
          items={mostWatched}
          emptyMessage="Play a movie or series to build this profile’s Most Watched list."
          {...sharedRowProps}
        />
      )}
      {(!isGenreFiltered || trending.length > 0) && (
        <ContentRow
          title="Trending Now"
          emoji="🔥"
          description="What everyone is watching"
          items={trending.slice(0, 8)}
          seeAllLabel="See All →"
          onSeeAll={() => onSeeAll?.('Movies')}
          {...sharedRowProps}
        />
      )}
      {(!isGenreFiltered || topTenMovies.length > 0) && (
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
              {media.image ? (
                <img
                  alt={media.title}
                  className="absolute right-2 top-1 z-10 h-[185px] w-[130px] rounded-md border border-white/10 object-cover shadow-xl shadow-black/50 transition duration-300 group-hover:-translate-y-1 group-hover:scale-[1.03] sm:right-3 sm:w-[140px]"
                  loading="lazy"
                  src={media.image}
                />
              ) : (
                <div className="absolute right-2 top-1 z-10 flex h-[185px] w-[130px] items-center justify-center rounded-md border border-white/10 bg-slate-800 px-2 text-center text-[11px] font-bold text-slate-300 sm:right-3 sm:w-[140px]">
                  {media.title}
                </div>
              )}
              <span className="absolute bottom-2 right-2 z-20 rounded-sm bg-red-600 px-2 py-1 text-[9px] font-extrabold text-white sm:right-3">
                Recently added
              </span>
            </button>
          ))}
        </div>
      </section>
      )}
      {(!isGenreFiltered || topRated.length > 0) && (
        <ContentRow
          title="Top Rated"
          emoji="⭐"
          description="Highest rated on Cineflick"
          items={topRated}
          {...sharedRowProps}
        />
      )}
      {!isGenreFiltered && genres.map(({ label, emoji }) => (
        <ContentRow
          key={label}
          title={label}
          emoji={emoji}
          description={`Popular ${label.toLowerCase()} movies and shows`}
          items={catalog.filter((media) => matchesGenre(media, label))}
          emptyMessage={`More ${label.toLowerCase()} titles coming soon.`}
          {...sharedRowProps}
        />
      ))}
      <SubscriptionPlans plans={plans} activeSubscription={subscription} onSubscribe={onSubscribe} />
    </>
  )
}

export default HomePage
