import Icon from '../components/Icon.jsx'
import PageHeader from '../components/PageHeader.jsx'

const liveChannels = [
  { id: 1, name: 'Star Sports 1', category: 'Sports', viewers: '2.4M', color: 'from-red-700 to-red-900' },
  { id: 2, name: 'Star Plus', category: 'Entertainment', viewers: '1.1M', color: 'from-orange-700 to-orange-900' },
  { id: 3, name: 'Zee TV', category: 'Entertainment', viewers: '890K', color: 'from-red-800 to-rose-950' },
  { id: 4, name: 'Sony LIV', category: 'Movies', viewers: '650K', color: 'from-red-700 to-red-900' },
  { id: 5, name: 'News18 India', category: 'News', viewers: '420K', color: 'from-slate-600 to-slate-800' },
  { id: 6, name: 'MTV India', category: 'Music', viewers: '310K', color: 'from-orange-700 to-red-900' },
]

function LiveTVPage() {
  return (
    <>
      <PageHeader title="Live TV" icon="live" />
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {liveChannels.map((channel) => (
          <article
            className={`relative overflow-hidden rounded-2xl bg-gradient-to-br ${channel.color} p-6 transition-transform hover:-translate-y-1`}
            key={channel.id}
          >
            <div className="flex items-start justify-between">
              <div>
                <p className="text-xs font-medium text-white/60">{channel.category}</p>
                <h2 className="mt-1 text-lg font-black text-white">{channel.name}</h2>
              </div>
              <span className="flex items-center gap-1 rounded-full bg-red-500 px-2 py-1 text-[9px] font-bold uppercase tracking-wide text-white">
                <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-white" />
                Live
              </span>
            </div>
            <div className="mt-6 flex items-center justify-between">
              <span className="text-xs text-white/70">{channel.viewers} watching</span>
              <button
                aria-label={`Play ${channel.name}`}
                className="flex h-9 w-9 items-center justify-center rounded-full bg-white/20 text-white hover:bg-white/30"
                type="button"
              >
                <Icon name="play" className="h-4 w-4" />
              </button>
            </div>
          </article>
        ))}
      </div>
    </>
  )
}

export default LiveTVPage
