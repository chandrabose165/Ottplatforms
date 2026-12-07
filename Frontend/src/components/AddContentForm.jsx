import { cloneElement, useEffect, useId, useRef, useState } from 'react'
import { catalog } from '../data/catalog.js'
import {
  formatDurationInput,
  isValidDurationInput,
  splitDurationInput,
  updateDurationPart,
} from '../utils/duration.js'
import Icon from './Icon.jsx'

const steps = [
  'Common information',
  'Content type & details',
  'Artwork & media',
  'Publishing information',
  'Rights & discoverability',
]

const inputClass =
  'h-10 w-full rounded-xl border border-white/10 bg-white/[0.04] px-3 text-xs text-white outline-none placeholder:text-slate-500 focus:border-red-500/60 disabled:cursor-not-allowed disabled:opacity-60'
const textareaClass =
  'min-h-24 w-full rounded-xl border border-white/10 bg-white/[0.04] px-3 py-2 text-xs text-white outline-none placeholder:text-slate-500 focus:border-red-500/60 disabled:cursor-not-allowed disabled:opacity-60'
const secondaryButtonClass =
  'rounded-lg border border-white/10 px-3 py-2 text-[11px] font-semibold text-slate-300 transition hover:border-white/25 hover:bg-white/[0.05] hover:text-white'
const primaryButtonClass =
  'rounded-lg bg-red-600 px-4 py-2.5 text-[11px] font-bold text-white transition hover:bg-red-500 disabled:cursor-not-allowed disabled:opacity-50'

const availableLanguages = [...new Set([
  ...catalog.flatMap((item) => item.languages || []),
  'Telugu', 'Hindi', 'Tamil', 'Malayalam', 'Kannada', 'English',
])].sort()
const availableGenres = [...new Set([
  ...catalog.map((item) => item.genre).filter(Boolean),
  'Action', 'Drama', 'Romance', 'Comedy', 'Thriller', 'Horror', 'Sci-fi', 'Documentary',
])].sort()

const crewRoles = [
  'Director',
  'Producer',
  'Writer',
  'Music Director',
  'Cinematographer',
  'Editor',
]

function createId(prefix) {
  const randomId = globalThis.crypto?.randomUUID?.()
  return `${prefix}-${randomId || `${Date.now()}-${Math.random().toString(36).slice(2)}`}`
}

function createInitialForm() {
  return {
    contentId: createId('content'),
    title: '',
    originalTitle: '',
    description: '',
    releaseDate: '',
    country: '',
    subgenre: '',
    tags: '',
    originalLanguages: [],
    dubbingLanguages: [],
    genres: [],
    certification: '',
    certificateFile: null,
    ageRestriction: 'No',
    kidsFriendly: false,
    contentCategory: '',
    targetAgeGroup: '',
    cast: [],
    crew: [],
    type: 'Movie',
    movie: {
      runtime: '',
      trailerUrl: '',
      trailerFile: null,
      playbackUrl: '',
      videoFile: null,
      imdbId: '',
      rating: '',
    },
    series: {
      status: 'Ongoing',
      lastAirDate: '',
      imdbId: '',
      rating: '',
      voteCount: '',
      seasons: [],
    },
    artwork: {
      poster: null,
      posterUrl: '',
      posterCleared: false,
      backdrop: null,
      backdropUrl: '',
      backdropCleared: false,
      logo: null,
      logoUrl: '',
      thumbnail: null,
      thumbnailUrl: '',
      thumbnailCleared: false,
      socialImage: null,
      socialImageUrl: '',
    },
    rights: {
      productionCompany: '',
      copyrightOwner: '',
      licenseStart: '',
      licenseExpiry: '',
      territories: '',
    },
    access: {
      type: 'Premium',
      subscriptionPlan: 'Premium',
      availabilityStart: '',
      availabilityEnd: '',
      countriesRestricted: '',
      loginRequired: true,
      subscriptionRequired: true,
    },
    publishing: {
      status: 'Published',
      featured: false,
      trending: false,
      recentlyAdded: false,
      topRated: false,
      popular: false,
      homepage: true,
      searchVisible: true,
      publishAt: '',
      availableUntil: '',
      priority: '0',
      slug: '',
      seoTitle: '',
      metaDescription: '',
      seoKeywords: '',
    },
  }
}

function toLocalDateTimeInputValue(value) {
  if (!value) return ''
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) return value
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function createFormFromContent(content, defaultKidsFriendly = false) {
  if (!content) {
    const initial = createInitialForm()
    if (defaultKidsFriendly) {
      initial.kidsFriendly = true
      initial.contentCategory = 'Cartoons'
      initial.targetAgeGroup = '5-8'
      initial.certification = 'U'
    }
    return initial
  }

  const defaults = createInitialForm()
  const source = content.formData || content
  const type = source.type === 'Series' || source.type === 'Web Series'
    ? 'Web Series'
    : 'Movie'
  const seasons = Array.isArray(source.series?.seasons)
    ? source.series.seasons
    : Array.isArray(content.seasons) ? content.seasons : []

  return {
    ...defaults,
    ...source,
    contentId: source.contentId || content.contentId || content.id || defaults.contentId,
    title: source.title || content.title || '',
    originalTitle: source.originalTitle || content.originalTitle || '',
    description: source.description || content.description || '',
    releaseDate: source.releaseDate || content.releaseDate || (content.year ? `${content.year}-01-01` : ''),
    country: source.country || content.country || '',
    originalLanguages: Array.isArray(source.originalLanguages)
      ? [...source.originalLanguages]
      : Array.isArray(content.languages) && content.languages.length
        ? [...content.languages]
        : (content.originalLanguage ? [content.originalLanguage] : []),
    dubbingLanguages: Array.isArray(source.dubbingLanguages) ? [...source.dubbingLanguages] : [],
    genres: Array.isArray(source.genres)
      ? [...source.genres]
      : Array.isArray(content.genres) ? [...content.genres] : content.genre ? [content.genre] : [],
    certification: source.certification || content.certification || content.ageRating || '',
    certificateFile: source.certificateFile || null,
    ageRestriction: source.ageRestriction || defaults.ageRestriction,
    kidsFriendly: Boolean(source.kidsFriendly ?? content.kidsFriendly ?? defaultKidsFriendly),
    contentCategory: source.contentCategory || content.contentCategory || '',
    targetAgeGroup: source.targetAgeGroup || content.targetAgeGroup || '',
    subgenre: source.subgenre || '',
    tags: Array.isArray(source.tags)
      ? source.tags.join(', ')
      : Array.isArray(content.tags) ? content.tags.join(', ') : (source.tags || content.tags || ''),
    cast: Array.isArray(source.cast) ? source.cast.map((person) => ({ ...person })) : [],
    crew: Array.isArray(source.crew) ? source.crew.map((person) => ({ ...person })) : [],
    type,
    movie: {
      ...defaults.movie,
      ...source.movie,
      runtime: formatDurationInput(source.movie?.runtime || (type === 'Movie' ? content.duration : '')),
      imdbId: source.movie?.imdbId || (type === 'Movie' ? content.imdb || '' : ''),
      rating: source.movie?.rating || (type === 'Movie' ? content.rating || '' : ''),
      trailerUrl: source.movie?.trailerUrl || (type === 'Movie' ? content.trailerUrl || '' : ''),
    },
    series: {
      ...defaults.series,
      ...source.series,
      status: source.series?.status || content.seriesStatus || defaults.series.status,
      imdbId: source.series?.imdbId || (type === 'Web Series' ? content.imdb || '' : ''),
      rating: source.series?.rating || (type === 'Web Series' ? content.rating || '' : ''),
      seasons: seasons.map((season, seasonIndex) => {
        const poster = season.poster
        return {
          ...season,
          id: season.id || createId('season'),
          number: season.number ?? seasonIndex + 1,
          name: season.name || '',
          description: season.description || '',
          poster: typeof poster === 'string' ? null : poster || null,
          posterUrl: season.posterUrl || (typeof poster === 'string' ? poster : ''),
          releaseDate: season.releaseDate || '',
          episodes: (Array.isArray(season.episodes) ? season.episodes : []).map((episode, episodeIndex) => {
            const thumbnail = episode.thumbnail
            return {
              ...episode,
              id: episode.id || createId('episode'),
              number: episode.number ?? episodeIndex + 1,
              title: episode.title || '',
              description: episode.description || '',
              runtime: formatDurationInput(episode.runtime || episode.duration || ''),
              releaseDate: episode.releaseDate || '',
              thumbnail: typeof thumbnail === 'string' ? null : thumbnail || null,
              thumbnailUrl: episode.thumbnailUrl || (typeof thumbnail === 'string' ? thumbnail : ''),
              videoFile: episode.videoFile || null,
              videoUrl: episode.videoUrl || '',
              trailerUrl: episode.trailerUrl || '',
              subtitles: Array.isArray(episode.subtitles) ? [...episode.subtitles] : [],
              originalLanguages: Array.isArray(episode.originalLanguages) ? [...episode.originalLanguages] : [],
              dubbingLanguages: Array.isArray(episode.dubbingLanguages) ? [...episode.dubbingLanguages] : [],
              cast: Array.isArray(episode.cast) ? episode.cast.map((person) => ({ ...person })) : [],
              crew: Array.isArray(episode.crew) ? episode.crew.map((person) => ({ ...person })) : [],
              useSeriesLanguages: episode.useSeriesLanguages !== false,
              useSeriesCredits: episode.useSeriesCredits !== false,
              expanded: Boolean(episode.expanded),
              editing: Boolean(episode.editing),
            }
          }),
          expanded: Boolean(season.expanded),
          editing: Boolean(season.editing),
        }
      }),
    },
    artwork: {
      ...defaults.artwork,
      ...(source.artwork || {}),
      poster: typeof source.artwork?.poster === 'string' ? null : source.artwork?.poster || null,
      posterUrl: source.artwork?.posterUrl
        || (typeof source.artwork?.poster === 'string' ? source.artwork.poster : content.image || ''),
      backdrop: typeof source.artwork?.backdrop === 'string' ? null : source.artwork?.backdrop || null,
      backdropUrl: source.artwork?.backdropUrl
        || (typeof source.artwork?.backdrop === 'string' ? source.artwork.backdrop : content.backdropUrl || ''),
      logo: typeof source.artwork?.logo === 'string' ? null : source.artwork?.logo || null,
      logoUrl: source.artwork?.logoUrl
        || (typeof source.artwork?.logo === 'string' ? source.artwork.logo : ''),
      thumbnail: typeof source.artwork?.thumbnail === 'string' ? null : source.artwork?.thumbnail || null,
      thumbnailUrl: source.artwork?.thumbnailUrl
        || (typeof source.artwork?.thumbnail === 'string' ? source.artwork.thumbnail : content.thumbnailUrl || ''),
      socialImage: typeof source.artwork?.socialImage === 'string' ? null : source.artwork?.socialImage || null,
      socialImageUrl: source.artwork?.socialImageUrl
        || (typeof source.artwork?.socialImage === 'string' ? source.artwork.socialImage : ''),
    },
    rights: {
      ...defaults.rights,
      ...(source.rights || {}),
    },
    access: (() => {
      const resolvedType = source.access?.type
        || (String(content.accessTier || '').toUpperCase() === 'FREE' ? 'Free' : 'Premium')
      const isFree = resolvedType === 'Free'
      return {
        ...defaults.access,
        ...(source.access || {}),
        type: resolvedType,
        loginRequired: source.access?.loginRequired ?? !isFree,
        subscriptionRequired: source.access?.subscriptionRequired ?? !isFree,
      }
    })(),
    publishing: (() => {
      const mappedPublishAt = toLocalDateTimeInputValue(source.publishing?.publishAt || content.publishAt)
      const mappedAvailableUntil = toLocalDateTimeInputValue(source.publishing?.availableUntil || content.availableUntil)
      const isFutureScheduled = Boolean(
        content.published
        && content.publishAt
        && !Number.isNaN(new Date(content.publishAt).getTime())
        && new Date(content.publishAt) > new Date(),
      )
      return {
        ...defaults.publishing,
        ...source.publishing,
        featured: Boolean(source.publishing?.featured ?? content.featured),
        publishAt: mappedPublishAt,
        availableUntil: mappedAvailableUntil,
        status: source.publishing?.status
          || (isFutureScheduled ? 'Scheduled' : (content.status || (content.published ? 'Published' : 'Draft'))),
      }
    })(),
  }
}

