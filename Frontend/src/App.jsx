import { useCallback, useEffect, useEffectEvent, useMemo, useRef, useState } from 'react'
import { cineflickApi, getAuthToken, setAuthToken } from './api/cineflickApi.js'
import { clearPendingCheckout, loadPendingCheckout, resolveUiPaymentState } from './utils/paymentState.js'
import { clearAllPlaybackResumes, clearPlaybackResume, loadPlaybackResume } from './utils/videoPlayerHelpers.js'
import { AccountProfilesView, DownloadsView, HelpSupportView, ParentalControlsView, WatchHistoryView } from './components/AccountViews.jsx'
import AuthPage from './components/AuthPage.jsx'
import SplashScreen from './components/SplashScreen.jsx'
import AdminPage from './pages/AdminPage.jsx'
import HomeSidebar from './components/HomeSidebar.jsx'
import ContentRow from './components/ContentRow.jsx'
import Icon from './components/Icon.jsx'
import MediaModal from './components/MediaModal.jsx'
import PageHeader from './components/PageHeader.jsx'
import SettingsPage from './components/SettingsPage.jsx'
import SubscriptionManagementView from './components/SubscriptionManagementView.jsx'
import VideoPlayer from './components/VideoPlayer.jsx'
import GamesPage from './pages/GamesPage.jsx'
import HomePage from './pages/HomePage.jsx'
import KidsPage from './pages/KidsPage.jsx'
import LiveTVPage from './pages/LiveTVPage.jsx'
import MoviesPage from './pages/MoviesPage.jsx'
import SearchResultsPage from './pages/SearchResultsPage.jsx'
import SeriesPage from './pages/SeriesPage.jsx'
import SportsPage from './pages/SportsPage.jsx'
import WildlifePage from './pages/WildlifePage.jsx'
import { subscriptionPlans } from './data/catalog.js'

const subscriptionPlanKey = 'cineflick.subscriptionPlan'
const subscriptionExpiryKey = 'cineflick.subscriptionExpiresAt'
const profileWatchCountsKey = 'cineflick.profileWatchCounts'
const autoplayNextEpisodeKey = 'cineflick.autoplayNextEpisode'
const activeProfileKey = 'cineflick.activeProfile'
const routeByNav = {
  Home: '/home',
  'My Space': '/my-space',
  Movies: '/movies',
  Series: '/series',
  Wildlife: '/wildlife',
  'Live TV': '/live-tv',
  Sports: '/sports',
  Games: '/games',
  Kids: '/kids',
  Subscription: '/subscription',
  Settings: '/settings',
  'Watch History': '/history',
  Downloads: '/downloads',
  'Parental Controls': '/parental-controls',
  'Help & Support': '/support',
}
const navByRoute = {
  '/home': 'Home',
  '/my-space': 'My Space',
  '/movies': 'Movies',
  '/series': 'Series',
  '/wildlife': 'Wildlife',
  '/live-tv': 'Live TV',
  '/sports': 'Sports',
  '/games': 'Games',
  '/kids': 'Kids',
  '/subscription': 'Subscription',
  '/settings': 'Settings',
  '/history': 'Watch History',
  '/downloads': 'Downloads',
  '/parental-controls': 'Parental Controls',
  '/support': 'Help & Support',
}
const guestAccessibleRoutes = new Set([
  '/home',
  '/movies',
  '/series',
  '/wildlife',
  '/live-tv',
  '/sports',
  '/games',
  '/kids',
  '/subscription',
])
const defaultSearchFilters = { type: 'All', genre: 'All', language: 'All' }

