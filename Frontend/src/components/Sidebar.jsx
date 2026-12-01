import Icon from './Icon.jsx'

const navItems = [
  { label: 'Home', icon: 'home' },
  { label: 'Movies', icon: 'movie' },
  { label: 'Series', icon: 'tv' },
  { label: 'Live TV', icon: 'live' },
  { label: 'Sports', icon: 'sports' },
  { label: 'Games', icon: 'gamepad' },
  { label: 'Kids', icon: 'kids' },
  { label: 'My List', icon: 'bookmark' },
]

const bottomItems = [
  { label: 'Settings', icon: 'settings' },
  { label: 'Help', icon: 'info' },
]

function Sidebar({ activeItem, onNavigate, isOpen, onClose }) {
  return (
    <>
      {/* Mobile overlay */}
      {isOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/60 backdrop-blur-sm lg:hidden"
          onClick={onClose}
        />
      )}

      {/* Sidebar */}
      <aside
        className={`fixed left-0 top-0 z-50 flex h-full w-[220px] flex-col border-r border-white/[0.07] bg-midnight-950 transition-transform duration-300 lg:translate-x-0 ${
          isOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        }`}
      >
        {/* Logo */}
        <div className="flex items-center gap-2.5 px-6 py-6">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-blue-500">
            <Icon name="play" className="h-4 w-4 text-white" />
          </div>
          <span className="text-xl font-black tracking-tight text-white">
            Cineflick
          </span>
        </div>

        {/* Main Nav */}
        <nav className="flex-1 overflow-y-auto px-3 py-2">
          <ul className="space-y-0.5">
            {navItems.map((item) => {
              const active = activeItem === item.label
              return (
                <li key={item.label}>
                  <button
                    onClick={() => onNavigate(item.label)}
                    className={`flex w-full items-center gap-3 rounded-xl px-4 py-2.5 text-sm font-medium transition-all ${
                      active
                        ? 'bg-blue-500/20 text-blue-400 border border-blue-500/30'
                        : 'text-slate-400 hover:bg-white/[0.05] hover:text-white'
                    }`}
                  >
                    <Icon name={item.icon} className="h-[18px] w-[18px] shrink-0" />
                    {item.label}
                    {item.label === 'Live TV' && (
                      <span className="ml-auto rounded bg-red-500 px-1.5 py-0.5 text-[9px] font-bold uppercase tracking-wide text-white">
                        Live
                      </span>
                    )}
                  </button>
                </li>
              )
            })}
          </ul>
        </nav>

        {/* Bottom nav */}
        <div className="border-t border-white/[0.07] px-3 py-3">
          {bottomItems.map((item) => (
            <button
              key={item.label}
              className="flex w-full items-center gap-3 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-500 transition hover:bg-white/[0.05] hover:text-white"
            >
              <Icon name={item.icon} className="h-[18px] w-[18px] shrink-0" />
              {item.label}
            </button>
          ))}
        </div>
      </aside>
    </>
  )
}

export default Sidebar
