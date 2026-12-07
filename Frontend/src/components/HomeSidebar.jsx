import { useState } from 'react'
import Icon from './Icon.jsx'
import BrandLogo from './BrandLogo.jsx'

const SIDEBAR_ITEMS = [
  { id: 'My Space', label: 'My Space', icon: 'user' },
  { id: 'Search', label: 'Search', icon: 'search' },
  { id: 'Home', label: 'Home', icon: 'home' },
  { id: 'TV', label: 'Series', icon: 'tv' },
  { id: 'Movies', label: 'Movies', icon: 'movie' },
  { id: 'Wildlife', label: 'Wildlife', icon: 'wildlife' },
  { id: 'Sports', label: 'Sports', icon: 'sports' },
  { id: 'Live TV', label: 'Live TV', icon: 'live' },
  { id: 'Kids', label: 'Kids', icon: 'kids' },
  { id: 'Games', label: 'Games', icon: 'gamepad' },
  { id: 'Categories', label: 'Categories', icon: 'grid' },
]

const MOBILE_TABS = [
  { id: 'Home', label: 'Home', icon: 'home' },
  { id: 'Search', label: 'Search', icon: 'search' },
  { id: 'TV', label: 'Series', icon: 'tv' },
  { id: 'Movies', label: 'Movies', icon: 'movie' },
  { id: 'Sports', label: 'Sports', icon: 'sports' },
  { id: 'My Space', label: 'My Space', icon: 'user' },
]

const ACCOUNT_LINKS = [
  { label: 'Watch History', icon: 'clock' },
  { label: 'Downloads', icon: 'download' },
  { label: 'Parental Controls', icon: 'shield' },
  { label: 'Settings', icon: 'settings' },
  { label: 'Help & Support', icon: 'info' },
]

