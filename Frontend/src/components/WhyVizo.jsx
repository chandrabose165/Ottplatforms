import Icon from './Icon.jsx'

const whyVizo = [
  { icon: 'zap', title: 'AI-Powered Recommendations', desc: 'Discover content you\'ll love' },
  { icon: 'wifi', title: 'Multi-Language Support', desc: 'Watch in your preferred language' },
  { icon: 'download', title: 'Download & Watch Offline', desc: 'Entertainment, anytime' },
  { icon: 'shield', title: 'Family Friendly', desc: 'Kids mode & parental controls' },
  { icon: 'user', title: 'Watch Together', desc: 'Enjoy with your loved ones' },
  { icon: 'tv', title: 'Seamless Experience', desc: 'Across all devices' },
]

function WhyVizo() {
  return (
    <div className="mb-10 overflow-hidden rounded-2xl border border-white/[0.08] bg-gradient-to-br from-midnight-900 to-midnight-950 p-6">
      <div className="mb-5">
        <div className="flex items-center gap-2">
          <div className="flex h-7 w-7 items-center justify-center rounded-lg bg-blue-500">
            <Icon name="play" className="h-3.5 w-3.5 text-white" />
          </div>
          <span className="font-black text-white">Why Cineflick?</span>
        </div>
        <p className="mt-2 text-xs text-slate-400">
          A smarter, smoother and more personal streaming experience.
        </p>
      </div>

      <ul className="space-y-3">
        {whyVizo.map((item) => (
          <li key={item.title} className="flex items-start gap-3">
            <div className="mt-0.5 grid h-7 w-7 shrink-0 place-items-center rounded-lg bg-blue-500/20 text-blue-400">
              <Icon name={item.icon} className="h-3.5 w-3.5" />
            </div>
            <div>
              <p className="text-xs font-semibold text-white">{item.title}</p>
              <p className="text-[10px] text-slate-500">{item.desc}</p>
            </div>
          </li>
        ))}
      </ul>

      <div className="mt-6 rounded-xl border border-blue-500/30 bg-blue-500/10 p-4 text-center">
        <p className="text-xs font-semibold text-white">Stream More.</p>
        <p className="text-xs font-black text-blue-400">Feel More.</p>
        <div className="mt-2 flex items-center justify-center gap-1.5">
          <div className="flex h-5 w-5 items-center justify-center rounded bg-blue-500">
            <Icon name="play" className="h-2.5 w-2.5 text-white" />
          </div>
          <span className="text-sm font-black text-white">Cineflick</span>
        </div>
      </div>
    </div>
  )
}

export default WhyVizo
