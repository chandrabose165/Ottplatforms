import { useEffect, useMemo, useRef, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import ContentRow from '../components/ContentRow.jsx'
import HeroBanner from '../components/HeroBanner.jsx'
import Icon from '../components/Icon.jsx'
import MediaCard from '../components/MediaCard.jsx'

const GENRE_RAILS = [
  { label: 'Action', title: 'Action', subtitle: 'High-octane thrills' },
  { label: 'Comedy', title: 'Comedy', subtitle: 'Laugh-out-loud picks' },
  { label: 'Thriller', title: 'Thriller', subtitle: 'Edge-of-your-seat' },
  { label: 'Drama', title: 'Drama', subtitle: 'Gripping stories' },
  { label: 'Romance', title: 'Romance', subtitle: 'Heartfelt classics' },
  { label: 'Horror', title: 'Horror', subtitle: 'Chills & scares' },
  { label: 'Sci-fi', title: 'Sci-fi', subtitle: 'Beyond reality' },
  { label: 'Documentary', title: 'Documentary', subtitle: 'Real stories' },
]

const LANGUAGE_SUBTITLES = {
  Hindi: 'हिन्दी',
  English: 'English',
  Telugu: 'తెలుగు',
  Tamil: 'தமிழ்',
  Kannada: 'ಕನ್ನಡ',
  Malayalam: 'മലയാളം',
  Bengali: 'বাংলা',
  Marathi: 'मराठी',
  Punjabi: 'ਪੰਜਾਬੀ',
  Gujarati: 'ગુજરાતી',
  Korean: '한국어',
  Japanese: '日本語',
  Spanish: 'Español',
}

const LANGUAGE_FEATURED_PEOPLE = {
  English: {
    name: 'Tom Cruise',
    image: 'https://thumb.wikimedia.org/wikipedia/commons/thumb/7/7d/Tom_Cruise-2428_%28cropped%29.jpg/500px-Tom_Cruise-2428_%28cropped%29.jpg',
    credit: 'Harald Krichel / WikiPortraits',
    license: 'CC BY-SA 4.0',
    licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0/',
    source: 'https://commons.wikimedia.org/wiki/File:Tom_Cruise-2428_(cropped).jpg',
  },
  Hindi: {
    name: 'Shah Rukh Khan',
    image: 'https://upload.wikimedia.org/wikipedia/commons/c/c1/Shah_Rukh_Khan_in_2023_%281%29.jpg',
    credit: 'Bollywood Hungama',
    license: 'CC BY 3.0',
    licenseUrl: 'https://creativecommons.org/licenses/by/3.0/',
    source: 'https://commons.wikimedia.org/wiki/File:Shah_Rukh_Khan_in_2023_(1).jpg',
  },
  Kannada: {
    name: 'Yash',
    image: 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcTFp67o0e0YOty-gjoyn16-YvfdFnr4S3juwCPw6cbpKQ&s=100',
    credit: 'Bollywood Hungama',
    license: 'CC BY 3.0',
    licenseUrl: 'https://creativecommons.org/licenses/by/3.0/',
    source: 'https://commons.wikimedia.org/wiki/File:Yash_Kannada_actor.jpg',
  },
  Tamil: {
    name: 'Rajinikanth',
    image: 'https://thumb.wikimedia.org/wikipedia/commons/thumb/9/9a/Rajinikanth_at_Inauguration_of_MGR_Statue_%28cropped%29.jpg/500px-Rajinikanth_at_Inauguration_of_MGR_Statue_%28cropped%29.jpg',
    credit: 'Dani Charles, Silverscreen Media',
    license: 'CC BY-SA 3.0',
    licenseUrl: 'https://creativecommons.org/licenses/by-sa/3.0/',
    source: 'https://commons.wikimedia.org/wiki/File:Rajinikanth_at_Inauguration_of_MGR_Statue_(cropped).jpg',
  },
  Punjabi: {
    name: 'Diljit Dosanjh',
    image: 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRKr6j2-cGHRxFEw-jkmVW3iWAL-S8mTI7yx_IfqrsMTQ&s=100',
    credit: 'Bollywood Hungama',
    license: 'CC BY 3.0',
    licenseUrl: 'https://creativecommons.org/licenses/by/3.0/',
    source: 'https://commons.wikimedia.org/wiki/File:Diljit_Dosanjh_at_Colors_Golden_Petal_Awards.jpg',
  },
  Gujarati: {
    name: 'Pratik Gandhi',
    image: 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcTFp67o0e0YOty-gjoyn16-YvfdFnr4S3juwCPw6cbpKQ&s=100',
    credit: 'Vandana Mindworkz',
    license: 'CC0',
    licenseUrl: 'https://creativecommons.org/publicdomain/zero/1.0/',
    source: 'https://commons.wikimedia.org/wiki/File:Pratik_Gandhi_%2724.jpg',
  },
}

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

function matchesLanguage(media, language) {
  if (!language || language === 'All') return true
  const target = language.toLowerCase()
  return Array.isArray(media?.languages) && media.languages.some((lang) => String(lang).toLowerCase() === target)
}

function HomePage({
  profileId = 'Person',
  catalog,
  featuredTitles,
  extraTitles = [],
  continueWatching: continueWatchingProp,
  trending: trendingProp,
  favorites,
  watchCounts,
  userRatings = {},
  onFavorite,
  onSelect,
  onPlay,
  onRemoveContinue,
  onSeeAll,
}) {
  const [activeGenre, setActiveGenre] = useState('All')
  const [activeLanguage, setActiveLanguage] = useState('All')
  const [remoteGenreState, setRemoteGenreState] = useState({ key: '', items: null, home: null })
  const topTenRef = useRef(null)
  const languagesRef = useRef(null)
  const genresRef = useRef(null)
  const isGenreFiltered = activeGenre !== 'All'
  const isFiltered = isGenreFiltered || activeLanguage !== 'All'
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

  const activeRemote = remoteGenreState.key === genreKey ? remoteGenreState : null
  const baseContinueWatching = useMemo(() => {
    const remoteList = activeRemote?.home?.continueWatching || []
    const liveList = Array.isArray(continueWatchingProp) ? continueWatchingProp : []
    if (liveList.length === 0) {
      return remoteList.length > 0 ? remoteList : catalog.filter((media) => media.progress > 0)
    }
    const merged = new Map()
    for (const item of liveList) {
      if (item?.id) merged.set(item.id, item)
    }
    for (const item of remoteList) {
      if (item?.id && !merged.has(item.id)) merged.set(item.id, item)
    }
    return Array.from(merged.values())
  }, [activeRemote?.home?.continueWatching, catalog, continueWatchingProp])
  const continueWatching = baseContinueWatching.filter(
    (media) =>
      Number(media.progress) > 0
      && Number(media.progress) < 95
      && matchesGenre(media, activeGenre)
      && matchesLanguage(media, activeLanguage),
  )

  const topRatedPool = useMemo(() => {
    const map = new Map()
    for (const item of [...catalog, ...featuredTitles, ...extraTitles]) {
      if (item?.id && !map.has(item.id)) map.set(item.id, item)
    }
    return Array.from(map.values())
  }, [catalog, extraTitles, featuredTitles])

  const filteredPool = useMemo(
    () => topRatedPool.filter((media) => matchesGenre(media, activeGenre) && matchesLanguage(media, activeLanguage)),
    [activeGenre, activeLanguage, topRatedPool],
  )

  const availableLanguages = useMemo(() => {
    const counts = new Map()
    for (const item of topRatedPool) {
      if (!Array.isArray(item?.languages)) continue
      for (const rawLang of item.languages) {
        const lang = String(rawLang || '').trim()
        if (!lang) continue
        counts.set(lang, (counts.get(lang) || 0) + 1)
      }
    }
    return Array.from(counts.entries())
      .sort((a, b) => b[1] - a[1])
      .map(([lang]) => lang)
  }, [topRatedPool])

  const languageTiles = useMemo(
    () => [...new Set([...availableLanguages, ...Object.keys(LANGUAGE_FEATURED_PEOPLE)])],
    [availableLanguages],
  )

  const languageArtworks = useMemo(() => {
    const artworkByLanguage = new Map()
    const popularTitles = [...topRatedPool].sort(
      (a, b) => (Number(b.rating) || 0) - (Number(a.rating) || 0),
    )
    for (const media of popularTitles) {
      const image = media.backdropUrl || media.image
      if (!image || !Array.isArray(media.languages)) continue
      for (const language of media.languages) {
        const label = String(language || '').trim()
        if (label && !artworkByLanguage.has(label)) {
          artworkByLanguage.set(label, { image, title: media.title })
        }
      }
    }
    return artworkByLanguage
  }, [topRatedPool])

  const activeGenreItems = useMemo(() => {
    if (!isFiltered) return []
    const base = isGenreFiltered && Array.isArray(activeRemote?.items)
      ? activeRemote.items
      : topRatedPool.filter((media) => matchesGenre(media, activeGenre))
    return base.filter((media) => matchesLanguage(media, activeLanguage))
  }, [activeGenre, activeLanguage, activeRemote, isFiltered, isGenreFiltered, topRatedPool])

  const trending = useMemo(() => {
    if (!isFiltered && Array.isArray(trendingProp) && trendingProp.length > 0) {
      return trendingProp
    }
    const trendingRank = new Map((trendingProp || []).map((item, idx) => [item.id, idx]))
    return [...filteredPool].sort((a, b) => {
      const aRank = trendingRank.has(a.id) ? 1000 - trendingRank.get(a.id) : 0
      const bRank = trendingRank.has(b.id) ? 1000 - trendingRank.get(b.id) : 0
      const aTier = isGoodTrendingTitle(a, userRatings) ? ((watchCounts[a.id] || 0) > 0 || aRank > 0 ? 2 : 1) : 0
      const bTier = isGoodTrendingTitle(b, userRatings) ? ((watchCounts[b.id] || 0) > 0 || bRank > 0 ? 2 : 1) : 0
      if (bTier !== aTier) return bTier - aTier
      const aScore = aRank + (watchCounts[a.id] || 0) * 100 + getEffectiveTopScore(a, userRatings)
      const bScore = bRank + (watchCounts[b.id] || 0) * 100 + getEffectiveTopScore(b, userRatings)
      return bScore - aScore
    })
  }, [filteredPool, isFiltered, trendingProp, userRatings, watchCounts])

  const latestReleases = useMemo(
    () =>
      [...filteredPool]
        .sort((a, b) => (Number(b.year) || 0) - (Number(a.year) || 0))
        .slice(0, 14),
    [filteredPool],
  )

  const newReleases = useMemo(
    () =>
      catalog
        .filter((media) => matchesGenre(media, activeGenre) && matchesLanguage(media, activeLanguage))
        .slice(0, 14),
    [activeGenre, activeLanguage, catalog],
  )

  const popularMovies = useMemo(
    () =>
      filteredPool
        .filter((media) => media.type === 'Movie')
        .sort((a, b) => {
          const watchDiff = (watchCounts[b.id] || 0) - (watchCounts[a.id] || 0)
          return watchDiff !== 0 ? watchDiff : getEffectiveTopScore(b, userRatings) - getEffectiveTopScore(a, userRatings)
        })
        .slice(0, 14),
    [filteredPool, userRatings, watchCounts],
  )

  const homeTheatreMovies = useMemo(
    () =>
      filteredPool
        .filter((media) => media.type === 'Movie')
        .sort((a, b) => getEffectiveTopScore(b, userRatings) - getEffectiveTopScore(a, userRatings))
        .slice(0, 14),
    [filteredPool, userRatings],
  )

  const popularShows = useMemo(
    () =>
      filteredPool
        .filter((media) => media.type === 'Series')
        .sort((a, b) => {
          const watchDiff = (watchCounts[b.id] || 0) - (watchCounts[a.id] || 0)
          return watchDiff !== 0 ? watchDiff : getEffectiveTopScore(b, userRatings) - getEffectiveTopScore(a, userRatings)
        })
        .slice(0, 14),
    [filteredPool, userRatings, watchCounts],
  )

  const recommendedForYou = useMemo(() => {
    const preferredGenres = new Set()
    const seedIds = new Set([
      ...(favorites || []),
      ...continueWatching.map((item) => item.id),
      ...Object.keys(watchCounts || {}).filter((id) => (watchCounts[id] || 0) > 0),
    ])
    for (const item of topRatedPool) {
      if (seedIds.has(item.id) && item.genre) {
        preferredGenres.add(item.genre.toLowerCase())
      }
    }
    if (preferredGenres.size === 0) {
      return [...filteredPool]
        .filter((media) => isGoodTrendingTitle(media, userRatings))
        .slice(0, 12)
    }
    return [...filteredPool]
      .filter((media) => media.genre && preferredGenres.has(media.genre.toLowerCase()))
      .sort((a, b) => getEffectiveTopScore(b, userRatings) - getEffectiveTopScore(a, userRatings))
      .slice(0, 12)
  }, [continueWatching, favorites, filteredPool, topRatedPool, userRatings, watchCounts])

  const myWatchlist = useMemo(
    () => topRatedPool.filter((media) => Array.isArray(favorites) && favorites.includes(media.id)),
    [favorites, topRatedPool],
  )

  const topTenSource = isFiltered ? topRatedPool : catalog
  const topTenMovies = topTenSource
    .filter((media) => media.type === 'Movie' && matchesGenre(media, activeGenre) && matchesLanguage(media, activeLanguage))
    .sort((a, b) => Number(b.rating) - Number(a.rating))
    .slice(0, 10)

  const sharedRowProps = { favorites, onFavorite, onSelect, onPlay, ottStyle: true, flushItems: true }

  function scrollContainer(ref, direction) {
    const row = ref.current
    if (!row) return
    row.scrollBy({ left: direction * Math.max(row.clientWidth * 0.8, 240), behavior: 'smooth' })
  }

  return (
    <div className="min-h-screen bg-[#0f1014] text-white">
      {/* Full-bleed edge-to-edge JioHotstar Hero Spotlight */}
      <HeroBanner
        favorites={favorites}
        onFavorite={onFavorite}
        onPlay={onPlay}
        onSelect={onSelect}
        slides={featuredTitles}
      />

      {/* Overlapping Content Shelves Container that glides over the sticky Hero */}
      <div className="relative z-20 -mt-16 pt-4">
        {continueWatching.length > 0 && (
          <div className="bg-[#16181f] px-4 sm:px-8 lg:pl-4 lg:pr-10" >
            <ContentRow
              items={continueWatching}
              onRemove={onRemoveContinue}
              onSeeAll={onSeeAll ? () => onSeeAll('Watch History') : undefined}
              seeAllLabel="View All"
              title="Continue Watching"
              variant="landscape"
              noBottomMargin
              {...sharedRowProps}
              onSelect={onPlay || onSelect}
            />
          </div>
        )}

        {latestReleases.length > 0 && (
          <div className="bg-[#16181f] px-4 pt-8 sm:px-8 lg:pl-4 lg:pr-10">
            <ContentRow
              items={latestReleases}
              onSeeAll={onSeeAll ? () => onSeeAll('Movies') : undefined}
              seeAllLabel="View All"
              title="Latest Releases"
              noBottomMargin
              {...sharedRowProps}
            />
          </div>
        )}

        <div className="bg-[#16181f] px-4 sm:px-8 lg:pl-4 lg:pr-10">

        {topTenMovies.length > 0 && (
          <section aria-labelledby="top-ten-heading" className="group/topten relative mb-10 pt-4">
            <div className="mb-3.5 flex items-center justify-between gap-4">
              <h2 className="text-[18px] font-bold tracking-tight text-white sm:text-[21px]" id="top-ten-heading">
                Top 10 Today
              </h2>
              <div className="flex gap-2">
                {[-1, 1].map((direction) => (
                  <button
                    aria-label={direction < 0 ? 'Scroll top 10 left' : 'Scroll top 10 right'}
                    className="grid h-8 w-8 place-items-center rounded-full border border-white/15 bg-white/[0.06] text-base font-bold text-white transition hover:border-[#38bdf8]/50 hover:bg-white/[0.14]"
                    key={direction}
                    onClick={() => scrollContainer(topTenRef, direction)}
                    type="button"
                  >
                    {direction < 0 ? '‹' : '›'}
                  </button>
                ))}
              </div>
            </div>

            <div
              aria-label="Top 10 titles"
              className="hotstar-scroll-hide -my-4 flex snap-x snap-proximity gap-4 overflow-x-auto overflow-y-hidden scroll-smooth px-4 py-5 sm:gap-5 sm:px-5"
              ref={topTenRef}
              tabIndex={0}
            >
              {topTenMovies.map((media, index) => {
                const isPremium = media.accessTier === 'PREMIUM' || media.subscriptionRequired
                return (
                  <button
                    aria-label={`Number ${index + 1}: ${media.title}`}
                    className="group relative h-[260px] w-[240px] shrink-0 snap-start overflow-visible text-left sm:h-[280px] sm:w-[260px]"
                    key={media.id}
                    onClick={() => onSelect(media)}
                    type="button"
                  >
                    <span
                      aria-hidden="true"
                      className={`absolute bottom-[-16px] z-0 select-none font-black leading-none text-transparent drop-shadow-[0_6px_16px_rgba(0,0,0,0.95)] [-webkit-text-stroke:2px_#64748b] transition-colors group-hover:[-webkit-text-stroke-color:#ef4444] ${
                        index === 9
                          ? 'left-[-4px] text-[130px] tracking-[-0.16em] sm:text-[140px]'
                          : 'left-0 text-[156px] tracking-[-0.12em] sm:text-[170px]'
                      }`}
                    >
                      {index + 1}
                    </span>
                    {media.image ? (
                      <img
                        alt={media.title}
                        className="absolute right-2 top-1 z-10 h-[230px] w-[160px] rounded-xl object-cover shadow-2xl shadow-black/70 transition duration-300 group-hover:-translate-y-1.5 group-hover:scale-[1.06] sm:right-3 sm:h-[250px] sm:w-[176px]"
                        loading="lazy"
                        src={media.image}
                      />
                    ) : (
                      <div className="absolute right-2 top-1 z-10 flex h-[230px] w-[160px] items-center justify-center rounded-xl bg-[#16181f] px-2 text-center text-[11px] font-bold text-slate-200 sm:right-3 sm:h-[250px] sm:w-[176px]">
                        {media.title}
                      </div>
                    )}
                    {isPremium && (
                      <span className="absolute right-3 top-2.5 z-20 inline-flex items-center gap-0.5 rounded bg-gradient-to-r from-amber-300 to-amber-500 px-1.5 py-0.5 text-[8px] font-extrabold uppercase tracking-wider text-slate-950 shadow sm:right-4">
                        <Icon className="h-2.5 w-2.5 text-slate-950" name="crown" />
                        Premium
                      </span>
                    )}
                  </button>
                )
              })}
            </div>
          </section>
        )}

        {trending.length > 0 && (
          <ContentRow
            items={trending.slice(0, 14)}
            onSeeAll={onSeeAll ? () => onSeeAll('Movies') : undefined}
            seeAllLabel="View All"
            title="Trending Now"
            {...sharedRowProps}
          />
        )}

        {popularShows.length > 0 && (
          <ContentRow
            items={popularShows}
            onSeeAll={onSeeAll ? () => onSeeAll('Series') : undefined}
            seeAllLabel="View All"
            title="Popular Shows"
            {...sharedRowProps}
          />
        )}

        {popularMovies.length > 0 && (
          <ContentRow
            items={popularMovies}
            onSeeAll={onSeeAll ? () => onSeeAll('Movies') : undefined}
            seeAllLabel="View All"
            title="Popular Movies"
            {...sharedRowProps}
          />
        )}

        {homeTheatreMovies.length > 0 && (
          <ContentRow
            items={homeTheatreMovies}
            onSeeAll={onSeeAll ? () => onSeeAll('Movies') : undefined}
            seeAllLabel="View All"
            title="Home Theatre"
            variant="landscape"
            {...sharedRowProps}
          />
        )}

        {recommendedForYou.length > 0 && (
          <ContentRow
            items={recommendedForYou}
            title="Recommended For You"
            {...sharedRowProps}
          />
        )}

        {/* JioHotstar Categories Hub: Popular Languages and Popular Genres */}
        <section className="mb-10 pt-2" id="home-categories">
          {languageTiles.length > 0 && (
            <div className="mb-8">
              <div className="mb-3 flex items-center justify-between gap-4">
                <h2 className="text-[18px] font-bold tracking-tight text-white sm:text-[21px]">
                  Popular Languages
                </h2>
                <div className="flex gap-2">
                  {[-1, 1].map((direction) => (
                    <button
                      aria-label={direction < 0 ? 'Scroll languages left' : 'Scroll languages right'}
                      className="grid h-8 w-8 place-items-center rounded-full border border-white/15 bg-white/[0.06] text-base font-bold text-white transition hover:border-white/30 hover:bg-white/[0.14]"
                      key={direction}
                      onClick={() => scrollContainer(languagesRef, direction)}
                      type="button"
                    >
                      {direction < 0 ? '‹' : '›'}
                    </button>
                  ))}
                </div>
              </div>
              <div
                className="hotstar-scroll-hide flex snap-x snap-proximity gap-3 overflow-x-auto pb-2"
                ref={languagesRef}
              >
                {languageTiles.map((lang) => {
                  const selected = activeLanguage === lang
                  const featuredPerson = LANGUAGE_FEATURED_PEOPLE[lang]
                  const image = featuredPerson?.image || languageArtworks.get(lang)?.image
                  return (
                    <div
                      className="group relative h-24 w-[176px] shrink-0 snap-start overflow-hidden rounded-xl transition-transform duration-300 hover:-translate-y-0.5 sm:h-28 sm:w-[200px]"
                      key={lang}
                    >
                      {image && (
                        <img
                          alt=""
                          className="absolute inset-0 h-full w-full object-cover object-[center_28%] transition-transform duration-500 group-hover:scale-[1.02]"
                          loading="lazy"
                          src={image}
                        />
                      )}
                      <span
                        aria-hidden="true"
                        className="absolute inset-0 z-0 bg-gradient-to-t from-[#0f1014]/95 via-[#0f1014]/55 to-[#0f1014]/10"
                      />
                      <button
                        aria-label={`Filter by ${lang}`}
                        aria-pressed={selected}
                        className={`absolute inset-0 z-10 flex flex-col justify-end rounded-xl border p-3.5 text-left transition-all duration-300 ${
                          selected
                            ? 'border-[#ef4444]/70 shadow-lg shadow-red-950/40'
                            : 'border-white/[0.08] hover:border-white/25'
                        }`}
                        onClick={() => setActiveLanguage(selected ? 'All' : lang)}
                        type="button"
                      >
                        <span className="text-[11px] font-semibold text-slate-300">
                          {LANGUAGE_SUBTITLES[lang] || 'Audio'}
                        </span>
                        <span className="mt-0.5 text-base font-extrabold tracking-tight text-white">
                          {lang}
                        </span>
                        {featuredPerson && (
                          <span className="mt-0.5 truncate text-[9px] font-medium text-slate-300">
                            {featuredPerson.name}
                          </span>
                        )}
                      </button>
                      {featuredPerson && (
                        <a
                          aria-label={`Photo credit for ${featuredPerson.name}: ${featuredPerson.credit}, ${featuredPerson.license}`}
                          className="absolute right-1.5 top-1.5 z-20 max-w-[90%] truncate rounded bg-black/75 px-1.5 py-1 text-[8px] font-medium text-white/90 opacity-0 transition-opacity group-hover:opacity-100 group-focus-within:opacity-100"
                          href={featuredPerson.source}
                          rel="noreferrer"
                          target="_blank"
                          title={`${featuredPerson.credit} · ${featuredPerson.license}`}
                        >
                          {featuredPerson.credit} · {featuredPerson.license}
                        </a>
                      )}
                    </div>
                  )
                })}
              </div>
            </div>
          )}

          <div className="mb-8">
            <div className="mb-3 flex items-center justify-between gap-4">
              <h2 className="text-[18px] font-bold tracking-tight text-white sm:text-[21px]">
                Popular Genres
              </h2>
              <div className="flex gap-2">
                {[-1, 1].map((direction) => (
                  <button
                    aria-label={direction < 0 ? 'Scroll genres left' : 'Scroll genres right'}
                    className="grid h-8 w-8 place-items-center rounded-full border border-white/15 bg-white/[0.06] text-base font-bold text-white transition hover:border-white/30 hover:bg-white/[0.14]"
                    key={direction}
                    onClick={() => scrollContainer(genresRef, direction)}
                    type="button"
                  >
                    {direction < 0 ? '‹' : '›'}
                  </button>
                ))}
              </div>
            </div>
            <div
              className="hotstar-scroll-hide flex snap-x snap-proximity gap-3 overflow-x-auto pb-2"
              ref={genresRef}
            >
              {GENRE_RAILS.map(({ label, title, subtitle }) => {
                const selected = activeGenre === label
                return (
                  <button
                    className={`group relative flex h-24 w-[176px] shrink-0 snap-start flex-col justify-end overflow-hidden rounded-xl border p-3.5 text-left transition-all duration-300 hover:-translate-y-0.5 sm:h-28 sm:w-[200px] ${
                      selected
                        ? 'border-[#ef4444]/70 bg-gradient-to-br from-[#7f1d1d]/70 via-[#1b1f2a] to-[#0f1014] shadow-lg shadow-red-950/40'
                        : 'border-white/[0.08] bg-gradient-to-br from-[#1b1f2a] via-[#16181f] to-[#0f1014] hover:border-white/25'
                    }`}
                    key={label}
                    onClick={() => setActiveGenre(selected ? 'All' : label)}
                    type="button"
                  >
                    <span className="text-[11px] font-medium text-slate-400">{subtitle}</span>
                    <span className="mt-0.5 text-base font-extrabold tracking-tight text-white">
                      {title}
                    </span>
                  </button>
                )
              })}
            </div>
          </div>

        </section>

        {isFiltered && (
          <section className="mb-10">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-[18px] font-bold tracking-tight text-white sm:text-[21px]">
                {activeGenre !== 'All'
                  ? `${activeGenre}${activeLanguage !== 'All' ? ` · ${activeLanguage}` : ''}`
                  : `${activeLanguage} Titles`}
              </h2>
              <span className="text-xs text-slate-400">{activeGenreItems.length} titles</span>
            </div>
            {activeGenreItems.length > 0 ? (
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6">
                {activeGenreItems.map((media) => (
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
              <div className="grid min-h-36 place-items-center rounded-2xl border border-dashed border-white/10 bg-[#16181f]/60 px-5 text-center text-sm text-slate-500">
                {`More ${activeGenre === 'All' ? '' : `${activeGenre.toLowerCase()} `}titles coming soon.`}
              </div>
            )}
          </section>
        )}

        {newReleases.length > 0 && (
          <ContentRow
            items={newReleases}
            onSeeAll={onSeeAll ? () => onSeeAll('Movies') : undefined}
            seeAllLabel="View All"
            title="New Releases"
            {...sharedRowProps}
          />
        )}

        {!isFiltered && GENRE_RAILS.map(({ label, title }) => {
          const genreItems = topRatedPool.filter((media) => matchesGenre(media, label))
          if (genreItems.length === 0) return null
          return (
            <ContentRow
              items={genreItems}
              key={label}
              onSeeAll={() => setActiveGenre(label)}
              seeAllLabel="View All"
              title={title}
              {...sharedRowProps}
            />
          )
        })}

        {myWatchlist.length > 0 && (
          <ContentRow
            items={myWatchlist}
            onSeeAll={onSeeAll ? () => onSeeAll('My Space') : undefined}
            seeAllLabel="My Space"
            title="My Watchlist"
            {...sharedRowProps}
          />
        )}

        {/* Explore Channels / Destinations */}
        <section className="mb-10 border-t border-white/[0.06] pt-8">
          <h2 className="mb-4 text-[18px] font-bold tracking-tight text-white sm:text-[21px]">
            Explore Channels &amp; Zones
          </h2>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            {[
              { label: 'Live TV', sub: '24×7 Live Channels', icon: 'live', nav: 'Live TV' },
              { label: 'Sports', sub: 'Live Cricket & Highlights', icon: 'sports', nav: 'Sports' },
              { label: 'Kids Zone', sub: 'Safe Animated Fun', icon: 'kids', nav: 'Kids' },
              { label: 'Cineflick Play', sub: 'Instant Games', icon: 'gamepad', nav: 'Games' },
            ].map((dest) => (
              <button
                className="group flex items-center gap-3 rounded-xl border border-white/[0.08] bg-[#16181f] p-4 text-left transition hover:border-[#ef4444]/50 hover:bg-[#1b1f2a]"
                key={dest.nav}
                onClick={() => onSeeAll?.(dest.nav)}
                type="button"
              >
                <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-white/[0.06] text-white transition group-hover:bg-[#ef4444] group-hover:text-white">
                  <Icon className="h-5 w-5" name={dest.icon} />
                </span>
                <div className="min-w-0">
                  <p className="truncate text-sm font-bold text-white">{dest.label}</p>
                  <p className="truncate text-[11px] text-slate-400">{dest.sub}</p>
                </div>
              </button>
            ))}
          </div>
        </section>

        {/* JioHotstar-style Dark Footer */}
        <footer className="mt-8 border-t border-white/[0.07] pb-6 pt-10 text-xs text-slate-400">
          <div className="grid gap-8 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <h3 className="mb-3 text-sm font-bold text-white">Company</h3>
              <ul className="space-y-2">
                <li>
                  <button className="transition hover:text-white" onClick={() => onSeeAll?.('Help & Support')} type="button">
                    About Us
                  </button>
                </li>
                <li>
                  <button className="transition hover:text-white" onClick={() => onSeeAll?.('Subscription')} type="button">
                    Plans &amp; Pricing
                  </button>
                </li>
              </ul>
            </div>
            <div>
              <h3 className="mb-3 text-sm font-bold text-white">View Website in</h3>
              <ul className="space-y-2">
                <li className="inline-flex items-center gap-1.5 text-slate-300">
                  <Icon className="h-3.5 w-3.5 text-[#38bdf8]" name="check" />
                  English
                </li>
              </ul>
            </div>
            <div>
              <h3 className="mb-3 text-sm font-bold text-white">Need Help?</h3>
              <ul className="space-y-2">
                <li>
                  <button className="transition hover:text-white" onClick={() => onSeeAll?.('Help & Support')} type="button">
                    Visit Help Center
                  </button>
                </li>
                <li>
                  <button className="transition hover:text-white" onClick={() => onSeeAll?.('Settings')} type="button">
                    Preferences &amp; Account
                  </button>
                </li>
              </ul>
            </div>
            <div>
              <h3 className="mb-3 text-sm font-bold text-white">My Space ({profileId})</h3>
              <ul className="space-y-2">
                <li>
                  <button className="transition hover:text-white" onClick={() => onSeeAll?.('Watch History')} type="button">
                    Watch History
                  </button>
                </li>
                <li>
                  <button className="transition hover:text-white" onClick={() => onSeeAll?.('Downloads')} type="button">
                    Offline Downloads
                  </button>
                </li>
              </ul>
            </div>
          </div>
          <div className="mt-8 flex flex-wrap items-center justify-between gap-4 border-t border-white/[0.05] pt-6 text-[11px] text-slate-500">
            <p>© {new Date().getFullYear()} Cineflick. All Rights Reserved.</p>
            <div className="flex items-center gap-4">
              <button className="hover:text-slate-300" onClick={() => onSeeAll?.('Help & Support')} type="button">
                Terms of Use
              </button>
              <button className="hover:text-slate-300" onClick={() => onSeeAll?.('Parental Controls')} type="button">
                Parental Controls
              </button>
            </div>
          </div>
        </footer>
        </div>
      </div>
    </div>
  )
}

export default HomePage
