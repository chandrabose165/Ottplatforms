import { useEffect, useRef, useState } from 'react'
import { cineflickApi, getAuthToken } from '../api/cineflickApi.js'
import Icon from './Icon.jsx'
import BrandLogo from './BrandLogo.jsx'

const navLinks = ['Home', 'Movies', 'Series', 'Live TV', 'Sports', 'Games', 'Kids']
const filterOptions = {
  type: ['All', 'Movie', 'Series'],
  genre: ['All', 'Action', 'Romance', 'Horror', 'Drama', 'Sci-fi', 'Documentary', 'Thriller'],
  language: ['All', 'English', 'Telugu', 'Hindi', 'Tamil', 'Kannada', 'Malayalam'],
}
const profileLinks = [
  { icon: 'crown', label: 'Subscription' },
  { icon: 'clock', label: 'Watch History' },
  { icon: 'download', label: 'Downloads' },
  { icon: 'shield', label: 'Parental Controls' },
  { icon: 'info', label: 'Help & Support' },
  { icon: 'settings', label: 'Settings' },
]

function TopBar({
  search,
  onSearch,
  autoFocusSearch = false,
  filters,
  onFiltersChange,
  activeNav,
  user,
  membership,
  onNavigate,
  onLogout,
  showBrand = true,
  showNavigation = true,
  sidebarLayout = false,
}) {
  const searchInputRef = useRef(null)
  const [focused, setFocused] = useState(false)
  const [filtersOpen, setFiltersOpen] = useState(false)
  const [avatarOpen, setAvatarOpen] = useState(false)
  const [notificationsOpen, setNotificationsOpen] = useState(false)
  const [notifications, setNotifications] = useState({ unreadCount: 0, items: [] })
  const activeFilterCount = Object.values(filters).filter((value) => value !== 'All').length
  const displayName = user?.name || 'Varisa Chandrabose'
  const displayEmail = user?.email || 'varisa@gmail.com'
  const avatarInitial = displayName.trim().charAt(0).toUpperCase() || 'V'

  useEffect(() => {
    if (!autoFocusSearch) return
    const input = searchInputRef.current
    if (!input) return
    input.focus()
    const len = input.value.length
    input.setSelectionRange(len, len)
  }, [autoFocusSearch])

  useEffect(() => {
    if (!getAuthToken()) return undefined
    let cancelled = false
    cineflickApi.getNotifications()
      .then((res) => {
        if (!cancelled && res) setNotifications(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [user?.id])

  async function markRead(id) {
    try {
      const updated = await cineflickApi.markNotificationRead(id)
      if (updated) setNotifications(updated)
    } catch {
      // ignore if offline
    }
  }

  async function markAllRead() {
    try {
      const updated = await cineflickApi.markAllNotificationsRead()
      if (updated) setNotifications(updated)
    } catch {
      // ignore if offline
    }
  }

  function updateFilter(key, value) {
    onFiltersChange({ ...filters, [key]: value })
  }

  function clearFilters() {
    onFiltersChange({ type: 'All', genre: 'All', language: 'All' })
  }

  function selectProfileLink(label) {
    setAvatarOpen(false)
    onNavigate(label)
  }

  return (
    <header className={`sticky top-0 z-30 border-b border-white/[0.07] bg-midnight-950/90 backdrop-blur-md ${sidebarLayout ? 'hidden lg:block' : ''}`}>
      <div className={`mx-auto flex h-16 max-w-[1400px] items-center gap-2 px-3 sm:gap-3 sm:px-6 lg:px-10 ${sidebarLayout ? 'lg:pl-[288px]' : ''}`}>
        {showBrand && (
          <button
            aria-label="Go to Cineflick home"
            className="flex shrink-0 items-center gap-2"
            onClick={() => onNavigate('Home')}
            type="button"
          >
            <BrandLogo className="h-7 w-28 object-contain sm:h-9 sm:w-44" />
          </button>
        )}

        {showNavigation && (
          <nav
            aria-label="Main navigation"
            className="ml-2 min-w-0 flex-1 overflow-x-auto [scrollbar-width:none] sm:ml-12 [&::-webkit-scrollbar]:hidden"
          >
            <div className="flex min-w-max items-center gap-0.5 sm:gap-1">
              {navLinks.map((link) => (
                <button
                  aria-current={activeNav === link ? 'page' : undefined}
                  className={`shrink-0 whitespace-nowrap rounded-full px-2.5 py-1.5 text-[10px] font-medium transition sm:px-3 sm:text-xs lg:px-3.5 lg:text-sm ${
                    activeNav === link
                      ? 'bg-red-600 text-white'
                      : 'text-slate-400 hover:bg-white/[0.07] hover:text-white'
                  }`}
                  key={link}
                  onClick={() => onNavigate(link)}
                  type="button"
                >
                  {link}
                </button>
              ))}
            </div>
          </nav>
        )}

        <div
          className={`relative w-[112px] shrink-0 sm:w-44 md:w-56 lg:w-64 ${sidebarLayout ? 'lg:ml-auto' : ''}`}
          onBlur={(event) => {
            if (!event.currentTarget.contains(event.relatedTarget)) {
              setFocused(false)
              setFiltersOpen(false)
            }
          }}
        >
          <label
            className={`flex h-9 items-center gap-1.5 rounded-full border bg-white/[0.05] px-2 transition sm:gap-2 sm:px-3 ${
              focused ? 'border-blue-500/50' : 'border-white/[0.1]'
            }`}
          >
            <Icon className="h-4 w-4 shrink-0 text-slate-400" name="search" />
            <input
              aria-label="Search movies and series"
              aria-expanded={filtersOpen}
              aria-haspopup="dialog"
              className="w-full min-w-0 bg-transparent text-[10px] text-white placeholder-slate-500 outline-none sm:text-xs"
              onChange={(event) => onSearch(event.target.value)}
              onFocus={() => {
                setFocused(true)
                setFiltersOpen(true)
              }}
              placeholder="Search..."
              ref={searchInputRef}
              value={search}
            />
            {activeFilterCount > 0 && (
              <span className="grid h-4 w-4 shrink-0 place-items-center rounded-full bg-red-500 text-[9px] font-bold text-white">
                {activeFilterCount}
              </span>
            )}
          </label>

          {filtersOpen && (
            <div
              aria-label="Search filters"
              className="absolute right-0 top-[calc(100%+0.5rem)] z-50 w-[min(320px,calc(100vw-1.5rem))] rounded-2xl border border-white/10 bg-[#111116]/[0.98] p-4 shadow-2xl shadow-black/60 backdrop-blur-xl"
              role="dialog"
            >
              <div className="mb-4 flex items-center justify-between">
                <h2 className="text-sm font-bold text-white">Filter titles</h2>
                <button
                  className="text-[11px] font-semibold text-red-400 transition hover:text-red-300 disabled:text-slate-600"
                  disabled={activeFilterCount === 0}
                  onClick={clearFilters}
                  type="button"
                >
                  Clear filters
                </button>
              </div>
              <div className="grid gap-3">
                {[
                  ['type', 'Type'],
                  ['genre', 'Genre'],
                  ['language', 'Audio language'],
                ].map(([key, label]) => (
                  <label className="grid gap-1.5" key={key}>
                    <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                      {label}
                    </span>
                    <select
                      className="h-10 rounded-xl border border-white/10 bg-[#1b1b22] px-3 text-xs text-white outline-none transition focus:border-red-500/60"
                      onChange={(event) => updateFilter(key, event.target.value)}
                      value={filters[key]}
                    >
                      {filterOptions[key].map((option) => (
                        <option key={option} value={option}>
                          {option === 'All' ? `All ${label.toLowerCase()}s` : option}
                        </option>
                      ))}
                    </select>
                  </label>
                ))}
              </div>
              <button
                className="mt-4 w-full rounded-xl bg-red-600 py-2.5 text-xs font-bold text-white transition hover:bg-red-500"
                onClick={() => setFiltersOpen(false)}
                type="button"
              >
                Done
              </button>
            </div>
          )}
        </div>

        <div className="relative shrink-0">
          <button
            aria-label="Notifications"
            className="relative grid h-8 w-8 shrink-0 place-items-center rounded-full text-slate-300 transition hover:bg-white/10 hover:text-white sm:h-9 sm:w-9"
            onClick={() => {
              setAvatarOpen(false)
              setNotificationsOpen((open) => !open)
            }}
            type="button"
          >
            <Icon className="h-4 w-4" name="bell" />
            {(notifications.unreadCount > 0 || notifications.items.length === 0) && (
              <span className="absolute right-1.5 top-1.5 h-2 w-2 rounded-full bg-blue-500 ring-2 ring-midnight-950" />
            )}
          </button>

          {notificationsOpen && (
            <div
              className="absolute right-0 top-12 z-50 w-72 overflow-hidden rounded-2xl border border-white/[0.1] bg-[#111116]/95 shadow-2xl shadow-black/60 backdrop-blur-xl"
              onMouseLeave={() => setNotificationsOpen(false)}
              role="dialog"
            >
              <div className="flex items-center justify-between border-b border-white/[0.07] px-4 py-3">
                <p className="text-xs font-bold text-white">Notifications</p>
                {notifications.unreadCount > 0 && (
                  <button
                    className="text-[10px] font-semibold text-blue-400 hover:text-blue-300"
                    onClick={markAllRead}
                    type="button"
                  >
                    Mark all read
                  </button>
                )}
              </div>
              <div className="max-h-72 divide-y divide-white/[0.06] overflow-y-auto">
                {notifications.items.length > 0 ? notifications.items.map((item) => (
                  <button
                    className={`block w-full px-4 py-3 text-left transition hover:bg-white/[0.04] ${
                      item.read ? 'opacity-60' : ''
                    }`}
                    key={item.id}
                    onClick={() => markRead(item.id)}
                    type="button"
                  >
                    <p className="text-xs font-semibold text-white">{item.title}</p>
                    <p className="mt-1 text-[11px] text-slate-400">{item.message}</p>
                  </button>
                )) : (
                  <p className="px-4 py-6 text-center text-xs text-slate-500">You are all caught up.</p>
                )}
              </div>
            </div>
          )}
        </div>

        <div className="relative shrink-0">
          <button
            aria-expanded={avatarOpen}
            aria-haspopup="menu"
            aria-label="Open profile menu"
            className="flex h-8 w-8 items-center justify-center rounded-full bg-gradient-to-br from-blue-500 to-violet-600 text-xs font-bold text-white shadow-lg shadow-blue-900/40 ring-2 ring-transparent transition hover:ring-blue-500/50 sm:h-9 sm:w-9 sm:text-sm"
            onClick={() => setAvatarOpen((open) => !open)}
            type="button"
          >
            {avatarInitial}
          </button>

          {avatarOpen && (
            <div
              className="absolute right-0 top-12 z-50 w-56 overflow-hidden rounded-2xl border border-white/[0.1] bg-[#111116]/95 shadow-2xl shadow-black/60 backdrop-blur-xl"
              onMouseLeave={() => setAvatarOpen(false)}
              role="menu"
            >
              <div className="border-b border-white/[0.07] px-4 py-3">
                <p className="text-sm font-bold text-white">{displayName}</p>
                <p className="mt-0.5 truncate text-[11px] text-slate-500">{displayEmail}</p>
                <span className="mt-1.5 inline-flex items-center gap-1 rounded-full bg-red-500/15 px-2 py-0.5 text-[9px] font-bold text-red-300">
                  <Icon className="h-2.5 w-2.5" name="crown" />
                  {membership}
                </span>
              </div>

              {profileLinks.map((item) => (
                <button
                  className="flex w-full items-center gap-3 px-4 py-2.5 text-xs font-medium text-slate-400 transition hover:bg-white/[0.05] hover:text-white"
                  key={item.label}
                  onClick={() => selectProfileLink(item.label)}
                  role="menuitem"
                  type="button"
                >
                  <Icon className="h-3.5 w-3.5" name={item.icon} />
                  {item.label}
                </button>
              ))}

              <div className="border-t border-white/[0.07] p-2">
                <button
                  className="flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-xs font-bold text-red-400 transition hover:bg-red-500/10"
                  onClick={() => {
                    setAvatarOpen(false)
                    onLogout?.()
                  }}
                  role="menuitem"
                  type="button"
                >
                  <Icon className="h-3.5 w-3.5" name="logout" />
                  Log Out
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </header>
  )
}

export default TopBar
