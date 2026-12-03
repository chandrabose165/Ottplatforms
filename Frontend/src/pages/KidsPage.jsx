import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import ContentRow from '../components/ContentRow.jsx'
import PageHeader from '../components/PageHeader.jsx'

const AGE_GROUPS = ['All', '0-4', '5-8', '9-12']
const ONLINE_CARTOONS = [
  {
    title: 'Big Buck Bunny',
    image: 'https://peach.blender.org/wp-content/uploads/poster_bunny_small.jpg',
    sourceCredit: 'Blender Foundation · CC BY 3.0',
    watchUrl: 'https://www.youtube.com/watch?v=YE7VzlLtp-4',
  },
  {
    title: 'Caminandes: Llama Drama',
    image: 'https://img.youtube.com/vi/JOhiWY7XmoY/hqdefault.jpg',
    sourceCredit: 'Official Caminandes short',
    watchUrl: 'https://www.youtube.com/watch?v=JOhiWY7XmoY',
  },
  {
    title: 'Caminandes: Gran Dillama',
    image: 'https://img.youtube.com/vi/Z4C82eyhwgU/hqdefault.jpg',
    sourceCredit: 'Official Caminandes short',
    watchUrl: 'https://www.youtube.com/watch?v=Z4C82eyhwgU',
  },
  {
    title: 'Caminandes: Llamigos',
    image: 'https://img.youtube.com/vi/SkVqJ1SGeL0/hqdefault.jpg',
    sourceCredit: 'Official Caminandes short',
    watchUrl: 'https://www.youtube.com/watch?v=SkVqJ1SGeL0',
  },
]

function KidsPage({ profileId = 'Kids', favorites = [], onFavorite, onSelect, onPlay }) {
  const [kidsItems, setKidsItems] = useState([])
  const [ageGroup, setAgeGroup] = useState('All')
  const [loadError, setLoadError] = useState('')

  useEffect(() => {
    let cancelled = false
    cineflickApi.getKidsCatalog('', 'All', 'Cartoons', ageGroup, profileId || 'Kids')
      .then((res) => {
        if (!cancelled && Array.isArray(res)) {
          setKidsItems(res)
          setLoadError('')
        }
      })
      .catch((error) => {
        if (!cancelled) setLoadError(error?.message || 'Unable to load cartoons.')
      })
    return () => { cancelled = true }
  }, [ageGroup, profileId])

  return (
    <div className="mx-auto w-full max-w-[1440px]">
      <PageHeader title="Kids Zone" icon="kids" />
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-2">
          {AGE_GROUPS.map((group) => (
            <button
              className={`rounded-full border px-4 py-1.5 text-xs font-semibold transition ${
                ageGroup === group
                  ? 'border-[#f87171]/60 bg-gradient-to-r from-[#ef4444] to-[#dc2626] text-white shadow-md shadow-[#ef4444]/25'
                  : 'border-white/10 bg-white/[0.05] text-slate-300 hover:border-white/25 hover:text-white'
              }`}
              key={group}
              onClick={() => setAgeGroup(group)}
              type="button"
            >
              {group === 'All' ? 'All Age Groups' : `Ages ${group}`}
            </button>
          ))}
        </div>
      </div>

      {loadError && <p className="mb-4 text-sm text-red-300" role="alert">{loadError}</p>}

      {kidsItems.length > 0 ? (
        <ContentRow
          title="Cartoons for Kids"
          description="Cartoons selected for this profile"
          items={kidsItems}
          favorites={favorites}
          onFavorite={onFavorite}
          onPlay={onPlay}
          onSelect={onSelect}
          ottStyle
        />
      ) : (
        <div className="mb-8 grid min-h-32 place-items-center rounded-2xl border border-dashed border-white/10 bg-[#16181f]/50 px-4 text-center text-sm text-slate-400">
          No uploaded cartoons match this age group yet. Try the online cartoons below.
        </div>
      )}

      <section aria-labelledby="online-cartoons-heading" className="pb-8">
        <div className="mb-4">
          <h2 className="text-[18px] font-bold tracking-tight text-white sm:text-[21px]" id="online-cartoons-heading">Watch Online Cartoons</h2>
          <p className="mt-1 text-xs text-slate-400">Open short animated films from Blender Foundation and Caminandes.</p>
        </div>
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
          {ONLINE_CARTOONS.map((cartoon) => (
            <a
              className="group overflow-hidden rounded-xl border border-white/10 bg-[#16181f] transition hover:-translate-y-1 hover:border-[#ef4444]/50 hover:bg-[#1b1f2a]"
              href={cartoon.watchUrl}
              key={cartoon.title}
              rel="noreferrer"
              target="_blank"
            >
              <div className="aspect-[2/3] overflow-hidden bg-[#0f1014]">
                <img
                  alt={`${cartoon.title} poster`}
                  className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
                  loading="lazy"
                  src={cartoon.image}
                />
              </div>
              <div className="space-y-1 p-3">
                <h3 className="line-clamp-2 text-sm font-bold text-white">{cartoon.title}</h3>
                <span className="text-[11px] font-semibold text-red-300">{cartoon.sourceCredit}</span>
              </div>
            </a>
          ))}
        </div>
        <p className="mt-4 text-[11px] text-slate-500">
          Big Buck Bunny poster: Blender Foundation,{' '}
          <a
            className="text-slate-400 underline hover:text-white"
            href="https://creativecommons.org/licenses/by/3.0/"
            rel="noreferrer"
            target="_blank"
          >
            CC BY 3.0
          </a>
          . Caminandes thumbnails link to the official shorts.
        </p>
      </section>
    </div>
  )
}

export default KidsPage
