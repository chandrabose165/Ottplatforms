import { useEffect, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'

const defaultGenres = ['All', 'Action', 'Romance', 'Horror', 'Drama', 'Sci-fi', 'Documentary', 'Thriller']

function GenrePills({ active, onChange }) {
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
    <div className="mb-6 flex flex-wrap gap-2">
      {genres.map((genre) => (
        <button
          key={genre}
          onClick={() => onChange(genre)}
          className={`rounded-full border px-4 py-1.5 text-xs font-semibold transition ${
            active === genre
              ? 'border-blue-500 bg-blue-500 text-white'
              : 'border-white/10 bg-white/[0.04] text-slate-400 hover:border-white/25 hover:text-white'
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
