import { useEffect, useState } from 'react'
import Icon from './Icon.jsx'

function MediaModal({ media, isFavorite, onClose, onFavorite }) {
  const [isPlaying, setIsPlaying] = useState(false)
  const [rating, setRating] = useState(0)
  const [hoverRating, setHoverRating] = useState(0)

  useEffect(() => {
    const handleKey = (e) => { if (e.key === 'Escape') onClose() }
    document.body.style.overflow = 'hidden'
    window.addEventListener('keydown', handleKey)
    return () => {
      window.removeEventListener('keydown', handleKey)
      document.body.style.overflow = ''
    }
  }, [onClose])

  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center overflow-y-auto bg-black/70 p-4 backdrop-blur-sm"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-label={`${media.title} details`}
    >
      <div
        className="relative my-auto w-full max-w-[820px] overflow-hidden rounded-2xl border border-white/10 bg-midnight-900 shadow-2xl shadow-black/60"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Hero image */}
        <div className="relative aspect-[16/7] min-h-[220px] overflow-hidden bg-slate-900">
          <img
            alt={media.title}
            className="absolute inset-0 h-full w-full object-cover opacity-70"
            src={media.image}
          />
          <div className="absolute inset-0 bg-gradient-to-t from-midnight-900 via-black/10 to-black/30" />

          {/* Close */}
          <button
            aria-label="Close"
            className="absolute right-4 top-4 grid h-9 w-9 place-items-center rounded-full bg-black/50 text-white backdrop-blur hover:bg-black/70"
            onClick={onClose}
          >
            <Icon name="close" className="h-4 w-4" />
          </button>

          {/* Play/List on image */}
          <div className="absolute inset-x-7 bottom-5 flex items-center gap-3 sm:inset-x-10 sm:bottom-7">
            <button
              className="flex h-11 items-center gap-2.5 rounded-full bg-blue-500 px-6 text-sm font-bold text-white transition hover:bg-blue-400"
              onClick={() => setIsPlaying((v) => !v)}
            >
              <Icon name={isPlaying ? 'pause' : 'play'} className="h-4 w-4" />
              {isPlaying ? 'Pause' : 'Play'}
            </button>
            <button
              aria-label={isFavorite ? 'Remove from My List' : 'Add to My List'}
              className="grid h-11 w-11 place-items-center rounded-full border border-white/25 bg-white/10 text-white backdrop-blur transition hover:bg-white/20"
              onClick={onFavorite}
            >
              <Icon name={isFavorite ? 'check' : 'plus'} className="h-5 w-5" />
            </button>
            <button className="grid h-11 w-11 place-items-center rounded-full border border-white/25 bg-white/10 text-white backdrop-blur transition hover:bg-white/20">
              <Icon name="download" className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Details */}
        <div className="px-7 pb-8 pt-2 sm:px-10 sm:pb-10">
          {/* Meta chips */}
          <div className="flex flex-wrap items-center gap-x-3 gap-y-2 text-[11px] text-slate-400">
            <span className="font-bold text-blue-400">{media.rating}/10</span>
            <span className="text-white/20">|</span>
            <span>{media.year}</span>
            <span className="text-white/20">|</span>
            <span>{media.type}</span>
            <span className="text-white/20">|</span>
            <span>{media.duration}</span>
            <span className="rounded border border-white/20 px-1.5 py-0.5 text-[9px] font-semibold">HD</span>
            <span className="rounded border border-green-500/40 px-1.5 py-0.5 text-[9px] font-semibold text-green-400">CC</span>
          </div>

          <h2 className="mt-3 text-2xl font-black tracking-tight text-white sm:text-3xl">
            {media.title}
          </h2>
          <p className="mt-3 max-w-[640px] text-sm leading-6 text-slate-400">
            {media.description}
          </p>

          {/* Tags */}
          <div className="mt-5 flex flex-wrap gap-2">
            <span className="rounded-full bg-blue-500/20 px-3 py-1 text-[11px] font-medium text-blue-300">
              {media.genre}
            </span>
            <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
              Hindi · English
            </span>
            <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
              Subtitles
            </span>
            <span className="rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-400">
              Dolby Atmos
            </span>
          </div>

          {/* Rate it */}
          <div className="mt-6 flex items-center gap-2">
            <span className="text-xs font-medium text-slate-400">Rate this:</span>
            <div className="flex gap-1">
              {[1, 2, 3, 4, 5].map((s) => (
                <button
                  key={s}
                  onClick={() => setRating(s)}
                  onMouseEnter={() => setHoverRating(s)}
                  onMouseLeave={() => setHoverRating(0)}
                  className="transition"
                >
                  <Icon
                    name="star"
                    className={`h-5 w-5 ${
                      s <= (hoverRating || rating)
                        ? 'fill-amber-400 text-amber-400'
                        : 'text-slate-600'
                    }`}
                  />
                </button>
              ))}
            </div>
            {rating > 0 && (
              <span className="text-xs text-slate-500">Your rating: {rating}/5</span>
            )}
          </div>

          {/* Tabs */}
          <div className="mt-6 border-t border-white/[0.07] pt-5">
            <div className="flex gap-6 text-xs font-semibold">
              {['About', 'Cast', 'Trailers', 'Similar'].map((t) => (
                <button
                  key={t}
                  className={t === 'About'
                    ? 'border-b-2 border-blue-500 pb-2 text-white'
                    : 'pb-2 text-slate-500 hover:text-white'}
                >
                  {t}
                </button>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}

export default MediaModal
