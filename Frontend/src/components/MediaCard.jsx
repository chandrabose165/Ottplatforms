import { useState } from 'react'
import Icon from './Icon.jsx'

function MediaCard({ media, isFavorite, onSelect, onFavorite }) {
  const [imageFailed, setImageFailed] = useState(false)

  return (
    <article className="group relative shrink-0 w-[160px] sm:w-[180px] cursor-pointer">
      {/* Thumbnail */}
      <div
        onClick={onSelect}
        className="relative overflow-hidden rounded-xl aspect-[2/3] bg-slate-800"
      >
        {imageFailed ? (
          <div
            aria-label={`${media.title} artwork unavailable`}
            className="flex h-full flex-col items-center justify-center gap-3 bg-gradient-to-br from-slate-700 via-slate-900 to-blue-950 px-3 text-center"
            role="img"
          >
            <Icon name="play" className="h-8 w-8 text-blue-300/70" />
            <span className="text-xs font-semibold text-slate-300">{media.title}</span>
          </div>
        ) : (
          <img
            src={media.image}
            alt={media.title}
            className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-110"
            loading="lazy"
            onError={() => setImageFailed(true)}
          />
        )}

        {/* Gradient overlay on hover */}
        <div className="absolute inset-0 bg-gradient-to-t from-black/90 via-black/20 to-transparent opacity-0 transition-opacity duration-300 group-hover:opacity-100" />

        {/* Hover Controls */}
        <div className="absolute inset-0 flex flex-col justify-end p-3 opacity-0 transition-opacity duration-300 group-hover:opacity-100">
          <button
            onClick={(e) => { e.stopPropagation(); onSelect() }}
            className="mb-2 flex h-10 w-10 items-center justify-center rounded-full bg-blue-500 text-white shadow-lg shadow-blue-900/50 transition hover:bg-blue-400 active:scale-95"
          >
            <Icon name="play" className="h-4 w-4" />
          </button>
          <div className="flex items-center gap-1.5 text-[10px] text-white/70">
            <span className="flex items-center gap-0.5 text-amber-400">
              <Icon name="star" className="h-2.5 w-2.5 fill-amber-400 text-amber-400" />
              {media.rating}
            </span>
            <span className="text-white/30">•</span>
            <span>{media.year}</span>
          </div>
        </div>

        {/* Top badges */}
        <div className="absolute left-2 top-2 flex flex-col gap-1">
          {media.type === 'Series' && (
            <span className="rounded bg-blue-500/90 px-1.5 py-0.5 text-[8px] font-bold uppercase tracking-wide text-white backdrop-blur">
              Series
            </span>
          )}
        </div>

        {/* Favorite btn always visible */}
        <button
          aria-label={isFavorite ? 'Remove from My List' : 'Add to My List'}
          onClick={(e) => { e.stopPropagation(); onFavorite() }}
          className="absolute right-2 top-2 grid h-7 w-7 place-items-center rounded-full border border-white/20 bg-black/50 text-white backdrop-blur transition hover:bg-blue-500/80"
        >
          <Icon name={isFavorite ? 'check' : 'plus'} className="h-3.5 w-3.5" />
        </button>

        {/* Progress bar */}
        {media.progress > 0 && (
          <div className="absolute inset-x-0 bottom-0 h-1 bg-white/20">
            <div
              className="h-full bg-blue-500"
              style={{ width: `${media.progress}%` }}
            />
          </div>
        )}
      </div>

      {/* Info below */}
      <button onClick={onSelect} className="mt-2.5 w-full text-left">
        <p className="truncate text-[13px] font-semibold text-slate-200 transition group-hover:text-white">
          {media.title}
        </p>
        <p className="mt-0.5 truncate text-[11px] text-slate-500">
          {media.genre} <span className="px-1 text-slate-700">·</span> {media.duration}
        </p>
      </button>
    </article>
  )
}

export default MediaCard
