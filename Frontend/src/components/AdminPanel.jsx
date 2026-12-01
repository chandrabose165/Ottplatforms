import { useEffect, useMemo, useRef, useState } from 'react'
import { catalog } from '../data/catalog.js'
import Icon from './Icon.jsx'
import AddContentForm from './AddContentForm.jsx'

const sidebarLinks = ['Dashboard', 'Content', 'Users', 'Analytics', 'Payments', 'Settings']
const icons = {
  Dashboard: 'grid',
  Content: 'movie',
  Users: 'user',
  Analytics: 'trendingUp',
  Payments: 'shield',
  Settings: 'settings',
}

const recentActivity = [
  { icon: 'user', label: 'New User Registered', sub: 'alex@example.com', time: '5m ago', color: 'text-green-400' },
  { icon: 'movie', label: 'New Movie Added', sub: 'Pushpa: The Rule', time: '20m ago', color: 'text-blue-400' },
  { icon: 'star', label: 'Payment Received', sub: '₹499 — Family Plan', time: '1h ago', color: 'text-amber-400' },
  { icon: 'trendingUp', label: 'RRR crossed 1M streams', sub: 'Trending #1', time: '2h ago', color: 'text-violet-400' },
]

const initialUsers = [
  { id: 1, name: 'Alex Morgan', email: 'alex@example.com', plan: 'Premium', status: 'Active' },
  { id: 2, name: 'Sam Patel', email: 'sam@example.com', plan: 'Mobile', status: 'Active' },
  { id: 3, name: 'Jordan Lee', email: 'jordan@example.com', plan: 'Family', status: 'Suspended' },
  { id: 4, name: 'Taylor Kim', email: 'taylor@example.com', plan: 'Premium', status: 'Active' },
]

const initialPayments = [
  { id: 'CF-1042', customer: 'Alex Morgan', plan: 'Premium', amount: '₹299', date: 'Nov 28, 2026', status: 'Paid' },
  { id: 'CF-1041', customer: 'Sam Patel', plan: 'Mobile', amount: '₹149', date: 'Nov 27, 2026', status: 'Paid' },
  { id: 'CF-1040', customer: 'Jordan Lee', plan: 'Family', amount: '₹499', date: 'Nov 26, 2026', status: 'Refunded' },
  { id: 'CF-1039', customer: 'Taylor Kim', plan: 'Premium', amount: '₹299', date: 'Nov 25, 2026', status: 'Paid' },
]

const analyticsData = {
  '7 days': {
    streams: '184,320',
    newUsers: '2,418',
    completion: '74%',
    bars: [35, 54, 43, 76, 62, 88, 70],
    labels: ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'],
  },
  '30 days': {
    streams: '842,610',
    newUsers: '9,702',
    completion: '78%',
    bars: [46, 58, 52, 72, 65, 92, 80],
    labels: ['W1', 'W2', 'W3', 'W4', 'W5', 'W6', 'W7'],
  },
  '90 days': {
    streams: '2.4M',
    newUsers: '28,914',
    completion: '81%',
    bars: [38, 51, 65, 58, 75, 86, 96],
    labels: ['W1', 'W2', 'W3', 'W4', 'W5', 'W6', 'W7'],
  },
}

const inputClass =
  'h-10 rounded-xl border border-white/10 bg-white/[0.04] px-3 text-xs text-white outline-none placeholder:text-slate-500 focus:border-red-500/60'
const secondaryButtonClass =
  'rounded-lg border border-white/10 px-3 py-2 text-[11px] font-semibold text-slate-300 transition hover:border-white/25 hover:bg-white/[0.05] hover:text-white'
const removeButtonClass =
  'rounded-lg border border-red-500/25 px-3 py-2 text-[11px] font-semibold text-red-300 transition hover:border-red-500/50 hover:bg-red-500/10 hover:text-red-200'

function getContentStatus(item) {
  return item.status || item.formData?.publishing?.status || (item.published ? 'Published' : 'Draft')
}

