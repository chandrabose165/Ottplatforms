const genres = ['All', 'Action', 'Romance', 'Horror', 'Drama', 'Sci-fi', 'Documentary', 'Thriller']

function GenrePills({ active, onChange }) {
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
