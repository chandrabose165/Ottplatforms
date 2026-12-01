import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import ContentRow from '../components/ContentRow.jsx'
import PageHeader from '../components/PageHeader.jsx'

function KidsPage({ favorites = [], onFavorite, onSelect }) {
  const [kidsItems, setKidsItems] = useState([])

  useEffect(() => {
    let cancelled = false
    cineflickApi.getKidsCatalog()
      .then((res) => {
        if (!cancelled && Array.isArray(res)) setKidsItems(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  return (
    <>
      <PageHeader title="Kids Zone" icon="kids" />
      {kidsItems.length > 0 ? (
        <ContentRow
          title="Safe Picks for Kids"
          emoji="🎪"
          description="Family-friendly movies, animation, and adventures"
          items={kidsItems}
          favorites={favorites}
          onFavorite={onFavorite}
          onSelect={onSelect}
        />
      ) : (
        <div className="grid min-h-60 place-items-center rounded-2xl border border-dashed border-white/10 text-slate-500">
          Kid-friendly content launching soon 🎪
        </div>
      )}
    </>
  )
}

export default KidsPage
