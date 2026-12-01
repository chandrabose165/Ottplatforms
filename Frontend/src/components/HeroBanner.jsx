import { useRef, useState } from 'react'
import Icon from './Icon.jsx'

function HeroBanner({ slides = [], onPlay }) {
  const [activeIndex, setActiveIndex] = useState(0)
  const trackRef = useRef(null)

  if (!slides || slides.length === 0) {
    return (
      <section className="rounded-3xl border border-white/[0.08] bg-midnight-900 px-6 py-14 text-center sm:px-10">
        <p className="text-[10px] font-bold uppercase tracking-[0.22em] text-red-400">Cineflick</p>
        <h2 className="mt-2 text-2xl font-black tracking-tight text-white sm:text-3xl">
          Welcome to Cineflick
        </h2>
        <p className="mx-auto mt-2 max-w-md text-xs leading-6 text-slate-400">
          Browse Movies, Series, Live TV, Sports, Games, and Kids once content is published from the Admin workspace.
        </p>
      </section>
    )
  }

  function scrollToSlide(index) {
    const track = trackRef.current
    if (!track) return

    track.scrollTo({
      left: index * track.clientWidth,
      behavior: 'smooth',
    })
  }

  function updateActiveSlide(event) {
    const track = event.currentTarget
    setActiveIndex(Math.round(track.scrollLeft / track.clientWidth))
  }

  function stepSlide(direction) {
    const nextIndex = (activeIndex + direction + slides.length) % slides.length
    scrollToSlide(nextIndex)
  }

  return (
    <section
      aria-label="Featured titles"
      aria-roledescription="carousel"
      className="relative overflow-hidden rounded-3xl border border-white/[0.08] bg-midnight-900 shadow-xl shadow-black/20"
    >
      <div
        aria-label="Featured titles"
        className="flex snap-x snap-mandatory overflow-x-auto scroll-smooth [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
        onScroll={updateActiveSlide}
        ref={trackRef}
        tabIndex={0}
      >
        {slides.map((media, index) => {
          return (
            <article
              aria-label={`${index + 1} of ${slides.length}: ${media.title}`}
              aria-roledescription="slide"
              className="relative isolate min-h-[430px] w-full shrink-0 snap-start bg-midnight-900 sm:min-h-[450px] lg:min-h-[430px]"
              key={media.id}
            >
              {(media.backdropUrl && media.type !== 'Games' ? media.backdropUrl : media.image) ? (
                <img
                  alt=""
                  className="absolute inset-0 -z-20 h-full w-full object-cover object-[center_45%] lg:left-auto lg:w-[74%]"
                  src={media.backdropUrl && media.type !== 'Games' ? media.backdropUrl : media.image}
                />
              ) : (
                <div className="absolute inset-0 -z-20 bg-gradient-to-br from-slate-800 via-midnight-900 to-black lg:left-auto lg:w-[74%]" />
              )}
              <div className="absolute inset-0 -z-10 bg-gradient-to-r from-midnight-950 via-midnight-950/90 to-midnight-950/20" />
              <div className="absolute inset-0 -z-10 bg-gradient-to-t from-midnight-950/90 via-transparent to-midnight-950/15" />
              <div className="absolute inset-y-0 right-0 -z-10 hidden w-[45%] bg-gradient-to-l from-transparent to-midnight-950 lg:block" />

              <div className="flex min-h-[430px] max-w-[690px] flex-col justify-center px-6 pb-16 pt-9 sm:min-h-[450px] sm:px-10 lg:min-h-[430px] lg:px-12">
                <div className="mb-5 flex flex-wrap items-center gap-2">
                  <span className="inline-flex items-center gap-2 rounded-full border border-blue-300/25 bg-blue-500/15 px-3 py-1.5 text-[9px] font-bold uppercase tracking-[0.16em] text-blue-200 backdrop-blur">
                    <span className="h-1.5 w-1.5 rounded-full bg-blue-300" />
                    {media.badge || 'Cineflick Featured'}
                  </span>
                  <span className="text-[10px] font-medium uppercase tracking-[0.14em] text-white/55">
                    Featured title
                  </span>
                </div>

                <h2 className="max-w-[540px] text-4xl font-black leading-[1.02] tracking-[-0.045em] text-white sm:text-5xl lg:text-[58px]">
                  {media.title}
                </h2>
                <p className="mt-3 text-sm font-medium text-white/75 sm:text-base">
                  {media.subtitle}
                </p>

                <div className="mt-5 flex flex-wrap items-center gap-x-3 gap-y-2 text-[11px] text-slate-300">
                  <span className="flex items-center gap-1.5 font-semibold text-amber-300">
                    <Icon className="h-3.5 w-3.5 fill-amber-300 text-amber-300" name="star" />
                    {media.rating}
                  </span>
                  <span className="text-white/30">•</span>
                  <span>{media.year}</span>
                  <span className="text-white/30">•</span>
                  <span>{media.type}</span>
                  <span className="text-white/30">•</span>
                  <span>{media.duration}</span>
                </div>

                {media.languages?.length > 0 && (
                  <p className="mt-3 text-[10px] font-medium text-slate-300/80">
                    <span className="mr-1.5 font-bold uppercase tracking-wider text-slate-400">
                      Audio
                    </span>
                    {media.languages.join(' · ')}
                  </p>
                )}

                <p className="mt-4 max-w-[455px] text-xs leading-6 text-slate-300/85 sm:text-[13px]">
                  {media.description}
                </p>

                <div className="mt-6 flex flex-wrap items-center gap-3">
                  <button
                    className="flex h-11 items-center gap-2.5 rounded-xl bg-blue-500 px-5 text-xs font-bold text-white shadow-lg shadow-blue-950/40 transition hover:bg-blue-400 active:scale-[0.98]"
                    onClick={() => onPlay(media)}
                    type="button"
                  >
                    <Icon className="h-4 w-4" name="play" />
                    Watch now
                  </button>
                </div>
              </div>
            </article>
          )
        })}
      </div>

      <div className="pointer-events-none absolute inset-x-5 bottom-4 flex items-center justify-between sm:inset-x-8">
        <div className="pointer-events-auto flex items-center gap-2">
          {slides.map((media, index) => (
            <button
              aria-current={activeIndex === index ? 'true' : undefined}
              aria-label={`Show featured title ${index + 1}: ${media.title}`}
              className={`h-1.5 rounded-full transition-all ${
                activeIndex === index ? 'w-7 bg-blue-400' : 'w-1.5 bg-white/40 hover:bg-white/70'
              }`}
              key={media.id}
              onClick={() => scrollToSlide(index)}
              type="button"
            />
          ))}
          <span className="ml-1 text-[9px] font-medium tracking-[0.12em] text-white/55">
            {String(activeIndex + 1).padStart(2, '0')} / {String(slides.length).padStart(2, '0')}
          </span>
        </div>

        <div className="pointer-events-auto flex items-center gap-2">
          <button
            aria-label="Previous featured title"
            className="grid h-8 w-8 place-items-center rounded-full border border-white/20 bg-black/30 text-white/80 backdrop-blur transition hover:bg-white/15 hover:text-white"
            onClick={() => stepSlide(-1)}
            type="button"
          >
            <Icon className="h-4 w-4" name="chevronLeft" />
          </button>
          <button
            aria-label="Next featured title"
            className="grid h-8 w-8 place-items-center rounded-full border border-white/20 bg-black/30 text-white/80 backdrop-blur transition hover:bg-white/15 hover:text-white"
            onClick={() => stepSlide(1)}
            type="button"
          >
            <Icon className="h-4 w-4" name="chevronRight" />
          </button>
        </div>
      </div>
    </section>
  )
}

export default HeroBanner