function getContentSortDate(item) {
  const releaseDate = item.formData?.releaseDate || item.releaseDate
  if (releaseDate) {
    const releaseTime = Date.parse(releaseDate)
    if (Number.isFinite(releaseTime)) return releaseTime
  }

  const createdTime = Date.parse(item.createdAt || '')
  if (Number.isFinite(createdTime)) return createdTime
  return Number.isFinite(Number(item.year)) ? Date.UTC(Number(item.year), 0, 1) : 0
}

function ContentPoster({ item }) {
  const imageRef = useRef(null)
  const selectedFile = item.formData?.artwork?.poster
  const file = typeof File !== 'undefined' && selectedFile instanceof File ? selectedFile : null
  const imageUrl = item.formData?.artwork?.posterUrl || item.image

  useEffect(() => {
    if (!file) return undefined

    const previewUrl = URL.createObjectURL(file)
    if (imageRef.current) imageRef.current.src = previewUrl
    return () => URL.revokeObjectURL(previewUrl)
  }, [file])

  return (
    <div className="grid h-14 w-10 shrink-0 place-items-center overflow-hidden rounded-md border border-white/10 bg-white/[0.04]">
      {file || imageUrl ? (
        <img
          alt={`${item.title} poster`}
          className="h-full w-full object-cover"
          ref={imageRef}
          src={file ? undefined : imageUrl}
        />
      ) : (
        <Icon className="h-4 w-4 text-slate-600" name="movie" />
      )}
    </div>
  )
}