function sameFormValue(left, right) {
  if (Object.is(left, right)) return true
  if (!left || !right || typeof left !== 'object' || typeof right !== 'object') return false
  if (typeof File !== 'undefined' && (left instanceof File || right instanceof File)) {
    return left === right
  }
  if (Array.isArray(left) !== Array.isArray(right)) return false
  const ignoredKeys = new Set(['expanded', 'editing'])
  const leftKeys = Object.keys(left).filter((key) => !ignoredKeys.has(key))
  const rightKeys = Object.keys(right).filter((key) => !ignoredKeys.has(key))
  return leftKeys.length === rightKeys.length
    && leftKeys.every((key) => Object.prototype.hasOwnProperty.call(right, key)
      && sameFormValue(left[key], right[key]))
}

function Field({ label, htmlFor, required = false, error, hint, children }) {
  const generatedId = useId()
  const fieldId = htmlFor || generatedId
  const errorId = `${fieldId}-error`

  return (
    <div className="min-w-0">
      <label
        className="mb-1.5 block text-[10px] font-semibold text-slate-400"
        htmlFor={fieldId}
      >
        {label}
        {required && <span className="ml-1 text-red-400">*</span>}
      </label>
      {cloneElement(children, {
        id: fieldId,
        'aria-invalid': error ? true : undefined,
        'aria-describedby': error ? errorId : undefined,
      })}
      {hint && <p className="mt-1.5 text-[10px] leading-4 text-slate-500">{hint}</p>}
      {error && <p className="mt-1.5 text-[10px] text-red-400" id={errorId}>{error}</p>}
    </div>
  )
}

function DurationFields({ value, onChange, labelPrefix, disabled = false }) {
  const parts = splitDurationInput(value)
  const fields = [
    { label: 'Hours', max: undefined },
    { label: 'Minutes', max: 59 },
    { label: 'Seconds', max: 59 },
  ]

  return (
    <div className="grid grid-cols-3 gap-2">
      {fields.map((field, index) => (
        <label className="min-w-0" key={field.label}>
          <span className="mb-1 block text-[9px] font-medium text-slate-500">{field.label}</span>
          <input
            aria-label={`${labelPrefix} ${field.label.toLowerCase()}`}
            className={inputClass}
            disabled={disabled}
            max={field.max}
            min="0"
            onChange={(event) => onChange(updateDurationPart(value, index, event.target.value))}
            placeholder="0"
            step="1"
            type="number"
            value={parts[index]}
          />
        </label>
      ))}
    </div>
  )
}

function SectionHeading({ title, description, action }) {
  return (
    <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
      <div>
        <h3 className="text-sm font-bold text-white">{title}</h3>
        {description && <p className="mt-1 text-[11px] leading-5 text-slate-500">{description}</p>}
      </div>
      {action}
    </div>
  )
}

function SearchableMultiSelect({
  label,
  options,
  value,
  onChange,
  placeholder = 'Search options',
  disabled = false,
}) {
  const id = useId()
  const [query, setQuery] = useState('')
  const normalizedQuery = query.trim().toLowerCase()
  const filteredOptions = options.filter((option) =>
    option.toLowerCase().includes(normalizedQuery),
  )

  function toggleOption(option) {
    onChange(
      value.includes(option)
        ? value.filter((selected) => selected !== option)
        : [...value, option],
    )
  }

  return (
    <div>
      <label className="mb-1.5 block text-[10px] font-semibold text-slate-400" htmlFor={id}>
        {label}
      </label>
      <input
        autoComplete="off"
        className={inputClass}
        disabled={disabled}
        id={id}
        onChange={(event) => setQuery(event.target.value)}
        placeholder={placeholder}
        type="search"
        value={query}
      />
      <div
        aria-label={`${label} options`}
        className="mt-2 flex max-h-28 flex-wrap gap-1.5 overflow-y-auto rounded-xl border border-white/[0.07] bg-black/10 p-2"
      >
        {filteredOptions.length > 0 ? filteredOptions.map((option) => (
          <button
            aria-pressed={value.includes(option)}
            className={`rounded-full border px-2.5 py-1 text-[10px] font-medium transition ${
              value.includes(option)
                ? 'border-red-500/50 bg-red-500/15 text-red-200'
                : 'border-white/10 bg-white/[0.03] text-slate-400 hover:border-white/25 hover:text-white'
            }`}
            key={option}
            onClick={() => toggleOption(option)}
            disabled={disabled}
            type="button"
          >
            {option}
          </button>
        )) : (
          <p className="px-1 py-1 text-[10px] text-slate-500">No matching options.</p>
        )}
      </div>
      {value.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {value.map((option) => (
            <span
              className="inline-flex items-center gap-1 rounded-full bg-red-500/10 px-2.5 py-1 text-[10px] text-red-200"
              key={option}
            >
              {option}
              <button
                aria-label={`Remove ${option} from ${label}`}
                className="rounded-full text-red-200/70 hover:text-white"
                onClick={() => toggleOption(option)}
                disabled={disabled}
                type="button"
              >
                ×
              </button>
            </span>
          ))}
        </div>
      )}
    </div>
  )
}

function ImagePreview({ file, src, alt }) {
  const imageRef = useRef(null)

  useEffect(() => {
    if (!file) return undefined

    const previewUrl = URL.createObjectURL(file)
    if (imageRef.current) imageRef.current.src = previewUrl

    return () => URL.revokeObjectURL(previewUrl)
  }, [file])

  return (
    <img
      alt={alt}
      className="h-full w-full object-cover"
      ref={imageRef}
      src={file ? undefined : src || undefined}
    />
  )
}

function ImageFilePicker({
  label,
  file,
  previewUrl = '',
  onChange,
  onClear,
  optional = true,
  disabled = false,
}) {
  const id = useId()
  const inputRef = useRef(null)

  function selectFile(event) {
    const selectedFile = event.target.files?.[0]
    if (selectedFile) onChange(selectedFile)
    event.target.value = ''
  }

  return (
    <div>
      <label className="mb-1.5 block text-[10px] font-semibold text-slate-400" htmlFor={id}>
        {label}
        {optional && <span className="ml-1 font-normal text-slate-600">Optional</span>}
      </label>
      <input
        accept="image/*"
        className="block w-full text-[10px] text-slate-400 file:mr-3 file:rounded-lg file:border-0 file:bg-white/[0.08] file:px-3 file:py-2 file:text-[10px] file:font-semibold file:text-slate-200 hover:file:bg-white/[0.14]"
        id={id}
        onChange={selectFile}
        ref={inputRef}
        disabled={disabled}
        type="file"
      />
      {(file || previewUrl) && (
        <div className="mt-3 flex items-center gap-3 rounded-xl border border-white/[0.08] bg-black/10 p-2">
          <div className="h-16 w-14 shrink-0 overflow-hidden rounded-lg bg-slate-800">
            <ImagePreview alt={`${label} preview`} file={file} src={previewUrl} />
          </div>
          <p className="min-w-0 flex-1 truncate text-[10px] text-slate-300">
            {file?.name || 'Current image'}
          </p>
          <button
            className={secondaryButtonClass}
            disabled={disabled}
            onClick={() => {
              if (onClear) onClear()
              else onChange(null)
              if (inputRef.current) inputRef.current.value = ''
            }}
            type="button"
          >
            Remove
          </button>
        </div>
      )}
    </div>
  )
}

