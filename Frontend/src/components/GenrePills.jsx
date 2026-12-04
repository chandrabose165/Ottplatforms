import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'

const defaultGenres = ['All', 'Action', 'Romance', 'Horror', 'Drama', 'Sci-fi', 'Documentary', 'Thriller']

function GenrePills({ active, onChange, lightTheme = false }) {
  const [genres, setGenres] = useState(defaultGenres)

  useEffect(() => {
    let cancelled = false
    cineflickApi.getGenres()
      .then((res) => {
        if (!cancelled && Array.isArray(res) && res.length > 0) {
          setGenres(res)
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [])

  return (
    <div className="hotstar-scroll-hide flex items-center gap-2 overflow-x-auto pb-1">
      {genres.map((genre) => (
        <button
          key={genre}
          onClick={() => onChange(genre)}
          className={`shrink-0 rounded-full border px-4 py-1.5 text-xs font-semibold transition ${
            active === genre
              ? 'border-[#f87171]/60 bg-gradient-to-r from-[#ef4444] to-[#dc2626] text-white shadow-md shadow-[#ef4444]/25'
              : lightTheme
                ? 'border-slate-200 bg-white text-slate-600 hover:border-slate-300 hover:bg-slate-50 hover:text-slate-900'
                : 'border-white/[0.1] bg-white/[0.06] text-slate-300 hover:border-white/25 hover:bg-white/[0.12] hover:text-white'
          }`}
          type="button"
        >
          {genre}
        </button>
      ))}
    </div>
  )
}

export default GenrePills
