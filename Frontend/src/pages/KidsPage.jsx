import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import ContentRow from '../components/ContentRow.jsx'
import PageHeader from '../components/PageHeader.jsx'

const KIDS_CATEGORIES = ['All', 'Movie', 'Series', 'Cartoons', 'Educational']
const AGE_GROUPS = ['All', '0-4', '5-8', '9-12']

function KidsPage({ profileId = 'Kids', favorites = [], onFavorite, onSelect }) {
  const [kidsItems, setKidsItems] = useState([])
  const [category, setCategory] = useState('All')
  const [ageGroup, setAgeGroup] = useState('All')

  useEffect(() => {
    let cancelled = false
    cineflickApi.getKidsCatalog('', 'All', category, ageGroup, profileId || 'Kids')
      .then((res) => {
        if (!cancelled && Array.isArray(res)) setKidsItems(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [ageGroup, category, profileId])

  return (
    <>
      <PageHeader title="Kids Zone" icon="kids" />
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-2">
          {KIDS_CATEGORIES.map((cat) => (
            <button
              className={`rounded-full border px-3.5 py-1.5 text-xs font-semibold transition ${
                category === cat
                  ? 'border-blue-500 bg-blue-500 text-white'
                  : 'border-white/10 bg-white/[0.04] text-slate-400 hover:border-white/25 hover:text-white'
              }`}
              key={cat}
              onClick={() => setCategory(cat)}
              type="button"
            >
              {cat}
            </button>
          ))}
        </div>
        <select
          aria-label="Filter by age group"
          className="h-9 rounded-full border border-white/10 bg-[#18181f] px-3.5 text-xs text-slate-300 outline-none"
          onChange={(e) => setAgeGroup(e.target.value)}
          value={ageGroup}
        >
          {AGE_GROUPS.map((ag) => (
            <option key={ag} value={ag}>{ag === 'All' ? 'All Age Groups' : `Ages ${ag}`}</option>
          ))}
        </select>
      </div>

      {kidsItems.length > 0 ? (
        <ContentRow
          title="Safe Picks for Kids"
          emoji="🎪"
          description="Age-verified cartoons, educational shows, and family-friendly titles"
          items={kidsItems}
          favorites={favorites}
          onFavorite={onFavorite}
          onSelect={onSelect}
        />
      ) : (
        <div className="grid min-h-60 place-items-center rounded-2xl border border-dashed border-white/10 text-slate-500">
          No kids content available yet.
        </div>
      )}
    </>
  )
}

export default KidsPage