function MediaFilePicker({
  label,
  file,
  onChange,
  accept,
  multiple = false,
  hint,
  disabled = false,
}) {
  const id = useId()
  const inputRef = useRef(null)
  const files = multiple ? file || [] : file ? [file] : []

  function selectFiles(event) {
    const selectedFiles = Array.from(event.target.files || [])
    onChange(multiple ? [...files, ...selectedFiles] : selectedFiles[0] || null)
    event.target.value = ''
  }

  function removeFile(index) {
    onChange(multiple ? files.filter((_, fileIndex) => fileIndex !== index) : null)
  }

  return (
    <div>
      <label className="mb-1.5 block text-[10px] font-semibold text-slate-400" htmlFor={id}>
        {label}
        {multiple && <span className="ml-1 font-normal text-slate-600">Optional</span>}
      </label>
      <input
        accept={accept}
        className="block w-full text-[10px] text-slate-400 file:mr-3 file:rounded-lg file:border-0 file:bg-white/[0.08] file:px-3 file:py-2 file:text-[10px] file:font-semibold file:text-slate-200 hover:file:bg-white/[0.14]"
        id={id}
        multiple={multiple}
        onChange={selectFiles}
        ref={inputRef}
        disabled={disabled}
        type="file"
      />
      {hint && <p className="mt-1.5 text-[10px] leading-4 text-slate-500">{hint}</p>}
      {files.length > 0 && (
        <ul className="mt-2 space-y-1.5">
          {files.map((selectedFile, index) => (
            <li
              className="flex items-center gap-2 rounded-lg border border-white/[0.07] bg-black/10 px-2.5 py-2"
              key={`${selectedFile.name}-${selectedFile.lastModified}-${index}`}
            >
              <Icon className="h-3.5 w-3.5 shrink-0 text-red-300" name="movie" />
              <span className="min-w-0 flex-1 truncate text-[10px] text-slate-300">
                {selectedFile.name}
              </span>
              <button
                aria-label={`Remove ${selectedFile.name}`}
                className="text-[10px] font-semibold text-slate-500 hover:text-white"
                disabled={disabled}
                onClick={() => removeFile(index)}
                type="button"
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

function PeopleCreditsEditor({
  title,
  entries,
  onChange,
  people,
  onAddPerson,
  roles,
  defaultRole,
  disabled = false,
}) {
  const [query, setQuery] = useState('')
  const normalizedQuery = query.trim().toLowerCase()
  const matchingPeople = people.filter((person) =>
    person.name.toLowerCase().includes(normalizedQuery) &&
    !entries.some((entry) => entry.personId === person.id),
  )
  const exactPersonExists = people.some(
    (person) => person.name.toLowerCase() === normalizedQuery,
  )

  function selectPerson(person) {
    if (entries.some((entry) => entry.personId === person.id)) return
    onChange([
      ...entries,
      { personId: person.id, name: person.name, role: defaultRole, characterName: '' },
    ])
    setQuery('')
  }

  function addAndSelectPerson() {
    const name = query.trim()
    if (!name) return

    const person = people.find((entry) => entry.name.toLowerCase() === name.toLowerCase())
      || onAddPerson(name)
    selectPerson(person)
  }

  return (
    <section className="rounded-xl border border-white/[0.07] bg-black/10 p-3">
      <h4 className="text-[11px] font-bold text-white">{title}</h4>
      <div className="mt-2 flex flex-wrap gap-2">
        <input
          autoComplete="off"
          className={`${inputClass} min-w-[180px] flex-1`}
          disabled={disabled}
          onChange={(event) => setQuery(event.target.value)}
          placeholder={`Search ${title.toLowerCase()}`}
          value={query}
        />
        {query.trim() && !exactPersonExists && (
          <button
            className={secondaryButtonClass}
            onClick={addAndSelectPerson}
            disabled={disabled}
            type="button"
          >
            Add “{query.trim()}” to this form
          </button>
        )}
      </div>
      {matchingPeople.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {matchingPeople.slice(0, 6).map((person) => (
            <button
              className="rounded-full border border-white/10 px-2.5 py-1 text-[10px] text-slate-300 transition hover:border-red-500/40 hover:text-white"
              key={person.id}
              onClick={() => selectPerson(person)}
              disabled={disabled}
              type="button"
            >
              <span aria-hidden="true" className="mr-1 text-red-300">+</span>
              {person.name}
            </button>
          ))}
        </div>
      )}
      {entries.length === 0 ? (
        <p className="mt-3 text-[10px] text-slate-500">No {title.toLowerCase()} selected.</p>
      ) : (
        <ul className="mt-3 space-y-2">
          {entries.map((entry) => (
            <li
              className="grid gap-2 rounded-lg border border-white/[0.07] bg-white/[0.02] p-2 sm:grid-cols-[minmax(0,1fr)_minmax(120px,0.8fr)_auto]"
              key={entry.personId}
            >
              <span className="self-center truncate text-[11px] font-semibold text-slate-200">
                {entry.name}
              </span>
              <select
                aria-label={`${entry.name} role`}
                className={inputClass}
                disabled={disabled}
                onChange={(event) => onChange(entries.map((item) =>
                  item.personId === entry.personId
                    ? {
                      ...item,
                      role: event.target.value,
                      characterName: event.target.value === 'Actor' ? item.characterName : '',
                    }
                    : item,
                ))}
                value={entry.role}
              >
                {roles.map((role) => <option key={role}>{role}</option>)}
              </select>
              <button
                aria-label={`Remove ${entry.name}`}
                className="justify-self-start rounded-lg px-2 text-[10px] font-semibold text-slate-500 hover:text-red-300 sm:justify-self-end"
                onClick={() => onChange(entries.filter((item) => item.personId !== entry.personId))}
                disabled={disabled}
                type="button"
              >
                Remove
              </button>
              {entry.role === 'Actor' && (
                <input
                  aria-label={`${entry.name} character name`}
                  className={`${inputClass} sm:col-span-3`}
                  disabled={disabled}
                  onChange={(event) => onChange(entries.map((item) =>
                    item.personId === entry.personId
                      ? { ...item, characterName: event.target.value }
                      : item,
                  ))}
                  placeholder="Character name (optional)"
                  value={entry.characterName}
                />
              )}
            </li>
          ))}
        </ul>
      )}
      {people.length === 0 && (
        <p className="mt-2 text-[9px] leading-4 text-slate-600">
          People added here are temporary to this form; no directory or API is connected.
        </p>
      )}
    </section>
  )
}

function CastCrewFields({
  cast,
  crew,
  people,
  onAddPerson,
  onCastChange,
  onCrewChange,
  disabled = false,
}) {
  return (
    <div className="space-y-3">
      <PeopleCreditsEditor
        defaultRole="Actor"
        entries={cast}
        onAddPerson={onAddPerson}
        onChange={onCastChange}
        people={people}
        roles={['Actor']}
        title="Cast"
        disabled={disabled}
      />
      <PeopleCreditsEditor
        defaultRole="Director"
        entries={crew}
        onAddPerson={onAddPerson}
        onChange={onCrewChange}
        people={people}
        roles={crewRoles}
        title="Crew"
        disabled={disabled}
      />
    </div>
  )
}

function EpisodeEditor({
  episode,
  seasonNumber,
  seriesOriginalLanguages,
  seriesDubbingLanguages,
  seriesCast,
  seriesCrew,
  languages,
  people,
  onAddPerson,
  onUpdate,
  onSave,
  onRemove,
  error,
}) {
  const [localError, setLocalError] = useState('')
  const titleError = episode.title.trim()
    ? ''
    : error?.title || (localError === 'title' ? 'Episode title is required.' : '')
  const runtimeError = isValidDurationInput(episode.runtime)
    ? ''
    : error?.runtime || (localError === 'runtime' ? 'Enter a valid runtime using hours, minutes, and seconds.' : '')

  function saveEpisode() {
    if (!episode.title.trim()) {
      setLocalError('title')
      return
    }
    if (!isValidDurationInput(episode.runtime)) {
      setLocalError('runtime')
      return
    }

    setLocalError('')
    onSave()
  }

  function enableLanguageOverrides() {
    onUpdate({
      useSeriesLanguages: false,
      originalLanguages: [...seriesOriginalLanguages],
      dubbingLanguages: [...seriesDubbingLanguages],
    })
  }

  function enableCreditOverrides() {
    onUpdate({
      useSeriesCredits: false,
      cast: seriesCast.map((entry) => ({ ...entry })),
      crew: seriesCrew.map((entry) => ({ ...entry })),
    })
  }

  const activeOriginalLanguages = episode.useSeriesLanguages
    ? seriesOriginalLanguages
    : episode.originalLanguages
  const activeDubbingLanguages = episode.useSeriesLanguages
    ? seriesDubbingLanguages
    : episode.dubbingLanguages
  const activeCast = episode.useSeriesCredits ? seriesCast : episode.cast
  const activeCrew = episode.useSeriesCredits ? seriesCrew : episode.crew

  return (
    <article className="overflow-hidden rounded-xl border border-white/[0.08] bg-[#111116]">
      <div className="flex flex-wrap items-center gap-2 p-3">
        <button
          aria-expanded={episode.expanded}
          className="flex min-w-0 flex-1 items-center gap-2 text-left"
          onClick={() => onUpdate({ expanded: !episode.expanded })}
          type="button"
        >
          <Icon
            className={`h-3.5 w-3.5 shrink-0 text-slate-500 transition ${episode.expanded ? 'rotate-90' : ''}`}
            name="chevronRight"
          />
          <span className="rounded-md bg-red-500/15 px-2 py-1 text-[9px] font-bold text-red-200">
            Episode {episode.number}
          </span>
          <span className="truncate text-[11px] font-semibold text-white">
            {episode.title || 'Untitled episode'}
          </span>
        </button>
        {episode.editing ? (
          <button className={secondaryButtonClass} onClick={saveEpisode} type="button">
            Save episode
          </button>
        ) : (
          <button
            className={secondaryButtonClass}
            onClick={() => onUpdate({ editing: true, expanded: true })}
            type="button"
          >
            Edit
          </button>
        )}
        <button
          className="rounded-lg px-2 py-2 text-[10px] font-semibold text-red-300 transition hover:bg-red-500/10"
          onClick={onRemove}
          type="button"
        >
          Remove
        </button>
      </div>

      {episode.expanded && (
        <div className="space-y-4 border-t border-white/[0.07] p-3">
          <div className="grid gap-3 sm:grid-cols-2">
            <Field error={titleError} label="Episode title" required>
              <input
                className={inputClass}
                disabled={!episode.editing}
                maxLength={150}
                onChange={(event) => {
                  setLocalError('')
                  onUpdate({ title: event.target.value })
                }}
                placeholder="Episode title"
                required
                value={episode.title}
              />
            </Field>
            <Field error={runtimeError} label="Runtime (H:M:S)" required>
              <DurationFields
                disabled={!episode.editing}
                labelPrefix="Episode runtime"
                onChange={(value) => {
                  setLocalError('')
                  onUpdate({ runtime: value })
                }}
                value={episode.runtime}
              />
            </Field>
            <Field label="Release date">
              <input
                className={inputClass}
                disabled={!episode.editing}
                onChange={(event) => onUpdate({ releaseDate: event.target.value })}
                type="date"
                value={episode.releaseDate}
              />
            </Field>
            <Field label="Description / synopsis">
              <textarea
                className={textareaClass}
                disabled={!episode.editing}
                maxLength={1000}
                onChange={(event) => onUpdate({ description: event.target.value })}
                placeholder="Describe this episode"
                value={episode.description}
              />
            </Field>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <ImageFilePicker
              disabled={!episode.editing}
              file={episode.thumbnail}
              previewUrl={episode.thumbnailUrl}
              label={`Season ${seasonNumber} · Episode ${episode.number} thumbnail`}
              onChange={(thumbnail) => onUpdate({ thumbnail, thumbnailUrl: '' })}
              onClear={() => onUpdate({ thumbnail: null, thumbnailUrl: '' })}
            />
            <div className="space-y-3">
              <MediaFilePicker
                accept="video/*"
                disabled={!episode.editing}
                file={episode.videoFile}
                hint="Selected locally for this form only; no upload or playback is performed."
                label="Episode video file"
                onChange={(videoFile) => onUpdate({ videoFile })}
              />
              <Field label="Authorized external video URL">
                <input
                  className={inputClass}
                  disabled={!episode.editing}
                  onChange={(event) => onUpdate({ videoUrl: event.target.value })}
                  placeholder="https://"
                  type="url"
                  value={episode.videoUrl}
                />
              </Field>
              <Field label="Trailer URL (optional)">
                <input
                  className={inputClass}
                  disabled={!episode.editing}
                  onChange={(event) => onUpdate({ trailerUrl: event.target.value })}
                  placeholder="https://"
                  type="url"
                  value={episode.trailerUrl}
                />
              </Field>
              <MediaFilePicker
                accept=".srt,.vtt,.ass,.ssa,text/vtt,application/x-subrip"
                disabled={!episode.editing}
                file={episode.subtitles}
                label="Subtitle files"
                multiple
                onChange={(subtitles) => onUpdate({ subtitles })}
              />
            </div>
          </div>

          <div className="rounded-xl border border-white/[0.07] p-3">
            <SectionHeading
              description={
                episode.useSeriesLanguages
                  ? 'Episode audio languages inherit from the series.'
                  : 'These language selections override the series defaults for this episode.'
              }
              title="Episode languages"
              action={episode.useSeriesLanguages ? (
                <button
                  className={secondaryButtonClass}
                  disabled={!episode.editing}
                  onClick={enableLanguageOverrides}
                  type="button"
                >
                  Customize
                </button>
              ) : (
                <button
                  className={secondaryButtonClass}
                  disabled={!episode.editing}
                  onClick={() => onUpdate({ useSeriesLanguages: true })}
                  type="button"
                >
                  Use series languages
                </button>
              )}
            />
            {episode.useSeriesLanguages ? (
              <div className="grid gap-3 sm:grid-cols-2">
                {[
                  ['Original', activeOriginalLanguages],
                  ['Dubbed', activeDubbingLanguages],
                ].map(([label, selectedLanguages]) => (
                  <div key={label}>
                    <p className="mb-1.5 text-[9px] font-semibold uppercase tracking-wide text-slate-500">
                      {label}
                    </p>
                    <div className="flex flex-wrap gap-1.5">
                      {selectedLanguages.map((language) => (
                        <span
                          className="rounded-full bg-white/[0.06] px-2.5 py-1 text-[10px] text-slate-300"
                          key={`${label}-${language}`}
                        >
                          {language}
                        </span>
                      ))}
                      {selectedLanguages.length === 0 && (
                        <p className="text-[10px] text-slate-500">None selected.</p>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <div className="grid gap-4 sm:grid-cols-2">
                <SearchableMultiSelect
                  label="Original languages"
                  onChange={(originalLanguages) => onUpdate({ originalLanguages })}
                  options={languages}
                  value={activeOriginalLanguages}
                  disabled={!episode.editing}
                />
                <SearchableMultiSelect
                  label="Dubbing languages"
                  onChange={(dubbingLanguages) => onUpdate({ dubbingLanguages })}
                  options={languages}
                  value={activeDubbingLanguages}
                  disabled={!episode.editing}
                />
              </div>
            )}
          </div>

          <div className="rounded-xl border border-white/[0.07] p-3">
            <SectionHeading
              description={
                episode.useSeriesCredits
                  ? 'Cast and crew inherit from the series.'
                  : 'Customize the inherited people for this episode.'
              }
              title="Episode cast & crew"
              action={episode.useSeriesCredits ? (
                <button
                  className={secondaryButtonClass}
                  disabled={!episode.editing}
                  onClick={enableCreditOverrides}
                  type="button"
                >
                  Customize
                </button>
              ) : (
                <button
                  className={secondaryButtonClass}
                  disabled={!episode.editing}
                  onClick={() => onUpdate({ useSeriesCredits: true })}
                  type="button"
                >
                  Use series cast & crew
                </button>
              )}
            />
            {episode.useSeriesCredits && (
              <div className="grid gap-3 sm:grid-cols-2">
                {[
                  ['Cast', activeCast],
                  ['Crew', activeCrew],
                ].map(([label, entries]) => (
                  <div key={label}>
                    <p className="mb-1.5 text-[9px] font-semibold uppercase tracking-wide text-slate-500">
                      {label}
                    </p>
                    <p className="text-[10px] text-slate-400">
                      {entries.length > 0
                        ? entries.map((entry) => `${entry.name} · ${entry.role}`).join(', ')
                        : `No series ${label.toLowerCase()} selected.`}
                    </p>
                  </div>
                ))}
                <p className="text-[9px] text-slate-600 sm:col-span-2">
                  Customize to add or change credits for this episode only.
                </p>
              </div>
            )}
            {!episode.useSeriesCredits && (
              <CastCrewFields
                cast={activeCast}
                crew={activeCrew}
                onAddPerson={onAddPerson}
                onCastChange={(cast) => onUpdate({ cast })}
                onCrewChange={(crew) => onUpdate({ crew })}
                disabled={!episode.editing}
                people={people}
              />
            )}
          </div>
        </div>
      )}
    </article>
  )
}

function SeasonEditor({
  season,
  onUpdate,
  onAddEpisode,
  onUpdateEpisode,
  onSaveEpisode,
  onRemoveEpisode,
  onRemoveSeason,
  seriesOriginalLanguages,
  seriesDubbingLanguages,
  seriesCast,
  seriesCrew,
  languages,
  people,
  onAddPerson,
  episodeErrors,
}) {
  return (
    <section className="overflow-hidden rounded-2xl border border-white/[0.08] bg-black/10">
      <div className="flex flex-wrap items-center gap-2 border-b border-white/[0.07] p-3">
        <button
          aria-expanded={season.expanded}
          className="flex min-w-0 flex-1 items-center gap-2 text-left"
          onClick={() => onUpdate({ expanded: !season.expanded })}
          type="button"
        >
          <Icon
            className={`h-4 w-4 shrink-0 text-slate-500 transition ${season.expanded ? 'rotate-90' : ''}`}
            name="chevronRight"
          />
          <span className="rounded-lg bg-red-500/15 px-2.5 py-1 text-[10px] font-bold text-red-200">
            Season {season.number}
          </span>
          <span className="truncate text-xs font-semibold text-white">
            {season.name || `Season ${season.number}`}
          </span>
          <span className="text-[9px] text-slate-500">
            {season.episodes.length} {season.episodes.length === 1 ? 'episode' : 'episodes'}
          </span>
        </button>
        {season.editing ? (
          <button
            className={secondaryButtonClass}
            onClick={() => onUpdate({ editing: false })}
            type="button"
          >
            Save season
          </button>
        ) : (
          <button
            className={secondaryButtonClass}
            onClick={() => onUpdate({ editing: true, expanded: true })}
            type="button"
          >
            Edit
          </button>
        )}
        <button
          className="rounded-lg px-2 py-2 text-[10px] font-semibold text-red-300 transition hover:bg-red-500/10"
          onClick={onRemoveSeason}
          type="button"
        >
          Remove
        </button>
      </div>

      {season.expanded && (
        <div className="space-y-4 p-3">
          <div className="grid gap-3 sm:grid-cols-2">
            <Field label="Season number">
              <input className={inputClass} readOnly value={season.number} />
            </Field>
            <Field label="Season name">
              <input
                className={inputClass}
                disabled={!season.editing}
                maxLength={100}
                onChange={(event) => onUpdate({ name: event.target.value })}
                placeholder={`Season ${season.number}`}
                value={season.name}
              />
            </Field>
            <Field label="Season release date">
              <input
                className={inputClass}
                disabled={!season.editing}
                onChange={(event) => onUpdate({ releaseDate: event.target.value })}
                type="date"
                value={season.releaseDate}
              />
            </Field>
            <Field label="Season description">
              <textarea
                className={textareaClass}
                disabled={!season.editing}
                maxLength={1000}
                onChange={(event) => onUpdate({ description: event.target.value })}
                placeholder="Optional season description"
                value={season.description}
              />
            </Field>
            <div className="sm:col-span-2">
              <ImageFilePicker
                disabled={!season.editing}
                file={season.poster}
                previewUrl={season.posterUrl}
                label={`Season ${season.number} poster / cover`}
                onChange={(poster) => onUpdate({ poster, posterUrl: '' })}
                onClear={() => onUpdate({ poster: null, posterUrl: '' })}
              />
            </div>
          </div>

          <div className="border-t border-white/[0.07] pt-4">
            <SectionHeading
              description={`Episodes are numbered independently within Season ${season.number}.`}
              title={`Season ${season.number} episodes`}
              action={
                <button
                  className={secondaryButtonClass}
                  onClick={onAddEpisode}
                  type="button"
                >
                  + Add episode
                </button>
              }
            />
            {season.episodes.length > 0 ? (
              <div className="space-y-2">
                {season.episodes.map((episode) => (
                  <EpisodeEditor
                    episode={episode}
                    error={episodeErrors?.[episode.id]}
                    key={episode.id}
                    languages={languages}
                    onAddPerson={onAddPerson}
                    onRemove={() => onRemoveEpisode(episode.id)}
                    onSave={() => onSaveEpisode(episode.id)}
                    onUpdate={(changes) => onUpdateEpisode(episode.id, changes)}
                    people={people}
                    seasonNumber={season.number}
                    seriesCast={seriesCast}
                    seriesCrew={seriesCrew}
                    seriesDubbingLanguages={seriesDubbingLanguages}
                    seriesOriginalLanguages={seriesOriginalLanguages}
                  />
                ))}
              </div>
            ) : (
              <div className="grid min-h-20 place-items-center rounded-xl border border-dashed border-white/10 px-4 text-center text-[10px] text-slate-500">
                No episodes yet. Add the first episode to Season {season.number}.
              </div>
            )}
          </div>
        </div>
      )}
    </section>
  )
}

function AddContentForm({
  mode = 'create',
  initialContent = null,
  defaultKidsFriendly = false,
  saving = false,
  formError = '',
  onCancel,
  onSave,
  onDirtyChange,
}) {
  const [form, setForm] = useState(() => createFormFromContent(initialContent, defaultKidsFriendly))
  const [initialForm] = useState(form)
  const [activeStep, setActiveStep] = useState(0)
  const [errors, setErrors] = useState({})
  const [people, setPeople] = useState(() => [
    ...new Map([...form.cast, ...form.crew].map((person, index) => [
      person.id || person.name || index,
      person,
    ])).values(),
  ])
  const nextSeasonNumber = useRef(
    Math.max(0, ...form.series.seasons.map((season) => Number(season.number) || 0)) + 1,
  )
  const episodeNumbers = useRef(new Map(form.series.seasons.map((season) => [
    season.id,
    Math.max(0, ...(season.episodes || []).map((episode) => Number(episode.number) || 0)) + 1,
  ])))
  const hasUnsavedChanges = !sameFormValue(form, initialForm)

  useEffect(() => {
    onDirtyChange?.(hasUnsavedChanges)
  }, [hasUnsavedChanges, onDirtyChange])

  function handleCancel() {
    if (hasUnsavedChanges && !window.confirm('Discard your unsaved changes?')) return
    onCancel?.()
  }

  function updateForm(field, value) {
    setForm((current) => ({ ...current, [field]: value }))
    setErrors((current) => ({ ...current, [field]: '' }))
  }

  function updateCertificate(file) {
    if (file && !file.name.toLowerCase().endsWith('.pdf')) {
      setErrors((current) => ({ ...current, certificateFile: 'Certificate must be a PDF file.' }))
      return
    }
    if (file && file.size > 10 * 1024 * 1024) {
      setErrors((current) => ({ ...current, certificateFile: 'Certificate must be smaller than 10 MB.' }))
      return
    }
    updateForm('certificateFile', file)
  }

  function updateMovie(field, value) {
    setForm((current) => ({
      ...current,
      movie: { ...current.movie, [field]: value },
    }))
    if (field === 'runtime') setErrors((current) => ({ ...current, movieRuntime: '' }))
  }

  function updateSeries(field, value) {
    setForm((current) => ({
      ...current,
      series: { ...current.series, [field]: value },
    }))
  }

  function updateArtwork(field, value) {
    setForm((current) => ({
      ...current,
      artwork: {
        ...current.artwork,
        [field]: value,
        [`${field}Cleared`]: false,
        ...(value ? { [`${field}Url`]: '' } : {}),
      },
    }))
  }

  function clearArtwork(field) {
    setForm((current) => ({
      ...current,
      artwork: { ...current.artwork, [field]: null, [`${field}Url`]: '', [`${field}Cleared`]: true },
    }))
  }

  function updatePublishing(field, value) {
    setForm((current) => ({
      ...current,
      publishing: { ...current.publishing, [field]: value },
    }))
  }

  function updateRights(field, value) {
    setForm((current) => ({
      ...current,
      rights: { ...current.rights, [field]: value },
    }))
  }

  function setAccessMode(nextType) {
    const isFree = nextType === 'Free'
    setForm((current) => ({
      ...current,
      access: {
        ...current.access,
        type: nextType,
        loginRequired: !isFree,
        subscriptionRequired: !isFree,
      },
    }))
  }

  function addPerson(name) {
    const person = { id: createId('person'), name }
    setPeople((current) => [...current, person])
    return person
  }

  function addSeason() {
    const id = createId('season')
    const number = nextSeasonNumber.current
    nextSeasonNumber.current += 1
    episodeNumbers.current.set(id, 1)
    const season = {
      id,
      number,
      name: '',
      description: '',
      poster: null,
      posterUrl: '',
      releaseDate: '',
      expanded: true,
      editing: true,
      episodes: [],
    }
    setForm((current) => ({
      ...current,
      series: { ...current.series, seasons: [...current.series.seasons, season] },
    }))
  }

  function updateSeason(seasonId, changes) {
    setForm((current) => ({
      ...current,
      series: {
        ...current.series,
        seasons: current.series.seasons.map((season) =>
          season.id === seasonId ? { ...season, ...changes } : season,
        ),
      },
    }))
  }

  function removeSeason(seasonId) {
    const season = form.series.seasons.find((item) => item.id === seasonId)
    if (!season || !window.confirm(`Remove Season ${season.number} and all of its episodes?`)) return

    episodeNumbers.current.delete(seasonId)
    setForm((current) => ({
      ...current,
      series: {
        ...current.series,
        seasons: current.series.seasons.filter((item) => item.id !== seasonId),
      },
    }))
  }

  function addEpisode(seasonId) {
    const season = form.series.seasons.find((item) => item.id === seasonId)
    if (!season) return

    const number = episodeNumbers.current.get(seasonId) || 1
    episodeNumbers.current.set(seasonId, number + 1)
    const episode = {
      id: createId('episode'),
      number,
      title: '',
      description: '',
      runtime: '',
      releaseDate: '',
      thumbnail: null,
      thumbnailUrl: '',
      videoFile: null,
      videoUrl: '',
      trailerUrl: '',
      subtitles: [],
      useSeriesLanguages: true,
      originalLanguages: [...form.originalLanguages],
      dubbingLanguages: [...form.dubbingLanguages],
      useSeriesCredits: true,
      cast: [],
      crew: [],
      expanded: true,
      editing: true,
    }
    setForm((current) => ({
      ...current,
      series: {
        ...current.series,
        seasons: current.series.seasons.map((item) =>
          item.id === seasonId
            ? { ...item, expanded: true, episodes: [...item.episodes, episode] }
            : item,
        ),
      },
    }))
  }

  function updateEpisode(seasonId, episodeId, changes) {
    setForm((current) => ({
      ...current,
      series: {
        ...current.series,
        seasons: current.series.seasons.map((season) =>
          season.id === seasonId
            ? {
              ...season,
              episodes: season.episodes.map((episode) =>
                episode.id === episodeId ? { ...episode, ...changes } : episode,
              ),
            }
            : season,
        ),
      },
    }))
  }

  function saveEpisode(seasonId, episodeId) {
    updateEpisode(seasonId, episodeId, { editing: false })
  }

  function removeEpisode(seasonId, episodeId) {
    const season = form.series.seasons.find((item) => item.id === seasonId)
    const episode = season?.episodes.find((item) => item.id === episodeId)
    if (!episode || !window.confirm(`Remove Episode ${episode.number}?`)) return

    setForm((current) => ({
      ...current,
      series: {
        ...current.series,
        seasons: current.series.seasons.map((item) =>
          item.id === seasonId
            ? { ...item, episodes: item.episodes.filter((entry) => entry.id !== episodeId) }
            : item,
        ),
      },
    }))
  }

  function validateStep(stepIndex) {
    const nextErrors = {}
    if (stepIndex === 0 && !form.title.trim()) {
      nextErrors.title = 'Title is required.'
    }
    if (stepIndex === 0 && errors.certificateFile) {
      nextErrors.certificateFile = errors.certificateFile
    }

    if (stepIndex === 1 && form.type === 'Movie') {
      const runtimeStr = String(form.movie.runtime ?? '').trim()
      if (mode === 'create' || runtimeStr !== '') {
        if (!isValidDurationInput(runtimeStr)) {
          nextErrors.movieRuntime = 'Enter a valid runtime using hours, minutes, and seconds.'
        }
      }
    }

    if (stepIndex === 1 && form.type === 'Web Series') {
      nextErrors.episodes = {}
      form.series.seasons.forEach((season) => {
        season.episodes.forEach((episode) => {
          const episodeError = {}
          if (!episode.title.trim()) episodeError.title = 'Episode title is required.'
          const epRuntimeStr = String(episode.runtime ?? '').trim()
          if (mode === 'create' || epRuntimeStr !== '') {
            if (!isValidDurationInput(epRuntimeStr)) {
              episodeError.runtime = 'Enter a valid runtime using hours, minutes, and seconds.'
            }
          }
          if (Object.keys(episodeError).length > 0) {
            nextErrors.episodes[episode.id] = episodeError
          }
        })
      })
      if (Object.keys(nextErrors.episodes).length === 0) delete nextErrors.episodes
    }

    return nextErrors
  }

  function goNext() {
    const nextErrors = validateStep(activeStep)
    setErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    setActiveStep((current) => Math.min(current + 1, steps.length - 1))
  }

  function handleSubmit(event) {
    event.preventDefault()
    const commonErrors = validateStep(0)
    if (Object.keys(commonErrors).length > 0) {
      setErrors(commonErrors)
      setActiveStep(0)
      return
    }
    const detailErrors = validateStep(1)
    if (Object.keys(detailErrors).length > 0) {
      setErrors(detailErrors)
      setActiveStep(1)
      return
    }

    onSave?.(form)
  }

  const selectedCastCrew = (
    <CastCrewFields
      cast={form.cast}
      crew={form.crew}
      onAddPerson={addPerson}
      onCastChange={(cast) => updateForm('cast', cast)}
      onCrewChange={(crew) => updateForm('crew', crew)}
      people={people}
    />
  )

  return (
    <form
      className="mb-4 overflow-hidden rounded-2xl border border-white/[0.08] bg-white/[0.03]"
      noValidate
      onSubmit={handleSubmit}
    >
      <div className="border-b border-white/[0.07] px-4 py-4 sm:px-5">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <p className="text-[10px] font-bold uppercase tracking-[0.18em] text-red-400">
              {mode === 'edit' ? 'Edit content' : 'Content workspace'}
            </p>
            <h3 className="mt-1 text-base font-bold text-white">
              {mode === 'edit' ? 'Edit Content' : 'Add Content'}
            </h3>
            <p className="mt-1 text-[10px] text-slate-500">
              {mode === 'edit'
                ? 'Update this movie or web series. Changes remain temporary in this session.'
                : 'Create a movie or web series. Form values remain temporary in this session.'}
            </p>
          </div>
          <button className={secondaryButtonClass} onClick={handleCancel} type="button">
            Cancel
          </button>
        </div>

        <p className="mt-2 text-[10px] text-slate-500">Content ID: {form.contentId}</p>
        <ol aria-label="Form steps" className="mt-5 grid grid-cols-2 gap-2 lg:grid-cols-5">
          {steps.map((step, index) => (
            <li key={step}>
              <button
                aria-current={activeStep === index ? 'step' : undefined}
                className={`flex w-full items-center gap-2 rounded-xl border px-2.5 py-2 text-left transition ${
                  activeStep === index
                    ? 'border-red-500/40 bg-red-500/10'
                    : index < activeStep
                      ? 'border-green-500/20 bg-green-500/[0.04] hover:border-white/20'
                      : 'border-white/[0.07] bg-black/10 hover:border-white/20'
                }`}
                onClick={() => setActiveStep(index)}
                type="button"
              >
                <span className={`grid h-5 w-5 shrink-0 place-items-center rounded-full text-[9px] font-bold ${
                  index < activeStep
                    ? 'bg-green-500/20 text-green-300'
                    : activeStep === index
                      ? 'bg-red-500 text-white'
                      : 'bg-white/[0.08] text-slate-500'
                }`}>
                  {index < activeStep ? '✓' : index + 1}
                </span>
                <span className={`text-[9px] font-semibold sm:text-[10px] ${
                  activeStep === index ? 'text-white' : 'text-slate-500'
                }`}>
                  {step}
                </span>
              </button>
            </li>
          ))}
        </ol>
      </div>

      <div className="min-h-[320px] p-4 sm:p-5">
        {activeStep === 0 && (
          <div className="space-y-5">
            <SectionHeading
              description="Shared details, languages, genres, and people for this title."
              title="Common information"
            />
            <div className="grid gap-3 sm:grid-cols-2">
              <Field error={errors.title} label="Title" required>
                <input
                  autoFocus
                  className={inputClass}
                  maxLength={100}
                  onChange={(event) => updateForm('title', event.target.value)}
                  placeholder="Enter content title"
                  value={form.title}
                />
              </Field>
              <Field label="Release date / first air date">
                <input
                  className={inputClass}
                  onChange={(event) => updateForm('releaseDate', event.target.value)}
                  type="date"
                  value={form.releaseDate}
                />
              </Field>
              <Field label="Country of origin">
                <input
                  className={inputClass}
                  maxLength={80}
                  onChange={(event) => updateForm('country', event.target.value)}
                  placeholder="e.g. India"
                  value={form.country}
                />
              </Field>
              <Field label="Subgenre">
                <input
                  className={inputClass}
                  maxLength={80}
                  onChange={(event) => updateForm('subgenre', event.target.value)}
                  placeholder="e.g. Science fiction"
                  value={form.subgenre}
                />
              </Field>
              <div className="sm:col-span-2">
                <Field label="Description / synopsis">
                  <textarea
                    className={textareaClass}
                    maxLength={2000}
                    onChange={(event) => updateForm('description', event.target.value)}
                    placeholder="Write a short synopsis"
                    value={form.description}
                  />
                </Field>
              </div>
              <SearchableMultiSelect
                label="Original languages"
                onChange={(value) => updateForm('originalLanguages', value)}
                options={availableLanguages}
                placeholder="Search original languages"
                value={form.originalLanguages}
              />
              <SearchableMultiSelect
                label="Dubbing languages"
                onChange={(value) => updateForm('dubbingLanguages', value)}
                options={availableLanguages}
                placeholder="Search dubbing languages"
                value={form.dubbingLanguages}
              />
              <SearchableMultiSelect
                label="Genres"
                onChange={(value) => updateForm('genres', value)}
                options={availableGenres}
                placeholder="Search genres"
                value={form.genres}
              />
              <Field label="Censor / certification">
                <select
                  className={inputClass}
                  onChange={(event) => updateForm('certification', event.target.value)}
                  value={form.certification}
                >
                  <option value="">Select certification</option>
                  {['U', 'U/A', 'A', 'S', 'Other'].map((value) => (
                    <option key={value} value={value}>{value}</option>
                  ))}
                </select>
              </Field>
              <div className="min-w-0">
                <p className="mb-1.5 block text-[10px] font-semibold text-slate-400">Upload certificate</p>
                <MediaFilePicker
                  accept=".pdf,application/pdf"
                  file={form.certificateFile}
                  hint="PDF only, maximum 10 MB. Kept in this admin form and not shown to users."
                  label="Certificate PDF"
                  onChange={updateCertificate}
                />
                {errors.certificateFile && (
                  <p className="mt-1.5 text-[10px] text-red-400" role="alert">{errors.certificateFile}</p>
                )}
              </div>
              <Field label="Age restriction">
                <select
                  className={inputClass}
                  onChange={(event) => updateForm('ageRestriction', event.target.value)}
                  value={form.ageRestriction}
                >
                  <option>No</option>
                  <option>Yes</option>
                </select>
              </Field>
              <div className="sm:col-span-2 grid gap-3 rounded-xl border border-white/[0.07] bg-black/10 p-3 sm:grid-cols-3">
                <label className="flex cursor-pointer items-center gap-2.5 text-xs font-semibold text-slate-200">
                  <input
                    checked={Boolean(form.kidsFriendly)}
                    className="h-4 w-4 accent-red-500"
                    onChange={(event) => {
                      const checked = event.target.checked
                      updateForm('kidsFriendly', checked)
                      if (checked && !form.contentCategory) updateForm('contentCategory', 'Cartoons')
                      if (checked && !form.targetAgeGroup) updateForm('targetAgeGroup', '5-8')
                    }}
                    type="checkbox"
                  />
                  Include in Kids Zone
                </label>
                {form.kidsFriendly && (
                  <>
                    <select
                      aria-label="Kids Category"
                      className={inputClass}
                      onChange={(event) => updateForm('contentCategory', event.target.value)}
                      value={form.contentCategory || 'Cartoons'}
                    >
                      {['Cartoons', 'Educational', 'Movie', 'Series'].map((cat) => (
                        <option key={cat} value={cat}>{cat}</option>
                      ))}
                    </select>
                    <select
                      aria-label="Target Age Group"
                      className={inputClass}
                      onChange={(event) => updateForm('targetAgeGroup', event.target.value)}
                      value={form.targetAgeGroup || '5-8'}
                    >
                      {['0-4', '5-8', '9-12'].map((age) => (
                        <option key={age} value={age}>Ages {age}</option>
                      ))}
                    </select>
                  </>
                )}
              </div>
              <div className="sm:col-span-2">
                <Field label="Tags / keywords">
                  <input
                    className={inputClass}
                    maxLength={500}
                    onChange={(event) => updateForm('tags', event.target.value)}
                    placeholder="action, family, award-winning"
                    value={form.tags}
                  />
                </Field>
              </div>
            </div>

            <div className="border-t border-white/[0.07] pt-4">
              <SectionHeading
                description="Series-level credits are inherited by episodes unless customized there."
                title="Cast & Crew"
              />
              {selectedCastCrew}
            </div>
          </div>
        )}

        {activeStep === 1 && (
          <div className="space-y-5">
            <SectionHeading
              description="Choose one content type. Switching types keeps the entered details."
              title="Content type and specific details"
            />
            <div className="grid gap-3 sm:grid-cols-2">
              {['Movie', 'Web Series'].map((type) => (
                <button
                  aria-pressed={form.type === type}
                  className={`flex items-center gap-3 rounded-xl border p-4 text-left transition ${
                    form.type === type
                      ? 'border-red-500/50 bg-red-500/10'
                      : 'border-white/[0.08] bg-black/10 hover:border-white/20'
                  }`}
                  key={type}
                  onClick={() => updateForm('type', type)}
                  type="button"
                >
                  <span className={`grid h-9 w-9 place-items-center rounded-lg ${
                    form.type === type ? 'bg-red-500/20 text-red-300' : 'bg-white/[0.06] text-slate-400'
                  }`}>
                    <Icon className="h-4 w-4" name={type === 'Movie' ? 'movie' : 'tv'} />
                  </span>
                  <span>
                    <span className="block text-xs font-bold text-white">{type}</span>
                    <span className="mt-1 block text-[10px] text-slate-500">
                      {type === 'Movie' ? 'A single feature title' : 'A series organized into seasons'}
                    </span>
                  </span>
                </button>
              ))}
            </div>

            {form.type === 'Movie' ? (
              <div className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
                <SectionHeading title="Movie details" />
                <div className="grid gap-3 sm:grid-cols-2">
                  <Field error={errors.movieRuntime} label="Runtime (H:M:S)" required>
                    <DurationFields
                      labelPrefix="Movie runtime"
                      onChange={(value) => updateMovie('runtime', value)}
                      value={form.movie.runtime}
                    />
                  </Field>
                  <Field label="IMDb ID (optional)">
                    <input
                      className={inputClass}
                      maxLength={20}
                      onChange={(event) => updateMovie('imdbId', event.target.value)}
                      placeholder="tt1234567"
                      value={form.movie.imdbId}
                    />
                  </Field>
                  <Field label="Rating (optional)">
                    <input
                      className={inputClass}
                      max="10"
                      min="0"
                      onChange={(event) => updateMovie('rating', event.target.value)}
                      placeholder="0–10"
                      step="0.1"
                      type="number"
                      value={form.movie.rating}
                    />
                  </Field>
                  <Field label="Trailer URL (optional)">
                    <input
                      className={inputClass}
                      onChange={(event) => updateMovie('trailerUrl', event.target.value)}
                      placeholder="https://"
                      type="url"
                      value={form.movie.trailerUrl}
                    />
                  </Field>
                  <div className="sm:col-span-2">
                    <Field
                      hint="Authorized source only. This UI does not validate or play the URL."
                      label="Authorized playback source URL (optional)"
                    >
                      <input
                        className={inputClass}
                        onChange={(event) => updateMovie('playbackUrl', event.target.value)}
                        placeholder="https://"
                        type="url"
                        value={form.movie.playbackUrl}
                      />
                    </Field>
                  </div>
                </div>
              </div>
            ) : (
              <div className="space-y-4">
                <div className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
                  <SectionHeading title="Series information" />
                  <div className="grid gap-3 sm:grid-cols-2">
                    <Field label="Series status">
                      <select
                        className={inputClass}
                        onChange={(event) => updateSeries('status', event.target.value)}
                        value={form.series.status}
                      >
                        {['Ongoing', 'Completed', 'Cancelled'].map((status) => (
                          <option key={status}>{status}</option>
                        ))}
                      </select>
                    </Field>
                    <Field label="Last air date (optional)">
                      <input
                        className={inputClass}
                        onChange={(event) => updateSeries('lastAirDate', event.target.value)}
                        type="date"
                        value={form.series.lastAirDate}
                      />
                    </Field>
                    <Field label="IMDb ID (optional)">
                      <input
                        className={inputClass}
                        maxLength={20}
                        onChange={(event) => updateSeries('imdbId', event.target.value)}
                        placeholder="tt1234567"
                        value={form.series.imdbId}
                      />
                    </Field>
                    <Field label="Rating (optional)">
                      <input
                        className={inputClass}
                        max="10"
                        min="0"
                        onChange={(event) => updateSeries('rating', event.target.value)}
                        placeholder="0–10"
                        step="0.1"
                        type="number"
                        value={form.series.rating}
                      />
                    </Field>
                    <Field label="Vote count (optional)">
                      <input
                        className={inputClass}
                        min="0"
                        onChange={(event) => updateSeries('voteCount', event.target.value)}
                        placeholder="Number of votes"
                        type="number"
                        value={form.series.voteCount}
                      />
                    </Field>
                  </div>
                </div>

                <div className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
                  <SectionHeading
                    description="Season and episode numbers are assigned automatically and independently."
                    title="Season management"
                    action={
                      <button className={primaryButtonClass} onClick={addSeason} type="button">
                        + Add season
                      </button>
                    }
                  />
                  <div className="mb-4 flex flex-wrap items-center gap-1.5 text-[9px] font-semibold text-slate-500">
                    <span className="rounded bg-white/[0.05] px-2 py-1 text-slate-300">Content</span>
                    <span aria-hidden="true">→</span>
                    <span className="rounded bg-white/[0.05] px-2 py-1 text-slate-300">Seasons</span>
                    <span aria-hidden="true">→</span>
                    <span className="rounded bg-white/[0.05] px-2 py-1 text-slate-300">Episodes</span>
                  </div>
                  {form.series.seasons.length > 0 ? (
                    <div className="space-y-3">
                      {form.series.seasons.map((season) => (
                        <SeasonEditor
                          episodeErrors={errors.episodes}
                          key={season.id}
                          languages={availableLanguages}
                          onAddEpisode={() => addEpisode(season.id)}
                          onAddPerson={addPerson}
                          onRemoveEpisode={(episodeId) => removeEpisode(season.id, episodeId)}
                          onRemoveSeason={() => removeSeason(season.id)}
                          onSaveEpisode={(episodeId) => saveEpisode(season.id, episodeId)}
                          onUpdate={(changes) => updateSeason(season.id, changes)}
                          onUpdateEpisode={(episodeId, changes) =>
                            updateEpisode(season.id, episodeId, changes)
                          }
                          people={people}
                          season={season}
                          seriesCast={form.cast}
                          seriesCrew={form.crew}
                          seriesDubbingLanguages={form.dubbingLanguages}
                          seriesOriginalLanguages={form.originalLanguages}
                        />
                      ))}
                    </div>
                  ) : (
                    <div className="grid min-h-24 place-items-center rounded-xl border border-dashed border-white/10 px-4 text-center text-[10px] text-slate-500">
                      No seasons yet. Add Season 1 to begin the series hierarchy.
                    </div>
                  )}
                  {Object.values(errors.episodes || {}).length > 0 && (
                    <p className="mt-3 text-[10px] text-red-400">
                      Complete the required title and runtime for each episode before continuing.
                    </p>
                  )}
                </div>
              </div>
            )}
          </div>
        )}

        {activeStep === 2 && (
          <div className="space-y-5">
            <SectionHeading
              description="Select artwork and media files. Files are previewed locally and are not uploaded."
              title="Artwork & media"
            />
            <div className="grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
                <SectionHeading title={form.type === 'Movie' ? 'Movie artwork' : 'Series artwork'} />
                <div className="space-y-4">
                  <ImageFilePicker
                    file={form.artwork.poster}
                    label="Main poster"
                    previewUrl={form.artwork.posterUrl}
                    onChange={(value) => updateArtwork('poster', value)}
                    onClear={() => clearArtwork('poster')}
                  />
                  <ImageFilePicker
                    file={form.artwork.backdrop}
                    label="Backdrop / banner"
                    previewUrl={form.artwork.backdropUrl}
                    onChange={(value) => updateArtwork('backdrop', value)}
                    onClear={() => clearArtwork('backdrop')}
                  />
                  <ImageFilePicker
                    file={form.artwork.logo}
                    label="Logo"
                    previewUrl={form.artwork.logoUrl}
                    onChange={(value) => updateArtwork('logo', value)}
                    onClear={() => clearArtwork('logo')}
                  />
                  <ImageFilePicker
                    file={form.artwork.thumbnail}
                    label="Thumbnail"
                    previewUrl={form.artwork.thumbnailUrl}
                    onChange={(value) => updateArtwork('thumbnail', value)}
                    onClear={() => clearArtwork('thumbnail')}
                  />
                  <ImageFilePicker
                    file={form.artwork.socialImage}
                    label="Social sharing image"
                    previewUrl={form.artwork.socialImageUrl}
                    onChange={(value) => updateArtwork('socialImage', value)}
                    onClear={() => clearArtwork('socialImage')}
                  />
                </div>
              </div>

              <div className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
                <SectionHeading
                  description={form.type === 'Movie'
                    ? 'Choose a movie file or provide a source URL. No streaming is started.'
                    : 'Season posters and episode artwork/video are selected within each season and episode in the previous step.'}
                  title={form.type === 'Movie' ? 'Movie media' : 'Series media'}
                />
                {form.type === 'Movie' ? (
                  <div className="space-y-4">
                    <MediaFilePicker
                      accept="video/*"
                      file={form.movie.videoFile}
                      hint="Selected locally for this form only; no upload or playback is performed."
                      label="Movie video file"
                      onChange={(value) => updateMovie('videoFile', value)}
                    />
                    <MediaFilePicker
                      accept="video/*"
                      file={form.movie.trailerFile}
                      hint="Optional local trailer selection; no upload or playback is performed."
                      label="Trailer video file"
                      onChange={(value) => updateMovie('trailerFile', value)}
                    />
                  </div>
                ) : (
                  <div className="space-y-3">
                    {form.series.seasons.length > 0 ? (
                      form.series.seasons.map((season) => (
                        <div
                          className="flex items-center justify-between gap-3 rounded-xl border border-white/[0.07] bg-white/[0.02] px-3 py-2.5"
                          key={season.id}
                        >
                          <div className="min-w-0">
                            <p className="text-[11px] font-semibold text-white">
                              Season {season.number}{season.name ? ` · ${season.name}` : ''}
                            </p>
                            <p className="mt-1 text-[9px] text-slate-500">
                              {season.episodes.length} {season.episodes.length === 1 ? 'episode' : 'episodes'} · edit assets in Content Details
                            </p>
                          </div>
                          <span className="shrink-0 rounded-full bg-white/[0.06] px-2 py-1 text-[9px] text-slate-400">
                            {season.episodes.filter((episode) => episode.videoFile || episode.videoUrl).length} media sources
                          </span>
                        </div>
                      ))
                    ) : (
                      <p className="rounded-xl border border-dashed border-white/10 p-4 text-[10px] leading-5 text-slate-500">
                        Add seasons and episode media in Content Type & Details.
                      </p>
                    )}
                  </div>
                )}
              </div>
            </div>
          </div>
        )}

        {activeStep === 3 && (
          <div className="space-y-5">
            <SectionHeading
              description="These settings are form values only. Nothing is published or scheduled."
              title="Publishing information"
            />
            <div className="grid gap-3 sm:grid-cols-2">
              <Field label="Content status">
                <select
                  className={inputClass}
                  onChange={(event) => updatePublishing('status', event.target.value)}
                  value={form.publishing.status}
                >
                  {['Draft', 'Published', 'Scheduled', 'Archived'].map((status) => (
                    <option key={status}>{status}</option>
                  ))}
                </select>
              </Field>
              <Field
                hint="Optional. If set to a future date and time, everyone only sees this title once that time arrives."
                label="Publish date and time"
              >
                <input
                  className={inputClass}
                  disabled={form.publishing.status === 'Draft' || form.publishing.status === 'Archived'}
                  onChange={(event) => updatePublishing('publishAt', event.target.value)}
                  type="datetime-local"
                  value={form.publishing.publishAt}
                />
              </Field>
              <Field
                hint="Optional. Once this date and time is reached, the video is hidden from every user."
                label="Availability ending"
              >
                <input
                  className={inputClass}
                  disabled={form.publishing.status === 'Draft' || form.publishing.status === 'Archived'}
                  onChange={(event) => updatePublishing('availableUntil', event.target.value)}
                  type="datetime-local"
                  value={form.publishing.availableUntil}
                />
              </Field>
              <Field label="Display priority" hint="Higher values can be used for earlier placement.">
                <input
                  className={inputClass}
                  min="0"
                  onChange={(event) => updatePublishing('priority', event.target.value)}
                  type="number"
                  value={form.publishing.priority}
                />
              </Field>
            </div>

            <div className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-bold text-white">Free or Paid</p>
                  <p className="mt-0.5 text-[10px] text-slate-400">
                    Choose Subscription so only subscribed users can watch, or Unsubscription to give free access to every user.
                  </p>
                </div>
                <span
                  className={`rounded-full border px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider ${
                    form.access.type === 'Free'
                      ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                      : 'border-amber-500/40 bg-amber-500/15 text-amber-300'
                  }`}
                >
                  {form.access.type === 'Free' ? 'Free · Unsubscription' : 'Paid · Subscription'}
                </span>
              </div>

              <div className="mt-3 grid gap-3 sm:grid-cols-2">
                <Field label="Free or Paid">
                  <select
                    aria-label="Free or Paid"
                    className={inputClass}
                    onChange={(event) => {
                      if (event.target.value === 'Free') {
                        setAccessMode('Free')
                      } else {
                        setAccessMode(form.access.type === 'Free' ? 'Premium' : form.access.type)
                      }
                    }}
                    value={form.access.type === 'Free' ? 'Free' : 'Paid'}
                  >
                    <option value="Paid">Paid</option>
                    <option value="Free">Free</option>
                  </select>
                </Field>
                <Field
                  hint={
                    form.access.type === 'Free'
                      ? 'Unsubscription selected: every user can watch freely without a subscription.'
                      : 'Subscription selected: only users with an active subscription can watch.'
                  }
                  label="Subscription / Unsubscription"
                >
                  <select
                    aria-label="Subscription or Unsubscription"
                    className={inputClass}
                    onChange={(event) => {
                      setAccessMode(event.target.value === 'Unsubscription' ? 'Free' : (form.access.type === 'Free' ? 'Premium' : form.access.type))
                    }}
                    value={form.access.type === 'Free' ? 'Unsubscription' : 'Subscription'}
                  >
                    <option value="Subscription">Subscription (Paid — Subscribers only)</option>
                    <option value="Unsubscription">Unsubscription (Free — Free access for every user)</option>
                  </select>
                </Field>
              </div>
            </div>

            <div className="grid gap-2 sm:grid-cols-2">
              {[
                ['featured', 'Featured', 'Mark as a featured title.'],
                ['trending', 'Trending', 'Include in trending selections.'],
                ['recentlyAdded', 'Recently Added', 'Mark as recently added.'],
                ['topRated', 'Top Rated', 'Mark as a top-rated title.'],
                ['popular', 'Popular', 'Include in popular title selections.'],
                ['homepage', 'Homepage', 'Allow placement on the homepage.'],
                ['searchVisible', 'Search visible', 'Include this title in search results.'],
              ].map(([key, label, description]) => (
                <label
                  className="flex cursor-pointer items-center justify-between gap-3 rounded-xl border border-white/[0.07] bg-black/10 p-3"
                  key={key}
                >
                  <span>
                    <span className="block text-[11px] font-semibold text-slate-200">{label}</span>
                    <span className="mt-1 block text-[9px] text-slate-500">{description}</span>
                  </span>
                  <input
                    checked={form.publishing[key]}
                    className="h-4 w-4 accent-red-500"
                    onChange={(event) => updatePublishing(key, event.target.checked)}
                    type="checkbox"
                  />
                </label>
              ))}
            </div>

            <p className="rounded-xl border border-amber-400/15 bg-amber-400/[0.05] p-3 text-[10px] leading-5 text-amber-200/80">
              Content and publishing settings remain in frontend state for this session. No external publishing or scheduling is performed.
            </p>
          </div>
        )}

        {activeStep === 4 && (
          <div className="space-y-5">
            <SectionHeading
              description="Manage licensing, access rules, availability, and search metadata."
              title="Rights & discoverability"
            />
            <section className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
              <SectionHeading title="Production & licensing" />
              <div className="grid gap-3 sm:grid-cols-2">
                <Field label="Production company">
                  <input
                    className={inputClass}
                    onChange={(event) => updateRights('productionCompany', event.target.value)}
                    value={form.rights.productionCompany}
                  />
                </Field>
                <Field label="Copyright owner">
                  <input
                    className={inputClass}
                    onChange={(event) => updateRights('copyrightOwner', event.target.value)}
                    value={form.rights.copyrightOwner}
                  />
                </Field>
                <Field label="License start date">
                  <input
                    className={inputClass}
                    onChange={(event) => updateRights('licenseStart', event.target.value)}
                    type="date"
                    value={form.rights.licenseStart}
                  />
                </Field>
                <Field label="License expiry date">
                  <input
                    className={inputClass}
                    onChange={(event) => updateRights('licenseExpiry', event.target.value)}
                    type="date"
                    value={form.rights.licenseExpiry}
                  />
                </Field>
                <div className="sm:col-span-2">
                  <Field label="Available territories">
                    <input
                      className={inputClass}
                      onChange={(event) => updateRights('territories', event.target.value)}
                      placeholder="e.g. India, United States"
                      value={form.rights.territories}
                    />
                  </Field>
                </div>
              </div>
            </section>

            <section className="rounded-xl border border-white/[0.07] bg-black/10 p-4">
              <SectionHeading title="SEO metadata" />
              <div className="grid gap-3 sm:grid-cols-2">
                <Field label="URL slug">
                  <input
                    className={inputClass}
                    onChange={(event) => updatePublishing('slug', event.target.value)}
                    placeholder="title-url-slug"
                    value={form.publishing.slug}
                  />
                </Field>
                <Field label="SEO title">
                  <input
                    className={inputClass}
                    maxLength={160}
                    onChange={(event) => updatePublishing('seoTitle', event.target.value)}
                    value={form.publishing.seoTitle}
                  />
                </Field>
                <div className="sm:col-span-2">
                  <Field label="Meta description">
                    <textarea
                      className={textareaClass}
                      maxLength={300}
                      onChange={(event) => updatePublishing('metaDescription', event.target.value)}
                      value={form.publishing.metaDescription}
                    />
                  </Field>
                </div>
                <div className="sm:col-span-2">
                  <Field label="SEO keywords">
                    <input
                      className={inputClass}
                      onChange={(event) => updatePublishing('seoKeywords', event.target.value)}
                      placeholder="Comma-separated keywords"
                      value={form.publishing.seoKeywords}
                    />
                  </Field>
                </div>
              </div>
            </section>
          </div>
        )}
      </div>

      {formError && (
        <div className="mx-4 mb-3 rounded-xl border border-red-500/25 bg-red-500/10 px-4 py-3 text-xs text-red-200 sm:mx-5" role="alert">
          {formError}
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3 border-t border-white/[0.07] bg-black/10 px-4 py-3 sm:px-5">
        <p className="text-[9px] text-slate-600">
          Step {activeStep + 1} of {steps.length}
        </p>
        <div className="flex items-center gap-2">
          {activeStep > 0 && (
            <button
              className={secondaryButtonClass}
              onClick={() => {
                setErrors({})
                setActiveStep((current) => Math.max(current - 1, 0))
              }}
              type="button"
            >
              Previous
            </button>
          )}
          {activeStep < steps.length - 1 ? (
            <>
              <button className={secondaryButtonClass} onClick={goNext} type="button">
                Next
              </button>
              {(mode === 'edit' || activeStep === 3) && (
                <button className={primaryButtonClass} disabled={saving} type="submit">
                  {saving ? 'Saving...' : (mode === 'edit' ? 'Update Content' : 'Add Content')}
                </button>
              )}
            </>
          ) : (
            <button className={primaryButtonClass} disabled={saving} type="submit">
              {saving ? 'Saving...' : (mode === 'edit' ? 'Update Content' : 'Add Content')}
            </button>
          )}
        </div>
      </div>
    </form>
  )
}

export default AddContentForm
