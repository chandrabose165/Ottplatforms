import { useEffect, useMemo, useRef, useState } from 'react'
import { cineflickApi, getAuthToken, setAuthToken } from './api/cineflickApi.js'
import { DownloadsView, HelpSupportView, ParentalControlsView, WatchHistoryView } from './components/AccountViews.jsx'
import AuthPage from './components/AuthPage.jsx'
import AdminPage from './pages/AdminPage.jsx'
import ContentRow from './components/ContentRow.jsx'
import LandingPage from './components/LandingPage.jsx'
import MediaModal from './components/MediaModal.jsx'
import PageHeader from './components/PageHeader.jsx'
import SettingsPage from './components/SettingsPage.jsx'
import TopBar from './components/TopBar.jsx'
import VideoPlayer from './components/VideoPlayer.jsx'
import GamesPage from './pages/GamesPage.jsx'
import HomePage from './pages/HomePage.jsx'
import KidsPage from './pages/KidsPage.jsx'
import LiveTVPage from './pages/LiveTVPage.jsx'
import MoviesPage from './pages/MoviesPage.jsx'
import SearchResultsPage from './pages/SearchResultsPage.jsx'
import SeriesPage from './pages/SeriesPage.jsx'
import SportsPage from './pages/SportsPage.jsx'
import { catalog, featuredTitles, subscriptionPlans } from './data/catalog.js'

const subscriptionPlanKey = 'cineflick.subscriptionPlan'
const subscriptionExpiryKey = 'cineflick.subscriptionExpiresAt'
const profileWatchCountsKey = 'cineflick.profileWatchCounts'
const routeByNav = {
  Home: '/home',
  Movies: '/movies',
  Series: '/series',
  'Live TV': '/live-tv',
  Sports: '/sports',
  Games: '/games',
  Kids: '/kids',
  'My List': '/my-list',
  Settings: '/settings',
  'Watch History': '/history',
  Downloads: '/downloads',
  'Parental Controls': '/parental-controls',
  'Help & Support': '/support',
}
const navByRoute = {
  '/home': 'Home',
  '/movies': 'Movies',
  '/series': 'Series',
  '/live-tv': 'Live TV',
  '/sports': 'Sports',
  '/games': 'Games',
  '/kids': 'Kids',
  '/my-list': 'My List',
  '/settings': 'Settings',
  '/history': 'Watch History',
  '/downloads': 'Downloads',
  '/parental-controls': 'Parental Controls',
  '/support': 'Help & Support',
}
const defaultSearchFilters = { type: 'All', genre: 'All', language: 'All' }

function normalizePath(path) {
  return path.replace(/\/+$/, '') || '/'
}

function loadSubscription() {
  const planId = localStorage.getItem(subscriptionPlanKey)
  const expiresAt = Number(localStorage.getItem(subscriptionExpiryKey))
  const plan = subscriptionPlans.find((item) => item.id === planId)

  if (!plan || !Number.isFinite(expiresAt) || expiresAt <= Date.now()) {
    localStorage.removeItem(subscriptionPlanKey)
    localStorage.removeItem(subscriptionExpiryKey)
    return null
  }

  return { ...plan, expiresAt }
}

function loadProfileWatchCounts() {
  const savedCounts = localStorage.getItem(profileWatchCountsKey)
  if (!savedCounts) return {}

  try {
    const counts = JSON.parse(savedCounts)
    if (!counts || typeof counts !== 'object' || Array.isArray(counts)) {
      throw new TypeError('Profile watch counts must be an object.')
    }
    return counts
  } catch (error) {
    console.error('Unable to load saved profile watch counts.', error)
    return {}
  }
}

