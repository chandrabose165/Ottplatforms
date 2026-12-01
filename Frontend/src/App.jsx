import { useEffect, useMemo, useState } from 'react'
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
  const [selectedMedia, setSelectedMedia] = useState(null)
  const [playingMedia, setPlayingMedia] = useState(null)
  const [activeProfile, setActiveProfile] = useState('Person')
  const [profileWatchCounts, setProfileWatchCounts] = useState(loadProfileWatchCounts)
  const [subscription, setSubscription] = useState(loadSubscription)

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

  const visibleCatalog = useMemo(() => {
    const q = search.trim().toLowerCase()
    return catalog.filter((m) => {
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
  }, [activeNav, favorites, search, searchFilters])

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
    setPlayingMedia(media)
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
        onLogin={(profile) => {
          setActiveProfile(profile)
          setLoggedIn(true)
          setShowAuth(false)
          const nextNav = profile === 'Kid' ? 'Kids' : 'Home'
          setActiveNav(nextNav)
          navigatePath(routeByNav[nextNav], { replace: true })
        }}
      />
    )
  }

  const myList = catalog.filter((m) => favorites.includes(m.id))
  const hasActiveFilters = Object.values(searchFilters).some((value) => value !== 'All')

  function toggleFavorite(id) {
    setFavorites((cur) =>
      cur.includes(id) ? cur.filter((i) => i !== id) : [...cur, id]
    )
  }

  function navigate(item) {
    const path = routeByNav[item]
    if (!path) return

    setActiveNav(item)
    setSearch('')
    setSearchFilters(defaultSearchFilters)
    navigatePath(path)
  }

  function activateSubscription(plan) {
    const expiresAt = Date.now() + 30 * 24 * 60 * 60 * 1000
    localStorage.setItem(subscriptionPlanKey, plan.id)
    localStorage.setItem(subscriptionExpiryKey, String(expiresAt))
    setSubscription({ ...plan, expiresAt })
  }

  const sharedRowProps = { favorites, onFavorite: toggleFavorite, onSelect: setSelectedMedia }

  // If video player is active
  if (playingMedia) {
    return (
      <VideoPlayer
        media={playingMedia}
        hasSubscription={Boolean(subscription)}
        onSubscribe={activateSubscription}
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
          membership={subscription?.name || 'FREE'}
          onNavigate={navigate}
          onLogout={() => {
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
              catalog={catalog}
              featuredTitles={featuredTitles}
              favorites={favorites}
              watchCounts={profileWatchCounts[activeProfile] || {}}
              onFavorite={toggleFavorite}
              onSelect={setSelectedMedia}
              onPlay={startPlayback}
            />
          ) : activeNav === 'Movies' ? (
            <MoviesPage items={visibleCatalog} {...sharedRowProps} />
          ) : activeNav === 'Series' ? (
            <SeriesPage items={visibleCatalog} {...sharedRowProps} />
          ) : activeNav === 'Live TV' ? (
            <LiveTVPage />
          ) : activeNav === 'Sports' ? (
            <SportsPage />
          ) : activeNav === 'Games' ? (
            <GamesPage search={search} />
          ) : activeNav === 'Kids' ? (
            <KidsPage />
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
          ) : activeNav === 'Settings' ? (
            <>
              <PageHeader title="Settings" icon="settings" />
              <SettingsPage />
            </>
          ) : null}
        </main>
      </div>

      {/* Media Detail Modal */}
      {selectedMedia && (
        <MediaModal
          media={selectedMedia}
          isFavorite={favorites.includes(selectedMedia.id)}
          onClose={() => setSelectedMedia(null)}
          onFavorite={() => toggleFavorite(selectedMedia.id)}
          onPlay={() => { startPlayback(selectedMedia); setSelectedMedia(null) }}
        />
      )}
    </div>
  )
}