function AdminPanel() {
  const [activeSection, setActiveSection] = useState('Dashboard')
  const [contentItems, setContentItems] = useState(() =>
    catalog.map((item) => ({ ...item, published: true })),
  )
  const [contentSearch, setContentSearch] = useState('')
  const [contentTypeFilter, setContentTypeFilter] = useState('All')
  const [contentStatusFilter, setContentStatusFilter] = useState('All')
  const [contentSort, setContentSort] = useState('newest')
  const [contentFormMode, setContentFormMode] = useState(null)
  const [editingContentId, setEditingContentId] = useState(null)
  const [contentFormDirty, setContentFormDirty] = useState(false)
  const [contentFeedback, setContentFeedback] = useState('')
  const [users, setUsers] = useState(initialUsers)
  const [userSearch, setUserSearch] = useState('')
  const [payments, setPayments] = useState(initialPayments)
  const [paymentFilter, setPaymentFilter] = useState('All')
  const [analyticsRange, setAnalyticsRange] = useState('30 days')
  const [settings, setSettings] = useState({
    registrationsOpen: true,
    maintenanceMode: false,
    emailNotifications: true,
  })
  const [settingsSaved, setSettingsSaved] = useState(false)
  const editingContent = contentItems.find((item) => item.id === editingContentId) || null

  const filteredContent = useMemo(() => {
    const query = contentSearch.trim().toLowerCase()
    const filtered = contentItems.filter((item) => {
      const type = item.type === 'Series' ? 'Web Series' : item.type
      const searchText = `${item.title || ''} ${item.formData?.originalTitle || ''}`.toLowerCase()
      return searchText.includes(query)
        && (contentTypeFilter === 'All' || type === contentTypeFilter)
        && (contentStatusFilter === 'All' || getContentStatus(item) === contentStatusFilter)
    })

    return filtered.sort((left, right) => {
      if (contentSort === 'title') return left.title.localeCompare(right.title)
      const difference = getContentSortDate(left) - getContentSortDate(right)
      return contentSort === 'oldest' ? difference : -difference
    })
  }, [contentItems, contentSearch, contentTypeFilter, contentStatusFilter, contentSort])

  const filteredUsers = useMemo(() => {
    const query = userSearch.trim().toLowerCase()
    return users.filter((user) =>
      `${user.name} ${user.email} ${user.plan}`.toLowerCase().includes(query),
    )
  }, [userSearch, users])

  const filteredPayments = payments.filter(
    (payment) => paymentFilter === 'All' || payment.status === paymentFilter,
  )

  function closeContentForm() {
    setContentFormMode(null)
    setEditingContentId(null)
    setContentFormDirty(false)
  }

  function handleSectionNavigation(section) {
    if (section !== activeSection && contentFormMode && contentFormDirty
      && !window.confirm('Discard your unsaved content changes?')) {
      return
    }

    if (section !== activeSection && contentFormMode) closeContentForm()
    setActiveSection(section)
  }

  function createContentItem(content, existing = null) {
    const type = content.type === 'Web Series' ? 'Series' : 'Movie'
    const genres = Array.isArray(content.genres) ? content.genres : []
    const languages = [...new Set([
      ...(content.originalLanguages || []),
      ...(content.dubbingLanguages || []),
    ])]
    const dateYear = content.releaseDate ? Number(content.releaseDate.slice(0, 4)) : NaN
    const runtime = type === 'Movie' ? content.movie.runtime : ''
    const status = content.publishing?.status || 'Draft'
    const generatedId = globalThis.crypto?.randomUUID?.()
      || `${Date.now()}-${Math.random().toString(36).slice(2)}`
    const posterFile = typeof File !== 'undefined' && content.artwork?.poster instanceof File
      ? content.artwork.poster
      : null

    return {
      ...existing,
      id: existing?.id || `admin-${generatedId}`,
      title: content.title.trim(),
      originalTitle: content.originalTitle.trim(),
      type,
      genre: genres[0] || '',
      genres,
      description: content.description.trim(),
      releaseDate: content.releaseDate || '',
      year: Number.isFinite(dateYear) ? dateYear : existing?.year ?? new Date().getFullYear(),
      rating: type === 'Movie' ? content.movie.rating : content.series.rating,
      duration: runtime ? `${runtime} min` : existing?.duration || '',
      languages,
      image: posterFile ? '' : content.artwork?.posterUrl ?? (existing?.image || ''),
      status,
      createdAt: existing?.createdAt || new Date().toISOString(),
      formData: content,
      progress: existing?.progress ?? 0,
      published: status === 'Published',
    }
  }

  function saveContent(content) {
    if (contentFormMode === 'edit' && editingContentId) {
      if (!contentItems.some((item) => item.id === editingContentId)) {
        setContentFeedback('Could not update content because the selected item no longer exists.')
        closeContentForm()
        return
      }

      setContentItems((current) => current.map((item) =>
        item.id === editingContentId ? createContentItem(content, item) : item,
      ))
      setContentFeedback('Content updated successfully.')
    } else {
      setContentItems((current) => [createContentItem(content), ...current])
      setContentFeedback('Content added successfully.')
    }
    setActiveSection('Content')
    closeContentForm()
  }

  function updateContentStatus(id) {
    setContentItems((current) => current.map((item) => {
      if (item.id !== id) return item
      const status = item.published ? 'Draft' : 'Published'
      return {
        ...item,
        status,
        published: status === 'Published',
        formData: item.formData
          ? {
            ...item.formData,
            publishing: { ...item.formData.publishing, status },
          }
          : item.formData,
      }
    }))
  }

  function removeContent(id) {
    setContentItems((current) => current.filter((item) => item.id !== id))
    if (editingContentId === id) closeContentForm()
  }

  function renderDashboard() {
    const stats = [
      { label: 'Total Users', value: '1.2M', change: '+12%' },
      { label: 'Total Streams', value: '8.5M', change: '+18%' },
      { label: 'Revenue', value: '₹2.8Cr', change: '+30%' },
    ]

    return (
      <>
        <h3 className="mb-4 text-sm font-bold text-white">Dashboard Overview</h3>
        <div className="mb-6 grid gap-3 sm:grid-cols-3">
          {stats.map((stat) => (
            <div className="rounded-xl border border-white/[0.07] bg-white/[0.03] p-4" key={stat.label}>
              <p className="text-[10px] text-slate-500">{stat.label}</p>
              <p className="mt-1 text-xl font-black text-white">{stat.value}</p>
              <p className="mt-1 flex items-center gap-1 text-[10px] font-semibold text-green-400">
                <Icon name="trendingUp" className="h-3 w-3" />
                {stat.change}
              </p>
            </div>
          ))}
        </div>
        <div>
          <p className="mb-3 text-xs font-semibold text-slate-400">Recent Activity</p>
          <ul className="space-y-3">
            {recentActivity.map((activity) => (
              <li className="flex items-start gap-3" key={activity.label}>
                <div className={`mt-0.5 grid h-7 w-7 shrink-0 place-items-center rounded-full bg-white/[0.06] ${activity.color}`}>
                  <Icon name={activity.icon} className="h-3.5 w-3.5" />
                </div>
                <div className="min-w-0 flex-1">
                  <p className="text-xs font-medium text-slate-200">{activity.label}</p>
                  <p className="truncate text-[10px] text-slate-500">{activity.sub}</p>
                </div>
                <span className="shrink-0 text-[10px] text-slate-600">{activity.time}</span>
              </li>
            ))}
          </ul>
        </div>
      </>
    )
  }

  function renderContent() {
    return (
      <>
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-sm font-bold text-white">Content Library</h3>
            <p className="mt-1 text-[11px] text-slate-500">
              Manage movies and web series. Changes are local to this session.
            </p>
          </div>
          {!contentFormMode && (
            <button
              className="rounded-lg bg-red-600 px-3 py-2 text-[11px] font-bold text-white transition hover:bg-red-500"
              onClick={() => {
                setContentFeedback('')
                setEditingContentId(null)
                setContentFormDirty(false)
                setContentFormMode('create')
              }}
              type="button"
            >
              + Add title
            </button>
          )}
        </div>

        {contentFormMode && (
          <AddContentForm
            key={`${contentFormMode}-${editingContentId || 'new'}`}
            initialContent={editingContent}
            mode={contentFormMode}
            onCancel={closeContentForm}
            onDirtyChange={setContentFormDirty}
            onSave={saveContent}
          />
        )}

        {contentFeedback && (
          <p
            aria-live="polite"
            className="mb-3 rounded-xl border border-green-500/20 bg-green-500/[0.06] px-3 py-2 text-[11px] text-green-300"
            role="status"
          >
            {contentFeedback}
          </p>
        )}

        <div className="mb-3 grid gap-2 sm:grid-cols-2 xl:grid-cols-4">
          <input
            aria-label="Search content by title"
            className={`${inputClass} w-full`}
            onChange={(event) => setContentSearch(event.target.value)}
            placeholder="Search title"
            value={contentSearch}
          />
          <select
            aria-label="Filter by content type"
            className={`${inputClass} w-full`}
            onChange={(event) => setContentTypeFilter(event.target.value)}
            value={contentTypeFilter}
          >
            <option value="All">All content types</option>
            <option value="Movie">Movies</option>
            <option value="Web Series">Web Series</option>
          </select>
          <select
            aria-label="Filter by publishing status"
            className={`${inputClass} w-full`}
            onChange={(event) => setContentStatusFilter(event.target.value)}
            value={contentStatusFilter}
          >
            <option value="All">All statuses</option>
            <option value="Draft">Draft</option>
            <option value="Published">Published</option>
            <option value="Scheduled">Scheduled</option>
          </select>
          <select
            aria-label="Sort content"
            className={`${inputClass} w-full`}
            onChange={(event) => setContentSort(event.target.value)}
            value={contentSort}
          >
            <option value="title">Title (A–Z)</option>
            <option value="newest">Newest first</option>
            <option value="oldest">Oldest first</option>
          </select>
        </div>
        <p className="mb-2 text-[10px] text-slate-500">
          Showing {filteredContent.length} of {contentItems.length} titles
        </p>
        <div className="max-h-[460px] overflow-auto rounded-xl border border-white/[0.07]">
          <table className="w-full min-w-[980px] text-left text-xs">
            <thead className="sticky top-0 bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-3 py-3">Content</th>
                <th className="px-3 py-3">Type</th>
                <th className="px-3 py-3">Release date</th>
                <th className="px-3 py-3">Runtime / Seasons</th>
                <th className="px-3 py-3">Original languages</th>
                <th className="px-3 py-3">Status</th>
                <th className="px-3 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {filteredContent.map((item) => (
                <tr key={item.id}>
                  <td className="px-3 py-3">
                    <div className="flex items-center gap-3">
                      <ContentPoster item={item} />
                      <div className="min-w-0">
                        <p className="max-w-56 truncate font-semibold text-white">{item.title}</p>
                        {(item.originalTitle || item.formData?.originalTitle) && (
                          <p className="mt-1 max-w-56 truncate text-[10px] text-slate-500">
                            {item.originalTitle || item.formData.originalTitle}
                          </p>
                        )}
                      </div>
                    </div>
                  </td>
                  <td className="px-3 py-3 text-slate-400">{item.type === 'Series' ? 'Web Series' : item.type}</td>
                  <td className="px-3 py-3 text-slate-400">
                    {item.formData?.releaseDate || item.releaseDate || item.year || '—'}
                  </td>
                  <td className="px-3 py-3 text-slate-400">
                    {item.type === 'Series'
                      ? `${Array.isArray(item.formData?.series?.seasons)
                        ? item.formData.series.seasons.length
                        : Array.isArray(item.seasons) ? item.seasons.length : Number(item.seasons) || 0} seasons`
                      : item.formData?.movie?.runtime
                        ? `${item.formData.movie.runtime} min`
                        : item.duration || '—'}
                  </td>
                  <td className="max-w-48 px-3 py-3 text-slate-400">
                    <span className="line-clamp-2">
                      {(item.formData?.originalLanguages || item.languages || []).join(', ') || '—'}
                    </span>
                  </td>
                  <td className="px-3 py-3">
                    <span className={
                      getContentStatus(item) === 'Published'
                        ? 'text-green-400'
                        : getContentStatus(item) === 'Scheduled'
                          ? 'text-blue-300'
                          : 'text-amber-300'
                    }>
                      {getContentStatus(item)}
                    </span>
                  </td>
                  <td className="px-3 py-3">
                    <div className="flex justify-end gap-2">
                      <button
                        aria-label={`Edit ${item.title}`}
                        className={secondaryButtonClass}
                        disabled={Boolean(contentFormMode)}
                        onClick={() => {
                          setContentFeedback('')
                          setEditingContentId(item.id)
                          setContentFormDirty(false)
                          setContentFormMode('edit')
                        }}
                        type="button"
                      >
                        Edit
                      </button>
                      <button
                        className={secondaryButtonClass}
                        disabled={Boolean(contentFormMode)}
                        onClick={() => updateContentStatus(item.id)}
                        type="button"
                      >
                        {item.published ? 'Unpublish' : 'Publish'}
                      </button>
                      <button
                        aria-label={`Remove ${item.title}`}
                        className={removeButtonClass}
                        disabled={Boolean(contentFormMode)}
                        onClick={() => removeContent(item.id)}
                        type="button"
                      >
                        Remove
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
              {filteredContent.length === 0 && (
                <tr>
                  <td className="px-3 py-8 text-center text-slate-500" colSpan="7">
                    No content matches the current search or filters.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </>
    )
  }

  function renderUsers() {
    return (
      <>
        <div className="mb-4">
          <h3 className="text-sm font-bold text-white">User Management</h3>
          <p className="mt-1 text-[11px] text-slate-500">Demo users only; access changes do not affect real accounts.</p>
        </div>
        <input
          aria-label="Search users"
          className={`${inputClass} mb-3 w-full sm:max-w-xs`}
          onChange={(event) => setUserSearch(event.target.value)}
          placeholder="Search name, email, or plan"
          value={userSearch}
        />
        <div className="overflow-x-auto rounded-xl border border-white/[0.07]">
          <table className="w-full min-w-[580px] text-left text-xs">
            <thead className="bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-3 py-3">User</th>
                <th className="px-3 py-3">Plan</th>
                <th className="px-3 py-3">Status</th>
                <th className="px-3 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {filteredUsers.map((user) => (
                <tr key={user.id}>
                  <td className="px-3 py-3">
                    <p className="font-semibold text-white">{user.name}</p>
                    <p className="mt-1 text-[10px] text-slate-500">{user.email}</p>
                  </td>
                  <td className="px-3 py-3 text-slate-300">{user.plan}</td>
                  <td className={`px-3 py-3 ${user.status === 'Active' ? 'text-green-400' : 'text-amber-300'}`}>{user.status}</td>
                  <td className="px-3 py-3">
                    <div className="flex justify-end gap-2">
                    <button
                      className={secondaryButtonClass}
                      onClick={() => setUsers((current) =>
                        current.map((entry) =>
                          entry.id === user.id
                            ? { ...entry, status: entry.status === 'Active' ? 'Suspended' : 'Active' }
                            : entry
                        )
                      )}
                      type="button"
                    >
                      {user.status === 'Active' ? 'Suspend' : 'Activate'}
                    </button>
                    <button
                      aria-label={`Remove ${user.name}`}
                      className={removeButtonClass}
                      onClick={() => setUsers((current) =>
                        current.filter((entry) => entry.id !== user.id)
                      )}
                      type="button"
                    >
                      Remove
                    </button>
                    </div>
                  </td>
                </tr>
              ))}
              {filteredUsers.length === 0 && (
                <tr><td className="px-3 py-8 text-center text-slate-500" colSpan="4">No users match your search.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </>
    )
  }

  function renderAnalytics() {
    const data = analyticsData[analyticsRange]
    return (
      <>
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-sm font-bold text-white">Streaming Analytics</h3>
            <p className="mt-1 text-[11px] text-slate-500">Sample metrics for the selected period.</p>
          </div>
          <select
            aria-label="Analytics date range"
            className={inputClass}
            onChange={(event) => setAnalyticsRange(event.target.value)}
            value={analyticsRange}
          >
            {Object.keys(analyticsData).map((range) => (
              <option className="bg-slate-900" key={range}>{range}</option>
            ))}
          </select>
        </div>
        <div className="grid gap-3 sm:grid-cols-3">
          {[
            ['Streams', data.streams],
            ['New users', data.newUsers],
            ['Completion rate', data.completion],
          ].map(([label, value]) => (
            <div className="rounded-xl border border-white/[0.07] bg-white/[0.03] p-4" key={label}>
              <p className="text-[10px] text-slate-500">{label}</p>
              <p className="mt-1 text-xl font-black text-white">{value}</p>
            </div>
          ))}
        </div>
        <div className="mt-5 rounded-xl border border-white/[0.07] bg-white/[0.03] p-4">
          <p className="mb-5 text-xs font-semibold text-slate-300">Streams over time</p>
          <div className="flex h-40 items-end justify-around gap-3 border-b border-white/10 px-2">
            {data.bars.map((height, index) => (
              <div className="flex h-full flex-1 flex-col items-center justify-end gap-2" key={`${data.labels[index]}-${index}`}>
                <div
                  aria-label={`${data.labels[index]}: ${height}%`}
                  className="w-full max-w-10 rounded-t-md bg-gradient-to-t from-red-700 to-red-400"
                  role="img"
                  style={{ height: `${height}%` }}
                />
                <span className="text-[9px] text-slate-500">{data.labels[index]}</span>
              </div>
            ))}
          </div>
        </div>
      </>
    )
  }

  function renderPayments() {
    return (
      <>
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-sm font-bold text-white">Payments</h3>
            <p className="mt-1 text-[11px] text-slate-500">Demo transactions; no real payment processing.</p>
          </div>
          <select
            aria-label="Filter payments by status"
            className={inputClass}
            onChange={(event) => setPaymentFilter(event.target.value)}
            value={paymentFilter}
          >
            {['All', 'Paid', 'Refunded'].map((status) => (
              <option className="bg-slate-900" key={status}>{status}</option>
            ))}
          </select>
        </div>
        <div className="overflow-x-auto rounded-xl border border-white/[0.07]">
          <table className="w-full min-w-[620px] text-left text-xs">
            <thead className="bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-3 py-3">Reference</th>
                <th className="px-3 py-3">Customer</th>
                <th className="px-3 py-3">Plan</th>
                <th className="px-3 py-3">Amount</th>
                <th className="px-3 py-3">Status</th>
                <th className="px-3 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {filteredPayments.map((payment) => (
                <tr key={payment.id}>
                  <td className="px-3 py-3 font-semibold text-white">{payment.id}</td>
                  <td className="px-3 py-3 text-slate-300">{payment.customer}</td>
                  <td className="px-3 py-3 text-slate-400">{payment.plan}</td>
                  <td className="px-3 py-3 text-slate-300">{payment.amount}</td>
                  <td className={`px-3 py-3 ${payment.status === 'Paid' ? 'text-green-400' : 'text-amber-300'}`}>{payment.status}</td>
                  <td className="px-3 py-3 text-right">
                    <button
                      className={secondaryButtonClass}
                      disabled={payment.status === 'Refunded'}
                      onClick={() => setPayments((current) =>
                        current.map((entry) => entry.id === payment.id ? { ...entry, status: 'Refunded' } : entry)
                      )}
                      type="button"
                    >
                      Refund
                    </button>
                  </td>
                </tr>
              ))}
              {filteredPayments.length === 0 && (
                <tr><td className="px-3 py-8 text-center text-slate-500" colSpan="6">No payments match this filter.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </>
    )
  }

  function renderSettings() {
    const options = [
      ['registrationsOpen', 'New registrations', 'Allow visitors to create new accounts.'],
      ['maintenanceMode', 'Maintenance mode', 'Show a maintenance notice across the service.'],
      ['emailNotifications', 'Email notifications', 'Send demo account and billing notifications.'],
    ]

    return (
      <>
        <div className="mb-5">
          <h3 className="text-sm font-bold text-white">Platform Settings</h3>
          <p className="mt-1 text-[11px] text-slate-500">These demo settings apply only in this page session.</p>
        </div>
        <div className="space-y-3">
          {options.map(([key, label, description]) => (
            <label className="flex cursor-pointer items-center justify-between gap-4 rounded-xl border border-white/[0.07] bg-white/[0.03] p-4" key={key}>
              <span>
                <span className="block text-xs font-semibold text-white">{label}</span>
                <span className="mt-1 block text-[10px] text-slate-500">{description}</span>
              </span>
              <input
                checked={settings[key]}
                className="h-4 w-4 accent-red-500"
                onChange={(event) => {
                  setSettings((current) => ({ ...current, [key]: event.target.checked }))
                  setSettingsSaved(false)
                }}
                type="checkbox"
              />
            </label>
          ))}
        </div>
        <div className="mt-5 flex items-center gap-3">
          <button
            className="rounded-lg bg-red-600 px-4 py-2.5 text-[11px] font-bold text-white transition hover:bg-red-500"
            onClick={() => setSettingsSaved(true)}
            type="button"
          >
            Save settings
          </button>
          {settingsSaved && <p className="text-[11px] text-green-400">Settings saved for this session.</p>}
        </div>
      </>
    )
  }

  const sectionViews = {
    Dashboard: renderDashboard(),
    Content: renderContent(),
    Users: renderUsers(),
    Analytics: renderAnalytics(),
    Payments: renderPayments(),
    Settings: renderSettings(),
  }

  return (
    <div className="mb-10 overflow-hidden rounded-2xl border border-white/[0.08] bg-midnight-900">
      <div className="flex items-center gap-3 border-b border-white/[0.07] bg-blue-500/10 px-6 py-4">
        <Icon name="settings" className="h-5 w-5 text-blue-400" />
        <h2 className="font-bold text-white">Admin Panel</h2>
        <span className="ml-auto rounded-full bg-amber-500/15 px-2 py-0.5 text-[10px] font-semibold text-amber-300">
          Demo
        </span>
      </div>

      <div className="grid lg:grid-cols-[180px_1fr]">
        <nav
          aria-label="Admin sections"
          className="flex gap-1 overflow-x-auto border-b border-white/[0.07] bg-white/[0.02] p-3 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden lg:flex-col lg:border-b-0 lg:border-r"
        >
          {sidebarLinks.map((link) => (
            <button
              aria-current={activeSection === link ? 'page' : undefined}
              className={`flex shrink-0 items-center gap-2 rounded-lg px-3 py-2 text-xs font-medium transition lg:w-full ${
                activeSection === link
                  ? 'bg-red-500/15 text-red-300'
                  : 'text-slate-500 hover:bg-white/[0.05] hover:text-white'
              }`}
              key={link}
              onClick={() => handleSectionNavigation(link)}
              type="button"
            >
              <Icon name={icons[link]} className="h-3.5 w-3.5" />
              {link}
            </button>
          ))}
        </nav>

        <section aria-live="polite" className="min-w-0 p-4 sm:p-5">
          {sectionViews[activeSection]}
        </section>
      </div>
    </div>
  )
}

export default AdminPanel