export default function App() {
  const [pathname, setPathname] = useState(() => normalizePath(window.location.pathname))
  const [loggedIn, setLoggedIn] = useState(false)
  const [showAuth, setShowAuth] = useState(() =>
    ['/login', '/register'].includes(normalizePath(window.location.pathname))
  )
  const [authMode, setAuthMode] = useState(() =>
    normalizePath(window.location.pathname) === '/register' ? 'register' : 'login'
  )
  const [activeNav, setActiveNav] = useState(() =>
    navByRoute[normalizePath(window.location.pathname)] || 'Home'
  )
  const [search, setSearch] = useState('')
  const [searchFilters, setSearchFilters] = useState(defaultSearchFilters)
  const [favorites, setFavorites] = useState(['dune-two', 'rrr', 'oppenheimer'])
  const [favoriteItems, setFavoriteItems] = useState([])
  const favoritesSyncSeq = useRef(0)
  const pendingFavoriteToggle = useRef(0)
  const [selectedMedia, setSelectedMedia] = useState(null)
  const [playingMedia, setPlayingMedia] = useState(null)
  const [activeProfile, setActiveProfile] = useState('Person')
  const [profileWatchCounts, setProfileWatchCounts] = useState(loadProfileWatchCounts)
  const [subscription, setSubscription] = useState(loadSubscription)
  const [catalogItems, setCatalogItems] = useState(catalog)
  const [featuredItems, setFeaturedItems] = useState(featuredTitles)
  const [plans, setPlans] = useState(subscriptionPlans)
  const [homeTrending, setHomeTrending] = useState(null)
  const [currentUser, setCurrentUser] = useState(null)
  const [preferences, setPreferences] = useState({ autoplay: true, notifications: true, dataSaver: false })
  const [userRatings, setUserRatings] = useState({})
  const [watchedProgress, setWatchedProgress] = useState({})

  // ── ALL hooks must come before any conditional return ──
  useEffect(() => {
    function syncPathname() {
      const nextPath = normalizePath(window.location.pathname)
      setPathname(nextPath)

      if (navByRoute[nextPath]) {
        setActiveNav(navByRoute[nextPath])
        setSearch('')
        setSearchFilters(defaultSearchFilters)
        setShowAuth(false)
      } else if (nextPath === '/login' || nextPath === '/register') {
        setShowAuth(true)
        setAuthMode(nextPath === '/register' ? 'register' : 'login')
      } else if (nextPath === '/') {
        setActiveNav('Home')
        setShowAuth(false)
      }
    }

    window.addEventListener('popstate', syncPathname)
    return () => window.removeEventListener('popstate', syncPathname)
  }, [])

  const normalizedPath = normalizePath(pathname)

  useEffect(() => {
    if (!loggedIn && !showAuth && navByRoute[normalizedPath]) {
      window.history.replaceState({}, '', '/')
    }
  }, [loggedIn, normalizedPath, showAuth])

  useEffect(() => {
    localStorage.setItem(profileWatchCountsKey, JSON.stringify(profileWatchCounts))
  }, [profileWatchCounts])

  useEffect(() => {
    let cancelled = false

    async function loadPublicData() {
      try {
        const [remoteFeatured, remoteCatalog, remotePlans, remoteHome] = await Promise.all([
          cineflickApi.getFeatured(),
          cineflickApi.getCatalog({ profileId: activeProfile }),
          cineflickApi.getPlans(),
          cineflickApi.getHomeFeed(activeProfile, 'All'),
        ])
        if (cancelled) return
        if (Array.isArray(remoteFeatured) && remoteFeatured.length > 0) setFeaturedItems(remoteFeatured)
        if (Array.isArray(remoteCatalog) && remoteCatalog.length > 0) setCatalogItems(remoteCatalog)
        if (Array.isArray(remotePlans) && remotePlans.length > 0) setPlans(remotePlans)
        if (Array.isArray(remoteHome?.trending)) setHomeTrending(remoteHome.trending)
      } catch {
        // Keep static fallback catalog if backend is unavailable
      }
    }

    if (normalizedPath !== '/admin') {
      loadPublicData()
    }
    window.addEventListener('focus', loadPublicData)
    return () => {
      cancelled = true
      window.removeEventListener('focus', loadPublicData)
    }
  }, [activeProfile, loggedIn, normalizedPath])

  useEffect(() => {
    const token = getAuthToken()
    if (!token) return undefined
    let cancelled = false

    async function restoreSession() {
      try {
        const session = await cineflickApi.me()
        if (cancelled || !session?.user) return
        setCurrentUser(session.user)
        if (Array.isArray(session.favorites)) setFavorites(session.favorites)
        if (session.watchCounts) setProfileWatchCounts(session.watchCounts)
        if (session.preferences) setPreferences(session.preferences)
        setSubscription(session.subscription || null)
        setLoggedIn(true)
        cineflickApi.getFavorites()
          .then((res) => {
            if (!cancelled && pendingFavoriteToggle.current === 0 && Array.isArray(res?.items)) {
              setFavoriteItems(res.items)
              if (Array.isArray(res.favoriteIds)) setFavorites(res.favoriteIds)
            }
          })
          .catch(() => {})
        cineflickApi.getUserRatings()
          .then((ratings) => {
            if (!cancelled && ratings && typeof ratings === 'object') setUserRatings(ratings)
          })
          .catch(() => {})
        cineflickApi.getHistory(activeProfile)
          .then((historyList) => {
            if (!cancelled && Array.isArray(historyList)) {
              const map = {}
              for (const item of historyList) {
                if (item.media?.id && item.progress > 0) {
                  map[item.media.id] = {
                    progress: item.progress,
                    elapsedSeconds: item.elapsedSeconds || 0,
                    media: item.media,
                    lastWatchedAt: item.lastWatchedAt,
                  }
                }
              }
              setWatchedProgress((prev) => ({ ...prev, [activeProfile]: map }))
            }
          })
          .catch(() => {})
      } catch {
        setAuthToken(null)
      }
    }

    restoreSession()
    return () => { cancelled = true }
  }, [activeProfile])

  const allKnownMedia = useMemo(() => {
    const map = new Map()
    for (const item of [...featuredItems, ...catalogItems, ...favoriteItems]) {
      if (item?.id && !map.has(item.id)) map.set(item.id, item)
    }
    return map
  }, [catalogItems, favoriteItems, featuredItems])

  const effectiveCatalog = useMemo(() => {
    const profileMap = watchedProgress[activeProfile] || {}
    return catalogItems.map((m) => ({
      ...m,
      progress: loggedIn ? (profileMap[m.id]?.progress ?? 0) : m.progress,
      elapsedSeconds: loggedIn ? (profileMap[m.id]?.elapsedSeconds ?? 0) : 0,
    }))
  }, [activeProfile, catalogItems, loggedIn, watchedProgress])

  const continueWatchingItems = useMemo(() => {
    const profileMap = watchedProgress[activeProfile] || {}
    return Object.entries(profileMap)
      .filter(([, entry]) => entry && entry.progress > 0)
      .sort((a, b) => String(b[1].lastWatchedAt || '').localeCompare(String(a[1].lastWatchedAt || '')))
      .map(([id, entry]) => {
        const base = entry.media || allKnownMedia.get(id)
        return base ? { ...base, progress: entry.progress, elapsedSeconds: entry.elapsedSeconds || 0 } : null
      })
      .filter(Boolean)
  }, [activeProfile, allKnownMedia, watchedProgress])

  const visibleCatalog = useMemo(() => {
    const q = search.trim().toLowerCase()
    return effectiveCatalog.filter((m) => {
      const matchSearch =
        !q || `${m.title} ${m.genre} ${m.description}`.toLowerCase().includes(q)
      const matchType = searchFilters.type === 'All' || m.type === searchFilters.type
      const matchGenre =
        searchFilters.genre === 'All' ||
        m.genre.toLowerCase() === searchFilters.genre.toLowerCase()
      const matchLanguage =
        searchFilters.language === 'All' || m.languages?.includes(searchFilters.language)
      const matchNav =
        activeNav === 'Movies' ? m.type === 'Movie' :
        activeNav === 'Series' ? m.type === 'Series' :
        activeNav === 'My List' ? favorites.includes(m.id) :
        activeNav === 'History' ? m.progress > 0 : true
      return matchSearch && matchType && matchGenre && matchLanguage && matchNav
    })
  }, [activeNav, effectiveCatalog, favorites, search, searchFilters])

  function handleProgressUpdate(mediaId, progress, elapsedSeconds) {
    const baseMedia = allKnownMedia.get(mediaId) || (playingMedia?.id === mediaId ? playingMedia : null)
    setWatchedProgress((prev) => {
      const profileMap = prev[activeProfile] || {}
      return {
        ...prev,
        [activeProfile]: {
          ...profileMap,
          [mediaId]: {
            progress,
            elapsedSeconds,
            media: baseMedia,
            lastWatchedAt: new Date().toISOString(),
          },
        },
      }
    })
  }

  function refreshHomeTrending(profile = activeProfile) {
    cineflickApi.getHomeFeed(profile, 'All')
      .then((res) => {
        if (Array.isArray(res?.trending)) setHomeTrending(res.trending)
      })
      .catch(() => {})
  }

  function startPlayback(media) {
    setProfileWatchCounts((current) => {
      const profileCounts = current[activeProfile] || {}
      return {
        ...current,
        [activeProfile]: {
          ...profileCounts,
          [media.id]: (profileCounts[media.id] || 0) + 1,
        },
      }
    })
    if (getAuthToken()) {
      cineflickApi.startPlayback({ profileId: activeProfile, mediaId: media.id })
        .then(() => refreshHomeTrending(activeProfile))
        .catch(() => {})
    }
    const saved = watchedProgress[activeProfile]?.[media.id]
    setPlayingMedia(saved ? { ...media, progress: saved.progress, elapsedSeconds: saved.elapsedSeconds } : media)
  }

  function navigatePath(path, { replace = false } = {}) {
    if (normalizePath(window.location.pathname) !== path) {
      if (replace) window.history.replaceState({}, '', path)
      else window.history.pushState({}, '', path)
    }
    setPathname(path)
  }

  if (normalizedPath === '/admin') {
    return <AdminPage onBack={() => navigatePath('/')} />
  }

  if (!loggedIn && !showAuth) {
    return (
      <LandingPage
        catalog={catalogItems}
        featuredTitles={featuredItems}
        subscriptionPlans={plans}
        onAuthSelect={(mode) => {
          setAuthMode(mode)
          setShowAuth(true)
          navigatePath(mode === 'register' ? '/register' : '/login', { replace: true })
        }}
      />
    )
  }

  // Show auth gate if not logged in (after all hooks)
  if (!loggedIn) {
    return (
      <AuthPage
        initialMode={authMode}
        onBack={() => {
          setShowAuth(false)
          navigatePath('/', { replace: true })
        }}
        onModeChange={(mode) => {
          setAuthMode(mode)
          navigatePath(mode === 'register' ? '/register' : '/login', { replace: true })
        }}
        onLogin={(profile, authSession) => {
          setActiveProfile(profile)
          if (authSession) {
            setCurrentUser(authSession.user || null)
            if (Array.isArray(authSession.favorites)) setFavorites(authSession.favorites)
            if (authSession.watchCounts) setProfileWatchCounts(authSession.watchCounts)
            if (authSession.preferences) setPreferences(authSession.preferences)
            setSubscription(authSession.subscription || null)
            cineflickApi.getFavorites()
              .then((res) => {
                if (pendingFavoriteToggle.current > 0) return
                if (Array.isArray(res?.items)) setFavoriteItems(res.items)
                if (Array.isArray(res?.favoriteIds)) setFavorites(res.favoriteIds)
              })
              .catch(() => {})
            cineflickApi.getUserRatings()
              .then((ratings) => {
                if (ratings && typeof ratings === 'object') setUserRatings(ratings)
              })
              .catch(() => {})
            cineflickApi.getHistory(profile)
              .then((historyList) => {
                if (Array.isArray(historyList)) {
                  const map = {}
                  for (const item of historyList) {
                    if (item.media?.id && item.progress > 0) {
                      map[item.media.id] = {
                        progress: item.progress,
                        elapsedSeconds: item.elapsedSeconds || 0,
                        media: item.media,
                        lastWatchedAt: item.lastWatchedAt,
                      }
                    }
                  }
                  setWatchedProgress((prev) => ({ ...prev, [profile]: map }))
                }
              })
              .catch(() => {})
            if (authSession.subscription) {
              localStorage.setItem(subscriptionPlanKey, authSession.subscription.id)
              localStorage.setItem(subscriptionExpiryKey, String(authSession.subscription.expiresAt))
            } else {
              localStorage.removeItem(subscriptionPlanKey)
              localStorage.removeItem(subscriptionExpiryKey)
            }
          }
          setLoggedIn(true)
          setShowAuth(false)
          const nextNav = profile === 'Kid' ? 'Kids' : 'Home'
          setActiveNav(nextNav)
          navigatePath(routeByNav[nextNav], { replace: true })
        }}
      />
    )
  }

  const myList = favorites.map((id) => allKnownMedia.get(id)).filter(Boolean)
  const hasActiveFilters = Object.values(searchFilters).some((value) => value !== 'All')

  function toggleFavorite(id) {
    const reqSeq = ++favoritesSyncSeq.current
    pendingFavoriteToggle.current += 1
    const isRemoving = favorites.includes(id)
    setFavorites((cur) =>
      isRemoving ? cur.filter((i) => i !== id) : [...cur, id]
    )
    if (isRemoving) {
      setFavoriteItems((cur) => cur.filter((item) => item.id !== id))
    } else {
      const known = allKnownMedia.get(id)
      if (known) {
        setFavoriteItems((cur) => (cur.some((item) => item.id === id) ? cur : [...cur, known]))
      }
    }
    if (getAuthToken()) {
      cineflickApi.toggleFavorite(id)
        .then((res) => {
          if (reqSeq !== favoritesSyncSeq.current) return
          if (Array.isArray(res?.favoriteIds)) setFavorites(res.favoriteIds)
          if (Array.isArray(res?.items)) setFavoriteItems(res.items)
        })
        .catch(() => {})
        .finally(() => {
          pendingFavoriteToggle.current = Math.max(0, pendingFavoriteToggle.current - 1)
        })
    } else {
      pendingFavoriteToggle.current = Math.max(0, pendingFavoriteToggle.current - 1)
    }
  }

  function navigate(item) {
    const path = routeByNav[item]
    if (!path) return

    setActiveNav(item)
    setSearch('')
    setSearchFilters(defaultSearchFilters)
    navigatePath(path)
    if (item === 'My List' && getAuthToken() && pendingFavoriteToggle.current === 0) {
      const reqSeq = ++favoritesSyncSeq.current
      cineflickApi.getFavorites()
        .then((res) => {
          if (reqSeq !== favoritesSyncSeq.current || pendingFavoriteToggle.current > 0) return
          if (Array.isArray(res?.favoriteIds)) setFavorites(res.favoriteIds)
          if (Array.isArray(res?.items)) setFavoriteItems(res.items)
        })
        .catch(() => {})
    }
  }

  function activateSubscription(plan, paymentMethod = 'UPI') {
    const expiresAt = Date.now() + 30 * 24 * 60 * 60 * 1000
    localStorage.setItem(subscriptionPlanKey, plan.id)
    localStorage.setItem(subscriptionExpiryKey, String(expiresAt))
    setSubscription({ ...plan, expiresAt })
    if (getAuthToken()) {
      cineflickApi.activateSubscription({ planId: plan.id, paymentMethod })
        .then((sub) => {
          if (sub) {
            setSubscription(sub)
            setCurrentUser((u) => (u ? { ...u, plan: sub.name, membership: sub.name } : u))
          }
        })
        .catch(() => {})
    }
  }

  function handleRateMedia(mediaId, stars) {
    setUserRatings((cur) => ({ ...cur, [mediaId]: stars }))
  }

  const sharedRowProps = { favorites, onFavorite: toggleFavorite, onSelect: setSelectedMedia }

  // If video player is active
  if (playingMedia) {
    return (
      <VideoPlayer
        media={playingMedia}
        profileId={activeProfile}
        plans={plans}
        hasSubscription={Boolean(subscription)}
        onSubscribe={activateSubscription}
        onProgressUpdate={handleProgressUpdate}
        onClose={() => setPlayingMedia(null)}
      />
    )
  }

  return (
    <div className="min-h-screen bg-midnight-950 text-white">
      <div className="min-h-screen">
        <TopBar
          search={search}
          onSearch={setSearch}
          filters={searchFilters}
          onFiltersChange={setSearchFilters}
          activeNav={activeNav}
          user={currentUser}
          membership={subscription?.name || currentUser?.membership || 'FREE'}
          onNavigate={navigate}
          onLogout={() => {
            cineflickApi.logout()
            setAuthToken(null)
            localStorage.removeItem(subscriptionPlanKey)
            localStorage.removeItem(subscriptionExpiryKey)
            localStorage.removeItem(profileWatchCountsKey)
            setCurrentUser(null)
            setFavorites([])
            setFavoriteItems([])
            setUserRatings({})
            setWatchedProgress({})
            setProfileWatchCounts({})
            setSubscription(null)
            setLoggedIn(false)
            setActiveNav('Home')
            setShowAuth(false)
            navigatePath('/', { replace: true })
          }}
        />

        <main className="mx-auto max-w-[1400px] px-5 pb-24 pt-6 sm:px-8 lg:px-10 lg:pt-8">
          {(search.trim() || hasActiveFilters) && activeNav !== 'Games' ? (
            <SearchResultsPage
              query={search}
              filters={searchFilters}
              items={visibleCatalog}
              {...sharedRowProps}
            />
          ) : activeNav === 'Home' ? (
            <HomePage
              catalog={effectiveCatalog}
              featuredTitles={featuredItems}
              extraTitles={[...favoriteItems, ...continueWatchingItems]}
              continueWatching={continueWatchingItems}
              trending={homeTrending}
              plans={plans}
              subscription={subscription}
              favorites={favorites}
              watchCounts={profileWatchCounts[activeProfile] || {}}
              userRatings={userRatings}
              onFavorite={toggleFavorite}
              onSelect={setSelectedMedia}
              onPlay={startPlayback}
              onSubscribe={activateSubscription}
              onSeeAll={navigate}
            />
          ) : activeNav === 'Movies' ? (
            <MoviesPage items={visibleCatalog} {...sharedRowProps} />
          ) : activeNav === 'Series' ? (
            <SeriesPage items={visibleCatalog} {...sharedRowProps} />
          ) : activeNav === 'Live TV' ? (
            <LiveTVPage onPlay={startPlayback} />
          ) : activeNav === 'Sports' ? (
            <SportsPage onPlay={startPlayback} />
          ) : activeNav === 'Games' ? (
            <GamesPage search={search} />
          ) : activeNav === 'Kids' ? (
            <KidsPage {...sharedRowProps} />
          ) : activeNav === 'My List' ? (
            <>
              <PageHeader title="My List" icon="bookmark" />
              <ContentRow
                title="Your Saved Titles"
                items={myList}
                emptyMessage="Add movies or shows to your list to see them here."
                {...sharedRowProps}
              />
            </>
          ) : activeNav === 'Watch History' ? (
            <>
              <PageHeader title="Watch History" icon="clock" />
              <WatchHistoryView profileId={activeProfile} onSelect={setSelectedMedia} />
            </>
          ) : activeNav === 'Downloads' ? (
            <>
              <PageHeader title="Downloads" icon="download" />
              <DownloadsView onSelect={setSelectedMedia} />
            </>
          ) : activeNav === 'Parental Controls' ? (
            <>
              <PageHeader title="Parental Controls" icon="shield" />
              <ParentalControlsView />
            </>
          ) : activeNav === 'Help & Support' ? (
            <>
              <PageHeader title="Help & Support" icon="info" />
              <HelpSupportView />
            </>
          ) : activeNav === 'Settings' ? (
            <>
              <PageHeader title="Settings" icon="settings" />
              <SettingsPage
                user={currentUser}
                subscription={subscription}
                preferences={preferences}
                onPreferencesChange={setPreferences}
              />
            </>
          ) : null}
        </main>
      </div>

      {/* Media Detail Modal */}
      {selectedMedia && (
        <MediaModal
          media={selectedMedia}
          profileId={activeProfile}
          initialRating={userRatings[selectedMedia.id] || 0}
          isFavorite={favorites.includes(selectedMedia.id)}
          onClose={() => setSelectedMedia(null)}
          onFavorite={() => toggleFavorite(selectedMedia.id)}
          onRate={handleRateMedia}
          onRateComplete={() => refreshHomeTrending(activeProfile)}
          onSelectMedia={setSelectedMedia}
          onPlay={() => { startPlayback(selectedMedia); setSelectedMedia(null) }}
        />
      )}
    </div>
  )
}