function HomeSidebar({
  activeSection = 'Home',
  user,
  loggedIn = false,
  membership = 'FREE',
  onSelectItem,
  onNavigate,
  onLogout,
}) {
  const [hovered, setHovered] = useState(false)
  const [profileMenuOpen, setProfileMenuOpen] = useState(false)

  const displayName = user?.name || 'Guest'
  const avatarInitial = displayName.trim().charAt(0).toUpperCase() || 'U'
  const hasPaidPlan = String(membership || '').toUpperCase() !== 'FREE'
  const sidebarItems = loggedIn
    ? SIDEBAR_ITEMS
    : SIDEBAR_ITEMS.filter((item) => item.id !== 'My Space')
  const mobileTabs = loggedIn
    ? MOBILE_TABS
    : MOBILE_TABS.filter((item) => item.id !== 'My Space')

  return (
    <>
      {/* Desktop / Laptop Borderless Fixed JioHotstar Left Sidebar */}
      <aside
        aria-label="Primary OTT navigation"
        className={`sidebar fixed bottom-0 left-0 top-0 z-40 hidden flex-col justify-between py-5 transition-all duration-300 lg:flex ${
          hovered
            ? 'cf-sidebar-expanded'
            : 'cf-sidebar-collapsed'
        }`}
        onMouseEnter={() => setHovered(true)}
        onMouseLeave={() => {
          setHovered(false)
          setProfileMenuOpen(false)
        }}
      >
        {/* Top Brand + Upgrade Pill */}
        <div className="cf-sidebar-header px-1">
          <button
            aria-label="Zineflix Home"
            className="cf-sidebar-brand flex w-full items-center gap-3 rounded-xl py-1 text-left transition hover:opacity-95"
            onClick={() => onSelectItem('Home')}
            type="button"
          >
            <BrandLogo
              className={`h-16 shrink-0 transition-all duration-200 ${
                hovered ? 'w-[200px] object-contain' : 'w-16 object-contain'
              }`}
            />
          </button>

          <button
            className={`cf-sidebar-premium mt-2.5 flex items-center justify-center gap-1 rounded-full transition-all duration-200 ${
              hovered ? 'w-[148px] px-3' : 'cf-sidebar-premium-collapsed ml-0.5 h-6 w-14 px-1.5'
            }`}
            onClick={() => onSelectItem('Subscription')}
            title={hasPaidPlan ? `${membership} Active` : 'Subscribe to Premium'}
            type="button"
          >
            <span className="truncate">
              {hovered ? (hasPaidPlan ? `${membership} ›` : 'Subscribe ›') : hasPaidPlan ? 'PRO' : 'Sub ›'}
            </span>
          </button>
        </div>

        {/* Vertically Centered JioHotstar Icon Rail */}
        <nav aria-label="Home sections" className="my-auto flex flex-col gap-1 px-4">
          {sidebarItems.map((item) => {
            const isActive = activeSection === item.id
            return (
              <button
                aria-current={isActive ? 'page' : undefined}
                className={`group relative flex h-10 items-center gap-4 rounded-xl px-3 text-left transition-all duration-200 ${
                  isActive ? 'text-white' : 'text-white/55 hover:text-white'
                }`}
                key={item.id}
                onClick={() => onSelectItem(item.id)}
                title={item.label}
                type="button"
              >
                {isActive && (
                  <span
                    aria-hidden="true"
                    className="absolute left-0 top-2 bottom-2 w-[3px] rounded-full bg-[#ef4444] shadow-[0_0_12px_rgba(239,68,68,0.9)]"
                  />
                )}
                <Icon
                  className={`h-[19px] w-[19px] shrink-0 transition-transform duration-200 group-hover:scale-110 ${
                    isActive
                      ? 'text-white drop-shadow-[0_0_12px_rgba(255,255,255,0.75)]'
                      : 'text-white/65 group-hover:text-white'
                  }`}
                  name={item.icon}
                />
                <span
                  className={`whitespace-nowrap text-[14px] font-semibold tracking-wide transition-all duration-200 ${
                    hovered
                      ? 'translate-x-0 opacity-100 group-hover:translate-x-0.5'
                      : 'pointer-events-none w-0 -translate-x-2 opacity-0'
                  }`}
                >
                  {item.label}
                </span>
              </button>
            )
          })}
        </nav>

        {loggedIn && (
          <div className="relative px-4">
            <button
              aria-expanded={profileMenuOpen}
              aria-haspopup="menu"
              className="flex w-full items-center gap-3 rounded-xl px-2 py-2 text-left transition hover:bg-white/[0.08]"
              onClick={() => setProfileMenuOpen((open) => !open)}
              title={`${displayName} (${membership})`}
              type="button"
            >
              <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-[#095ae5] to-[#062794] text-xs font-bold text-white ring-1 ring-white/30">
                {avatarInitial}
              </span>
              <div
                className={`min-w-0 transition-all duration-200 ${
                  hovered ? 'flex-1 translate-x-0 opacity-100' : 'pointer-events-none w-0 -translate-x-2 opacity-0'
                }`}
              >
                <p className="truncate text-xs font-bold text-white">{displayName}</p>
                <p className="truncate text-[10px] font-medium text-[#38bdf8]">{membership}</p>
              </div>
            </button>

            {profileMenuOpen && (
              <div
                className="absolute bottom-14 left-4 z-50 w-56 overflow-hidden rounded-2xl border border-white/[0.1] bg-[#141720]/95 shadow-2xl shadow-black/85 backdrop-blur-xl"
                role="menu"
              >
                <div className="border-b border-white/[0.08] px-4 py-3">
                  <p className="truncate text-xs font-bold text-white">{displayName}</p>
                  <p className="mt-0.5 text-[10px] font-semibold text-[#38bdf8]">{membership} Plan</p>
                </div>
                {ACCOUNT_LINKS.map((item) => (
                  <button
                    className="flex w-full items-center gap-3 px-4 py-2.5 text-xs font-medium text-slate-300 transition hover:bg-white/[0.06] hover:text-white"
                    key={item.label}
                    onClick={() => {
                      setProfileMenuOpen(false)
                      onNavigate?.(item.label)
                    }}
                    role="menuitem"
                    type="button"
                  >
                    <Icon className="h-3.5 w-3.5 text-slate-400" name={item.icon} />
                    {item.label}
                  </button>
                ))}
                {onLogout && (
                  <div className="border-t border-white/[0.08] p-1.5">
                    <button
                      className="flex w-full items-center gap-3 rounded-xl px-3 py-2 text-xs font-bold text-rose-400 transition hover:bg-rose-500/10"
                      onClick={() => {
                        setProfileMenuOpen(false)
                        onLogout()
                      }}
                      role="menuitem"
                      type="button"
                    >
                      <Icon className="h-3.5 w-3.5" name="logout" />
                      Log Out
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        )}
      </aside>

      {/* Mobile / Tablet Floating Top Bar */}
      <div className="cf-mobile-sidebar-header pointer-events-none fixed inset-x-0 top-0 z-30 px-4 py-3 lg:hidden">
        <div className="pointer-events-auto flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5">
            <button
              aria-label="Cineflick Home"
              className="cf-sidebar-brand flex items-center gap-2"
              onClick={() => onSelectItem('Home')}
              type="button"
            >
              <BrandLogo className="h-8 w-[124px] object-contain" />
            </button>
            <button
              className="cf-sidebar-premium flex h-7 items-center justify-center rounded-full px-3 text-[11px] font-semibold transition"
              onClick={() => onSelectItem('Subscription')}
              type="button"
            >
              {hasPaidPlan ? `${membership} ›` : 'Subscribe ›'}
            </button>
          </div>
          <div className="pointer-events-auto flex items-center gap-2">
            {loggedIn && (
              <>
                <button
                  aria-label="Search titles"
                  className="grid h-9 w-9 place-items-center rounded-full bg-white/10 text-white backdrop-blur"
                  onClick={() => onSelectItem('Search')}
                  type="button"
                >
                  <Icon className="h-4 w-4" name="search" />
                </button>
                <button
                  aria-label="Account settings"
                  className="flex h-9 w-9 items-center justify-center rounded-full bg-gradient-to-br from-[#095ae5] to-[#062794] text-xs font-bold text-white"
                  onClick={() => onNavigate?.('My Space')}
                  type="button"
                >
                  {avatarInitial}
                </button>
              </>
            )}
          </div>
        </div>
        <div className="hotstar-scroll-hide pointer-events-auto mt-2.5 flex items-center gap-2 overflow-x-auto pb-0.5">
          {[
            { id: 'Live TV', label: 'Live TV' },
            { id: 'Wildlife', label: 'Wildlife' },
            { id: 'Kids', label: 'Kids' },
            { id: 'Games', label: 'Games' },
            { id: 'Categories', label: 'Categories' },
          ].map((quick) => (
            <button
              className={`shrink-0 rounded-full border px-3 py-1 text-[11px] font-semibold transition ${
                activeSection === quick.id
                  ? 'border-[#ef4444]/60 bg-[#ef4444]/25 text-white'
                  : 'border-white/10 bg-white/[0.05] text-slate-300'
              }`}
              key={quick.id}
              onClick={() => onSelectItem(quick.id)}
              type="button"
            >
              {quick.label}
            </button>
          ))}
        </div>
      </div>

      {/* Mobile / Tablet Bottom JioHotstar Navigation Bar */}
      <nav
        aria-label="Mobile home navigation"
        className="cf-mobile-nav fixed inset-x-0 bottom-0 z-40 border-t border-white/[0.08] bg-[#0f1014]/95 px-1 py-1.5 backdrop-blur-xl lg:hidden"
      >
        <div className="grid gap-0.5" style={{ gridTemplateColumns: `repeat(${mobileTabs.length}, minmax(0, 1fr))` }}>
          {mobileTabs.map((item) => {
            const isActive = activeSection === item.id
            return (
              <button
                aria-current={isActive ? 'page' : undefined}
                className={`flex min-h-11 flex-col items-center justify-center gap-0.5 rounded-lg py-1 transition ${
                  isActive ? 'text-white' : 'text-slate-400 hover:text-white'
                }`}
                key={item.id}
                onClick={() => onSelectItem(item.id)}
                type="button"
              >
                <Icon className={`h-5 w-5 ${isActive ? 'text-[#ef4444]' : ''}`} name={item.icon} />
                <span className="max-w-full truncate px-0.5 text-[10px] font-semibold">
                  {item.label}
                </span>
              </button>
            )
          })}
        </div>
      </nav>
    </>
  )
}

export default HomeSidebar