function normalizePath(path) {
  return path.replace(/\/+$/, '') || '/'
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
  const [showSplash, setShowSplash] = useState(true)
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
  const [homeSidebarSection, setHomeSidebarSection] = useState('Home')
  const [homeAnchorTarget, setHomeAnchorTarget] = useState(null)
  const [homeSearchOpen, setHomeSearchOpen] = useState(false)
  const [search, setSearch] = useState('')
  const [searchFilters, setSearchFilters] = useState(defaultSearchFilters)
  const [favorites, setFavorites] = useState([])
  const [favoriteItems, setFavoriteItems] = useState([])
  const favoritesSyncSeq = useRef(0)
  const pendingFavoriteToggle = useRef(0)
  const sharedPlaybackStarted = useRef('')
  const [selectedMedia, setSelectedMedia] = useState(null)
  const [playingMedia, setPlayingMedia] = useState(null)
  const [pendingGuestPlayback, setPendingGuestPlayback] = useState(null)
  const [activeProfile, setActiveProfile] = useState(() => localStorage.getItem(activeProfileKey) || 'Person')
  const [profileWatchCounts, setProfileWatchCounts] = useState(loadProfileWatchCounts)
  const [subscription, setSubscription] = useState(null)
  const [autoplayNextEpisode, setAutoplayNextEpisode] = useState(
    () => localStorage.getItem(autoplayNextEpisodeKey) !== 'false',
  )
  const [catalogItems, setCatalogItems] = useState([])
  const [featuredItems, setFeaturedItems] = useState([])
  const [plans, setPlans] = useState(subscriptionPlans)
  const [homeTrending, setHomeTrending] = useState(null)
  const [currentUser, setCurrentUser] = useState(null)
  const [sessionChecked, setSessionChecked] = useState(() => !getAuthToken())
  const [preferences, setPreferences] = useState({ autoplay: true, notifications: true, dataSaver: false })
  const [userRatings, setUserRatings] = useState({})
  const [watchedProgress, setWatchedProgress] = useState({})
  const completeSplash = useCallback(() => setShowSplash(false), [])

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
  const hasActiveFilters = Object.values(searchFilters).some((value) => value !== 'All')
  const isGuestProtectedRoute = !loggedIn
    && Boolean(navByRoute[normalizedPath])
    && !guestAccessibleRoutes.has(normalizedPath)

  useEffect(() => {
    if (activeNav !== 'Home' || !homeAnchorTarget || search.trim() || hasActiveFilters) return undefined
    const frame = window.requestAnimationFrame(() => {
      document.getElementById(homeAnchorTarget)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
      setHomeAnchorTarget(null)
    })
    return () => window.cancelAnimationFrame(frame)
  }, [activeNav, hasActiveFilters, homeAnchorTarget, search])

  useEffect(() => {
    if (isGuestProtectedRoute && sessionChecked && !showAuth) {
      window.history.replaceState({}, '', '/')
    }
  }, [isGuestProtectedRoute, sessionChecked, showAuth])

  useEffect(() => {
    localStorage.setItem(profileWatchCountsKey, JSON.stringify(profileWatchCounts))
  }, [profileWatchCounts])

  useEffect(() => {
    if (activeProfile) {
      localStorage.setItem(activeProfileKey, activeProfile)
    }
  }, [activeProfile])

  useEffect(() => {
    let cancelled = false

    async function loadPublicData() {
      try {
        const [remoteFeatured, remoteCatalog, remotePlans, remoteHome] = await Promise.all([
          cineflickApi.getFeatured(activeProfile),
          cineflickApi.getCatalog({ profileId: activeProfile }),
          cineflickApi.getPlans(),
          cineflickApi.getHomeFeed(activeProfile, 'All'),
        ])
        if (cancelled) return
        if (Array.isArray(remoteFeatured)) setFeaturedItems(remoteFeatured)
        if (Array.isArray(remoteCatalog)) setCatalogItems(remoteCatalog)
        if (Array.isArray(remotePlans) && remotePlans.length > 0) setPlans(remotePlans)
        if (Array.isArray(remoteHome?.trending)) setHomeTrending(remoteHome.trending)
      } catch {
        // Keep static fallback catalog if backend is unavailable
      }
    }

    if (normalizedPath !== '/admin') {
      loadPublicData()
    }
    const handleVisibility = () => {
      if (!document.hidden && normalizedPath !== '/admin') {
        loadPublicData()
      }
    }
    const handleCatalogStorage = (event) => {
      if (event.key === 'cineflick.catalogUpdatedAt' && normalizedPath !== '/admin') {
        loadPublicData()
      }
    }
    window.addEventListener('focus', loadPublicData)
    document.addEventListener('visibilitychange', handleVisibility)
    window.addEventListener('storage', handleCatalogStorage)
    return () => {
      cancelled = true
      window.removeEventListener('focus', loadPublicData)
      document.removeEventListener('visibilitychange', handleVisibility)
      window.removeEventListener('storage', handleCatalogStorage)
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
        const pendingTx = loadPendingCheckout()
        if (pendingTx?.transactionId) {
          cineflickApi.getPaymentStatus(pendingTx.transactionId)
            .then((statusRes) => {
              if (cancelled) return
              const uiState = resolveUiPaymentState(statusRes)
              if (uiState === 'SUCCESS' || uiState === 'CAPTURED') {
                clearPendingCheckout()
                if (statusRes?.subscription) setSubscription(statusRes.subscription)
                else cineflickApi.getCurrentSubscription().then((s) => !cancelled && setSubscription(s)).catch(() => {})
              } else if (uiState === 'FAILED' || uiState === 'REFUNDED') {
                clearPendingCheckout()
              }
            })
            .catch(() => {})
        }
        cineflickApi.getHistory(activeProfile)
          .then((historyList) => {
            if (!cancelled && Array.isArray(historyList)) {
              const map = {}
              for (const item of historyList) {
                if (item.media?.id && (item.progress > 0 || item.elapsedSeconds > 0)) {
                  const localResume = loadPlaybackResume(activeProfile, item.media.id)
                  const bestElapsed = Math.max(item.elapsedSeconds || 0, localResume?.elapsedSeconds || 0)
                  const bestProgress = Math.max(item.progress || 0, localResume?.progress || (bestElapsed > 0 ? 1 : 0))
                  map[item.media.id] = {
                    progress: bestProgress,
                    elapsedSeconds: bestElapsed,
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
        if (!cancelled) setAuthToken(null)
      } finally {
        if (!cancelled) setSessionChecked(true)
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
      .filter(([, entry]) => entry && entry.progress > 0 && entry.progress < 95)
      .sort((a, b) => String(b[1].lastWatchedAt || '').localeCompare(String(a[1].lastWatchedAt || '')))
      .map(([id, entry]) => {
        const base = entry.media || allKnownMedia.get(id)
        return base ? { ...base, __progressKey: id, progress: entry.progress, elapsedSeconds: entry.elapsedSeconds || 0 } : null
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

  function removeFromContinueWatching(media) {
    const mediaId = media?.__progressKey || media?.id
    if (!mediaId) return
    clearPlaybackResume(activeProfile, mediaId)
    setWatchedProgress((prev) => {
      const profileMap = { ...(prev[activeProfile] || {}) }
      delete profileMap[mediaId]
      return { ...prev, [activeProfile]: profileMap }
    })
    if (getAuthToken()) {
      cineflickApi.removeHistoryItem(mediaId, activeProfile).catch(() => {})
    }
  }

  function refreshHomeTrending(profile = activeProfile) {
    cineflickApi.getHomeFeed(profile, 'All')
      .then((res) => {
        if (Array.isArray(res?.trending)) setHomeTrending(res.trending)
      })
      .catch(() => {})
  }

  async function startPlayback(media) {
    if (!media) return
    if (media.type === 'Live TV' && !media.liveStreamUrl && String(media.id || '').startsWith('live-')) {
      const chId = Number(String(media.id).replace('live-', ''))
      if (Number.isFinite(chId) && chId > 0) {
        try {
          const stream = await cineflickApi.watchLiveChannel(chId)
          setPlayingMedia({
            ...media,
            liveChannelId: chId,
            liveStreamUrl: stream?.streamUrl || null,
            streamFormat: stream?.streamFormat || 'HLS',
          })
        } catch {
          navigate('Live TV')
        }
        return
      }
    }
    if (media.type === 'Sports' && !media.liveStreamUrl && !media.sportsEventId) {
      try {
        const stream = await cineflickApi.getSportsStream(media.id)
        setPlayingMedia({
          ...media,
          sportsEventId: media.id,
          liveStreamUrl: stream?.hasLiveStream ? stream.liveStreamUrl : stream?.highlightPlaylistUrl,
        })
      } catch {
        navigate('Sports')
      }
      return
    }
    if (media.type === 'Games') {
      try {
        const launched = await cineflickApi.launchGame(media.id, activeProfile)
        if (launched?.launchUrl) {
          window.open(launched.launchUrl, '_blank', 'noopener,noreferrer')
          return
        }
      } catch {
        // fallback to Games section
      }
      navigate('Games')
      return
    }
    if (media.type === 'Series' && !media.episodeId && !media.isTrailer) {
      try {
        const seriesDetails = await cineflickApi.getSeriesDetails(media.id, activeProfile)
        const targetEp = seriesDetails?.continueWatchingEpisode
          || seriesDetails?.seasons?.[0]?.episodes?.[0]
        if (targetEp) {
          const matchedSeason = seriesDetails?.seasons?.find((s) => s.id === targetEp.seasonId)
          const seasonNum = matchedSeason?.seasonNumber || 1
          const previewProgress = watchedProgress[activeProfile]?.[`ep-${targetEp.id}`]
          setPlayingMedia({
            ...media,
            episodeId: targetEp.id,
            seriesId: media.id,
            title: `${media.title} · S${seasonNum}:E${targetEp.episodeNumber} ${targetEp.title}`,
            duration: targetEp.duration,
            elapsedSeconds: targetEp.elapsedSeconds || previewProgress?.elapsedSeconds || 0,
            progress: targetEp.progress || previewProgress?.progress || 0,
          })
          return
        }
      } catch {
        // fall through to modal
      }
      setSelectedMedia(media)
      return
    }
    if (!media?.episodeId && !media?.liveChannelId && !media?.sportsEventId && !media?.isTrailer) {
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
    }
    const savedKey = media?.episodeId ? `ep-${media.episodeId}` : media.id
    const saved = watchedProgress[activeProfile]?.[savedKey]
    const localSaved = !media?.isTrailer ? loadPlaybackResume(activeProfile, savedKey) : null
    const bestElapsed = Math.max(
      Number(saved?.elapsedSeconds || 0),
      Number(localSaved?.elapsedSeconds || 0),
      Number(media?.elapsedSeconds || 0),
    )
    const bestProgress = Math.max(
      Number(saved?.progress || 0),
      Number(localSaved?.progress || 0),
      Number(media?.progress || 0),
    )
    setPlayingMedia(!media?.episodeId && !media?.isTrailer && (bestElapsed > 0 || bestProgress > 0)
      ? { ...media, progress: bestProgress, elapsedSeconds: bestElapsed }
      : media)
  }

  function navigatePath(path, { replace = false } = {}) {
    if (normalizePath(window.location.pathname) !== path) {
      if (replace) window.history.replaceState({}, '', path)
      else window.history.pushState({}, '', path)
    }
    setPathname(path)
  }

  function openPublicAuth(mode) {
    setAuthMode(mode)
    setShowAuth(true)
    navigatePath(mode === 'register' ? '/register' : '/login', { replace: true })
  }

  function handleAdminLogin(authSession) {
    setAuthToken(authSession.token)
    setCurrentUser(authSession.user)
    setSubscription(authSession.subscription || null)
    setLoggedIn(true)
    setSessionChecked(true)
  }

  function handleAdminLogout() {
    cineflickApi.logout()
    setAuthToken(null)
    setCurrentUser(null)
    setSubscription(null)
    setLoggedIn(false)
  }

  const startSharedPlayback = useEffectEvent(startPlayback)

  useEffect(() => {
    if (normalizedPath !== '/home') return
    const sharedMediaId = new URLSearchParams(window.location.search).get('play')
    if (!sharedMediaId || sharedPlaybackStarted.current === sharedMediaId) return
    const sharedMedia = allKnownMedia.get(sharedMediaId)
    if (!sharedMedia) return
    const frame = window.requestAnimationFrame(() => {
      if (sharedPlaybackStarted.current === sharedMediaId) return
      sharedPlaybackStarted.current = sharedMediaId
      startSharedPlayback(sharedMedia)
    })
    return () => window.cancelAnimationFrame(frame)
  }, [allKnownMedia, normalizedPath])

  if (showSplash) {
    return <SplashScreen onComplete={completeSplash} />
  }

  if (normalizedPath === '/admin') {
    return (
      <AdminPage
        isAdmin={loggedIn && currentUser?.role?.toUpperCase() === 'ADMIN'}
        user={currentUser}
        checkingSession={!sessionChecked}
        onAdminLogin={handleAdminLogin}
        onLogout={handleAdminLogout}
        onBack={() => navigatePath('/')}
      />
    )
  }

  if (playingMedia) {
    return (
      <VideoPlayer
        key={playingMedia.episodeId
          ? `ep-${playingMedia.episodeId}`
          : playingMedia.isTrailer
            ? `trailer-${playingMedia.id}`
            : playingMedia.id}
        media={playingMedia}
        profileId={activeProfile}
        plans={plans}
        hasSubscription={Boolean(subscription)}
        guestPreview={!loggedIn}
        autoplayNextEpisode={autoplayNextEpisode}
        onSubscribe={({ elapsedSeconds } = {}) => {
          if (!loggedIn) {
            setPendingGuestPlayback({
              ...playingMedia,
              elapsedSeconds: Math.max(0, Math.floor(Number(elapsedSeconds) || 0)),
              progress: 0,
            })
            setPlayingMedia(null)
            openPublicAuth('login')
            return
          }
          refreshSubscriptionState()
        }}
        onProgressUpdate={handleProgressUpdate}
        onPlayNextEpisode={(nextInfo) => {
          setPlayingMedia((curr) => ({
            ...curr,
            id: nextInfo.seriesId || curr.id,
            seriesId: nextInfo.seriesId || curr.seriesId,
            episodeId: nextInfo.nextEpisodeId,
            title: `${nextInfo.seriesTitle || curr.title} · S${nextInfo.nextSeasonNumber}:E${nextInfo.nextEpisodeNumber} ${nextInfo.nextEpisodeTitle}`,
            duration: nextInfo.nextEpisodeDuration || curr.duration,
            elapsedSeconds: 0,
            progress: 0,
          }))
        }}
        onClose={() => setPlayingMedia(null)}
      />
    )
  }

  if (!loggedIn && !showAuth && (activeNav === 'Home' || isGuestProtectedRoute)) {
    const guestIsSearch = homeSearchOpen || Boolean(search.trim() || hasActiveFilters)
    return (
      <div className="app-container min-h-screen bg-[#0f1014] text-white">
        <HomeSidebar
          activeSection={guestIsSearch ? 'Search' : homeSidebarSection}
          loggedIn={false}
          membership="FREE"
          onNavigate={() => openPublicAuth('register')}
          onSelectItem={handleHomeSidebarSelect}
          user={{ name: 'Guest' }}
        />
        <div className="fixed right-4 top-3 z-50 flex items-center gap-2 sm:right-6 sm:top-4">
          <button
            className="rounded-full border border-white/15 bg-black/50 px-3 py-2 text-xs font-semibold text-white backdrop-blur transition hover:bg-white/10 sm:px-4"
            onClick={() => openPublicAuth('login')}
            type="button"
          >
            Sign In
          </button>
          <button
            className="rounded-full bg-[#ef4444] px-3 py-2 text-xs font-bold text-white shadow-lg shadow-red-900/30 transition hover:bg-[#f87171] sm:px-4"
            onClick={() => openPublicAuth('register')}
            type="button"
          >
            Start Free
          </button>
        </div>
        <main className={guestIsSearch ? 'app-page-content w-full px-4 pb-28 sm:px-8 lg:pb-16' : 'main-content pb-28 lg:pb-16'}>
          {guestIsSearch ? (
            <SearchResultsPage
              favorites={[]}
              filters={searchFilters}
              items={visibleCatalog}
              onClose={() => {
                setHomeSearchOpen(false)
                setHomeSidebarSection('Home')
                setSearch('')
                setSearchFilters(defaultSearchFilters)
              }}
              onFavorite={() => openPublicAuth('register')}
              onFiltersChange={setSearchFilters}
              onPlay={startPlayback}
              onSearch={setSearch}
              onSelect={setSelectedMedia}
              query={search}
              trending={homeTrending || catalogItems}
            />
          ) : (
            <HomePage
              catalog={catalogItems}
              continueWatching={[]}
              extraTitles={[]}
              favorites={[]}
              featuredTitles={featuredItems}
              onPlay={startPlayback}
              onSeeAll={navigate}
              onSelect={setSelectedMedia}
              profileId="Guest"
              trending={homeTrending || []}
              userRatings={{}}
              watchCounts={{}}
            />
          )}
        </main>
        {selectedMedia && (
          <MediaModal
            media={selectedMedia}
            plans={plans}
            profileId="Guest"
            initialRating={userRatings[selectedMedia.id] || 0}
            isFavorite={false}
            onClose={() => setSelectedMedia(null)}
            onFavorite={() => openPublicAuth('register')}
            onRate={handleRateMedia}
            onSelectMedia={setSelectedMedia}
            onPlay={(target) => {
              startPlayback(target || selectedMedia)
              setSelectedMedia(null)
            }}
          />
        )}
      </div>
    )
  }

  // Show auth gate if not logged in (after all hooks)
  if (!loggedIn && showAuth) {
    return (
      <AuthPage
        initialMode={authMode}
        onBack={() => {
          setPendingGuestPlayback(null)
          setShowAuth(false)
          setActiveNav('Home')
          setHomeSidebarSection('Home')
          setHomeSearchOpen(false)
          setSearch('')
          setSearchFilters(defaultSearchFilters)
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
                    if (item.media?.id && (item.progress > 0 || item.elapsedSeconds > 0)) {
                      const localResume = loadPlaybackResume(profile, item.media.id)
                      const bestElapsed = Math.max(item.elapsedSeconds || 0, localResume?.elapsedSeconds || 0)
                      const bestProgress = Math.max(item.progress || 0, localResume?.progress || (bestElapsed > 0 ? 1 : 0))
                      map[item.media.id] = {
                        progress: bestProgress,
                        elapsedSeconds: bestElapsed,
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
          if (pendingGuestPlayback) {
            setPlayingMedia(pendingGuestPlayback)
            setPendingGuestPlayback(null)
          }
          const nextNav = profile === 'Kid' ? 'Kids' : 'Home'
          setActiveNav(nextNav)
          navigatePath(routeByNav[nextNav], { replace: true })
        }}
      />
    )
  }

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
    if (!loggedIn && !guestAccessibleRoutes.has(path)) {
      openPublicAuth('register')
      return
    }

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

  function refreshSubscriptionState() {
    if (!getAuthToken()) return
    cineflickApi.getCurrentSubscription()
      .then((sub) => {
        setSubscription(sub || null)
        setCurrentUser((u) => (u ? { ...u, plan: sub?.name || 'FREE', membership: sub?.name || 'FREE' } : u))
      })
      .catch(() => {})
  }

  function updateAutoplayNextEpisode(enabled) {
    setAutoplayNextEpisode(enabled)
    localStorage.setItem(autoplayNextEpisodeKey, String(enabled))
  }

  function handleRateMedia(mediaId, stars) {
    setUserRatings((cur) => ({ ...cur, [mediaId]: stars }))
  }

  const sharedRowProps = {
    favorites,
    onFavorite: loggedIn ? toggleFavorite : () => openPublicAuth('register'),
    onSelect: setSelectedMedia,
    onPlay: startPlayback,
  }

  const isSearchView = (homeSearchOpen || Boolean(search.trim() || hasActiveFilters)) && activeNav !== 'Games'
  const isHomeView = activeNav === 'Home' && !isSearchView
  const sidebarActiveSection = isSearchView
    ? 'Search'
    : activeNav === 'Home'
      ? homeSidebarSection
      : activeNav === 'Movies'
        ? 'Movies'
        : activeNav === 'Wildlife'
          ? 'Wildlife'
          : activeNav === 'Sports'
            ? 'Sports'
            : activeNav === 'Live TV'
              ? 'Live TV'
              : activeNav === 'Kids'
                ? 'Kids'
                : activeNav === 'Games'
                  ? 'Games'
                  : activeNav === 'My Space'
                    ? 'My Space'
                    : activeNav === 'Series'
                      ? 'TV'
                      : ['Watch History', 'Downloads', 'Parental Controls', 'Help & Support', 'Settings', 'Subscription'].includes(activeNav)
                        ? 'My Space'
                        : 'Home'

  function handleHomeSidebarSelect(sectionId) {
    if (sectionId === 'Home') {
      setHomeSidebarSection('Home')
      setHomeSearchOpen(false)
      setHomeAnchorTarget(null)
      setSearch('')
      setSearchFilters(defaultSearchFilters)
      if (activeNav !== 'Home') navigate('Home')
      else window.scrollTo({ top: 0, behavior: 'smooth' })
      return
    }
    if (sectionId === 'Search') {
      setHomeSidebarSection('Search')
      setHomeSearchOpen(true)
      return
    }
    if (sectionId === 'My Space') {
      setHomeSearchOpen(false)
      navigate('My Space')
      return
    }
    if (sectionId === 'Categories') {
      const target = 'home-categories'
      setHomeSidebarSection(sectionId)
      setHomeSearchOpen(false)
      setSearch('')
      setSearchFilters(defaultSearchFilters)
      setHomeAnchorTarget(target)
      if (activeNav !== 'Home') navigate('Home')
      return
    }
    if (sectionId === 'TV') {
      setHomeSearchOpen(false)
      navigate('Series')
      return
    }
    if (
      sectionId === 'Movies'
      || sectionId === 'Sports'
      || sectionId === 'Wildlife'
      || sectionId === 'Live TV'
      || sectionId === 'Kids'
      || sectionId === 'Games'
      || sectionId === 'Subscription'
    ) {
      setHomeSearchOpen(false)
      navigate(sectionId)
    }
  }

  function handleLogout() {
    cineflickApi.logout()
    setAuthToken(null)
    localStorage.removeItem(subscriptionPlanKey)
    localStorage.removeItem(subscriptionExpiryKey)
    localStorage.removeItem(profileWatchCountsKey)
    localStorage.removeItem(activeProfileKey)
    clearAllPlaybackResumes()
    setActiveProfile('Person')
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
    setHomeSearchOpen(false)
    navigatePath('/', { replace: true })
  }

  return (
    <div className="app-container min-h-screen bg-[#0f1014] text-white">
      <div className="min-h-screen">
        {!loggedIn && (
          <div className="fixed right-4 top-3 z-50 flex items-center gap-2 sm:right-6 sm:top-4">
            <button
              className="rounded-full border border-white/15 bg-black/50 px-3 py-2 text-xs font-semibold text-white backdrop-blur transition hover:bg-white/10 sm:px-4"
              onClick={() => openPublicAuth('login')}
              type="button"
            >
              Sign In
            </button>
            <button
              className="rounded-full bg-[#ef4444] px-3 py-2 text-xs font-bold text-white shadow-lg shadow-red-900/30 transition hover:bg-[#f87171] sm:px-4"
              onClick={() => openPublicAuth('register')}
              type="button"
            >
              Start Free
            </button>
          </div>
        )}
        <HomeSidebar
          activeSection={sidebarActiveSection}
          loggedIn={loggedIn}
          membership={subscription?.name || currentUser?.membership || 'FREE'}
          onLogout={handleLogout}
          onNavigate={(target) => {
            setHomeSearchOpen(false)
            navigate(target)
          }}
          onSelectItem={handleHomeSidebarSelect}
          user={currentUser}
        />

        <main className={isHomeView ? 'main-content pb-28 lg:pb-16' : 'app-page-content w-full px-4 pb-28 sm:px-8 lg:pb-16'}>
          {isSearchView ? (
            <SearchResultsPage
              favorites={favorites}
              filters={searchFilters}
              items={visibleCatalog}
              onClose={() => {
                setHomeSearchOpen(false)
                setHomeSidebarSection('Home')
                setSearch('')
                setSearchFilters(defaultSearchFilters)
              }}
              onFavorite={sharedRowProps.onFavorite}
              onFiltersChange={setSearchFilters}
              onPlay={startPlayback}
              onSearch={setSearch}
              onSelect={setSelectedMedia}
              query={search}
              trending={homeTrending || effectiveCatalog}
            />
          ) : activeNav === 'Home' ? (
            <HomePage
              profileId={activeProfile}
              catalog={effectiveCatalog}
              featuredTitles={featuredItems}
              extraTitles={[...favoriteItems, ...continueWatchingItems]}
              continueWatching={continueWatchingItems}
              trending={homeTrending}
              favorites={favorites}
              watchCounts={profileWatchCounts[activeProfile] || {}}
              userRatings={userRatings}
              onFavorite={toggleFavorite}
              onSelect={setSelectedMedia}
              onPlay={startPlayback}
              onRemoveContinue={removeFromContinueWatching}
              onSeeAll={navigate}
            />
          ) : activeNav === 'My Space' ? (
            <div className="mx-auto max-w-[1400px] space-y-8">
              <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-white/[0.08] bg-gradient-to-r from-[#1b1f2a] via-[#16181f] to-[#0f1014] p-6">
                <div>
                  <p className="text-[11px] font-bold uppercase tracking-[0.2em] text-[#38bdf8]">
                    My Space · {subscription?.name || currentUser?.membership || 'FREE'} Plan
                  </p>
                  <h1 className="mt-1 text-2xl font-black tracking-tight text-white sm:text-3xl">
                    {currentUser?.name || 'Your Account'}
                  </h1>
                  <p className="mt-1 text-xs text-slate-400">
                    {currentUser?.email || 'Manage your profiles, watchlist, downloads, and subscription'}
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2.5">
                  <button
                    className="cf-sidebar-premium flex items-center gap-1.5 rounded-xl px-5 py-2.5 text-xs font-bold transition"
                    onClick={() => navigate('Subscription')}
                    type="button"
                  >
                    <Icon className="h-4 w-4" name="crown" />
                    {subscription ? 'Manage Plan' : 'Subscribe Now'}
                  </button>
                  <button
                    className="flex items-center gap-1.5 rounded-xl border border-white/15 bg-white/[0.06] px-4 py-2.5 text-xs font-semibold text-white transition hover:bg-white/[0.12]"
                    onClick={() => navigate('Settings')}
                    type="button"
                  >
                    <Icon className="h-4 w-4" name="settings" />
                    Help &amp; Settings
                  </button>
                </div>
              </div>

              <AccountProfilesView
                activeProfile={activeProfile}
                onSelectProfile={(profileId) => {
                  setActiveProfile(profileId)
                  navigate(profileId === 'Kid' ? 'Kids' : 'Home')
                }}
                onProfileDeleted={(profileId) => {
                  if (profileId === activeProfile) setActiveProfile('Person')
                }}
              />

              {continueWatchingItems.length > 0 && (
                <ContentRow
                  items={continueWatchingItems}
                  onSeeAll={() => navigate('Watch History')}
                  seeAllLabel="View All"
                  title="Continue Watching"
                  variant="landscape"
                  {...sharedRowProps}
                  onSelect={startPlayback}
                />
              )}

              <ContentRow
                emptyMessage="Your Watchlist is empty. Click + on any movie or show to save it here."
                items={favoriteItems.length > 0 ? favoriteItems : effectiveCatalog.filter((m) => favorites.includes(m.id))}
                ottStyle
                title="Watchlist"
                {...sharedRowProps}
              />

              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                {[
                  { label: 'Watch History', desc: 'Resume or manage history', icon: 'clock', nav: 'Watch History' },
                  { label: 'Downloads', desc: 'Offline saved titles', icon: 'download', nav: 'Downloads' },
                  { label: 'Parental Controls', desc: 'PIN & maturity ratings', icon: 'shield', nav: 'Parental Controls' },
                  { label: 'Help & Support', desc: 'FAQs & support tickets', icon: 'info', nav: 'Help & Support' },
                ].map((item) => (
                  <button
                    className="flex items-center gap-3 rounded-2xl border border-white/[0.08] bg-[#16181f] p-4 text-left transition hover:border-[#ef4444]/50 hover:bg-[#1b1f2a]"
                    key={item.nav}
                    onClick={() => navigate(item.nav)}
                    type="button"
                  >
                    <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-white/[0.06] text-[#38bdf8]">
                      <Icon className="h-5 w-5" name={item.icon} />
                    </span>
                    <div className="min-w-0">
                      <p className="truncate text-sm font-bold text-white">{item.label}</p>
                      <p className="truncate text-[11px] text-slate-400">{item.desc}</p>
                    </div>
                  </button>
                ))}
              </div>
            </div>
          ) : activeNav === 'Movies' ? (
            <MoviesPage items={visibleCatalog} profileId={activeProfile} {...sharedRowProps} />
          ) : activeNav === 'Series' ? (
            <SeriesPage items={visibleCatalog} profileId={activeProfile} {...sharedRowProps} />
          ) : activeNav === 'Wildlife' ? (
            <WildlifePage items={visibleCatalog} {...sharedRowProps} />
          ) : activeNav === 'Live TV' ? (
            <LiveTVPage onPlay={startPlayback} />
          ) : activeNav === 'Sports' ? (
            <SportsPage onPlay={startPlayback} />
          ) : activeNav === 'Games' ? (
            <GamesPage search={search} />
          ) : activeNav === 'Kids' ? (
            <KidsPage profileId={activeProfile} {...sharedRowProps} />
          ) : activeNav === 'Watch History' ? (
            <div className="mx-auto max-w-[1440px]">
              <PageHeader title="Watch History" icon="clock" />
              <WatchHistoryView profileId={activeProfile} onSelect={setSelectedMedia} />
            </div>
          ) : activeNav === 'Downloads' ? (
            <div className="mx-auto max-w-[1440px]">
              <PageHeader title="Downloads" icon="download" />
              <DownloadsView onSelect={setSelectedMedia} />
            </div>
          ) : activeNav === 'Parental Controls' ? (
            <div className="mx-auto max-w-[1440px]">
              <PageHeader title="Parental Controls" icon="shield" />
              <ParentalControlsView />
            </div>
          ) : activeNav === 'Help & Support' ? (
            <div className="mx-auto max-w-[1440px]">
              <PageHeader title="Help & Support" icon="info" />
              <HelpSupportView />
            </div>
          ) : activeNav === 'Subscription' ? (
            <div className="mx-auto max-w-[1440px]">
              <PageHeader title="Subscription & Billing" icon="crown" />
              <SubscriptionManagementView
                onSelectMedia={(target) => {
                  const full = allKnownMedia.get(target.id) || target
                  setSelectedMedia(full)
                }}
                onSubscriptionUpdated={refreshSubscriptionState}
                plans={plans}
                subscription={subscription}
              />
            </div>
          ) : activeNav === 'Settings' ? (
            <div className="mx-auto max-w-[1440px]">
              <PageHeader title="Settings" icon="settings" />
              <SettingsPage
                user={currentUser}
                subscription={subscription}
                plans={plans}
                autoplayNextEpisode={autoplayNextEpisode}
                preferences={preferences}
                onPreferencesChange={setPreferences}
                onAutoplayNextEpisodeChange={updateAutoplayNextEpisode}
                onSubscribe={refreshSubscriptionState}
              />
            </div>
          ) : null}
        </main>
      </div>

      {/* Media Detail Modal */}
      {selectedMedia && (
        <MediaModal
          media={selectedMedia}
          plans={plans}
          profileId={activeProfile}
          initialRating={userRatings[selectedMedia.id] || 0}
          isFavorite={favorites.includes(selectedMedia.id)}
          onClose={() => setSelectedMedia(null)}
          onFavorite={() => (
            loggedIn
              ? toggleFavorite(selectedMedia.id)
              : openPublicAuth('register')
          )}
          onRate={handleRateMedia}
          onRateComplete={() => refreshHomeTrending(activeProfile)}
          onSelectMedia={setSelectedMedia}
          onSubscriptionUpdated={refreshSubscriptionState}
          onPlay={(target) => { startPlayback(target || selectedMedia); setSelectedMedia(null) }}
        />
      )}
    </div>
  )
}
