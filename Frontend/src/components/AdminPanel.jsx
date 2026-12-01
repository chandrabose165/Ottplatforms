import { useCallback, useEffect, useMemo, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import { catalog } from '../data/catalog.js'
import { ALLOWED_VIDEO_EXTS, LANGUAGE_CATALOG, formatFileSize, getExtension, statusBadgeClass } from '../utils/mediaHelpers.js'
import AdminMediaManager from './AdminMediaManager.jsx'
import Icon from './Icon.jsx'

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

function AdminPanel() {
  const [activeSection, setActiveSection] = useState('Dashboard')
  const [contentItems, setContentItems] = useState(() =>
    catalog.map((item) => ({ ...item, published: true })),
  )
  const [contentSearch, setContentSearch] = useState('')
  const [showAddTitle, setShowAddTitle] = useState(false)
  const [selectedMediaId, setSelectedMediaId] = useState(null)
  const [videoFile, setVideoFile] = useState(null)
  const [posterFile, setPosterFile] = useState(null)
  const [uploadProgress, setUploadProgress] = useState(null)
  const [uploadError, setUploadError] = useState('')
  const [newTitleForm, setNewTitleForm] = useState({
    title: '',
    type: 'Movie',
    genre: 'Action',
    description: '',
    year: String(new Date().getFullYear()),
    originalLanguage: 'Telugu',
    languages: 'Telugu, English',
    rating: '7.5',
    durationMinutes: '120',
    seasons: '1',
    episodes: '8',
    episodeDurationMinutes: '45',
    seriesStatus: 'Completed',
    image: '',
  })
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
  const [dashboardStats, setDashboardStats] = useState([
    { label: 'Total Users', value: '1.2M', change: '+12%' },
    { label: 'Total Streams', value: '8.5M', change: '+18%' },
    { label: 'Revenue', value: '₹2.8Cr', change: '+30%' },
  ])
  const [activityFeed, setActivityFeed] = useState(recentActivity)
  const [liveAnalytics, setLiveAnalytics] = useState(null)

  useEffect(() => {
    let cancelled = false
    async function loadAdminData() {
      try {
        const [dash, content, userList, paymentList, platformSettings] = await Promise.all([
          cineflickApi.getAdminDashboard(),
          cineflickApi.getAdminContent(),
          cineflickApi.getAdminUsers(),
          cineflickApi.getAdminPayments(),
          cineflickApi.getAdminSettings(),
        ])
        if (cancelled) return
        if (Array.isArray(dash?.stats) && dash.stats.length > 0) setDashboardStats(dash.stats)
        if (Array.isArray(dash?.recentActivity) && dash.recentActivity.length > 0) {
          setActivityFeed(dash.recentActivity)
        }
        if (Array.isArray(content)) setContentItems(content)
        if (Array.isArray(userList)) setUsers(userList)
        if (Array.isArray(paymentList)) setPayments(paymentList)
        if (platformSettings) setSettings(platformSettings)
      } catch {
        // Keep demo fallback state if backend is offline
      }
    }
    loadAdminData()
    return () => { cancelled = true }
  }, [])

  useEffect(() => {
    let cancelled = false
    cineflickApi.getAdminAnalytics(analyticsRange)
      .then((res) => {
        if (!cancelled && res) setLiveAnalytics(res)
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [analyticsRange])

  const filteredContent = useMemo(() => {
    const query = contentSearch.trim().toLowerCase()
    return contentItems.filter((item) =>
      `${item.title} ${item.type} ${item.type === 'Series' ? 'Web Series' : ''} ${item.genre}`.toLowerCase().includes(query),
    )
  }, [contentItems, contentSearch])

  const filteredUsers = useMemo(() => {
    const query = userSearch.trim().toLowerCase()
    return users.filter((user) =>
      `${user.name} ${user.email} ${user.plan}`.toLowerCase().includes(query),
    )
  }, [userSearch, users])

  const filteredPayments = payments.filter(
    (payment) => paymentFilter === 'All' || payment.status === paymentFilter,
  )

  function updateTitleForm(field, value) {
    setNewTitleForm((current) => ({ ...current, [field]: value }))
  }

  const handleMediaItemUpdated = useCallback((updatedMedia) => {
    if (!updatedMedia?.id) return
    setContentItems((current) => {
      const exists = current.some((entry) => entry.id === updatedMedia.id)
      return exists
        ? current.map((entry) => (entry.id === updatedMedia.id ? updatedMedia : entry))
        : [updatedMedia, ...current]
    })
  }, [])

  function handleVideoFileSelect(event) {
    const file = event.target.files?.[0] || null
    setUploadError('')
    if (!file) {
      setVideoFile(null)
      return
    }
    const ext = getExtension(file.name)
    if (!ALLOWED_VIDEO_EXTS.includes(ext)) {
      setUploadError(`Unsupported video format '.${ext}'. Supported: ${ALLOWED_VIDEO_EXTS.join(', ')}`)
      setVideoFile(null)
      return
    }
    setVideoFile(file)
  }

  async function addTitle(event) {
    event.preventDefault()
    const title = newTitleForm.title.trim()
    if (!title) return
    setUploadError('')

    try {
      if (videoFile || posterFile) {
        setUploadProgress(0)
        const fd = new FormData()
        fd.append('title', title)
        fd.append('type', newTitleForm.type)
        fd.append('genre', newTitleForm.genre)
        fd.append('description', newTitleForm.description.trim())
        fd.append('year', String(newTitleForm.year))
        fd.append('originalLanguage', newTitleForm.originalLanguage)
        fd.append('languages', newTitleForm.languages)
        fd.append('rating', newTitleForm.rating)
        fd.append('published', 'true')
        if (newTitleForm.type === 'Movie') {
          fd.append('durationMinutes', String(newTitleForm.durationMinutes))
        } else {
          fd.append('seasons', String(newTitleForm.seasons))
          fd.append('episodes', String(newTitleForm.episodes))
          fd.append('episodeDurationMinutes', String(newTitleForm.episodeDurationMinutes))
          fd.append('seriesStatus', newTitleForm.seriesStatus)
        }
        if (newTitleForm.image.trim()) fd.append('imageUrl', newTitleForm.image.trim())
        if (posterFile) fd.append('posterFile', posterFile)
        if (videoFile) fd.append('videoFile', videoFile)

        const assets = await cineflickApi.uploadAdminContent(fd, setUploadProgress)
        if (assets?.media) {
          setContentItems((current) => [assets.media, ...current])
          setSelectedMediaId(assets.media.id)
        }
      } else {
        const payload = {
          title,
          type: newTitleForm.type,
          genre: newTitleForm.genre,
          description: newTitleForm.description.trim(),
          year: Number(newTitleForm.year),
          originalLanguage: newTitleForm.originalLanguage,
          rating: newTitleForm.rating,
          durationMinutes: newTitleForm.type === 'Movie' ? Number(newTitleForm.durationMinutes) : undefined,
          seasons: newTitleForm.type === 'Series' ? Number(newTitleForm.seasons) : undefined,
          episodes: newTitleForm.type === 'Series' ? Number(newTitleForm.episodes) : undefined,
          episodeDurationMinutes: newTitleForm.type === 'Series' ? Number(newTitleForm.episodeDurationMinutes) : undefined,
          seriesStatus: newTitleForm.type === 'Series' ? newTitleForm.seriesStatus : undefined,
          languages: newTitleForm.languages.split(',').map((language) => language.trim()).filter(Boolean),
          image: newTitleForm.image.trim(),
          published: true,
        }
        const created = await cineflickApi.createAdminContent(payload)
        setContentItems((current) => [created, ...current])
        setSelectedMediaId(created.id)
      }
      setNewTitleForm((current) => ({ ...current, title: '', description: '', image: '' }))
      setVideoFile(null)
      setPosterFile(null)
      setShowAddTitle(false)
    } catch (err) {
      setUploadError(err?.message || 'Upload failed. Please verify the file and try again.')
    } finally {
      setUploadProgress(null)
    }
  }

  async function togglePublish(item) {
    setContentItems((current) =>
      current.map((entry) => entry.id === item.id ? { ...entry, published: !entry.published } : entry)
    )
    try {
      const updated = await cineflickApi.toggleAdminContentPublish(item.id)
      if (updated) {
        setContentItems((current) =>
          current.map((entry) => entry.id === item.id ? updated : entry)
        )
      }
    } catch {
      // Keep local toggle if offline
    }
  }

  async function removeContent(item) {
    setContentItems((current) => current.filter((entry) => entry.id !== item.id))
    cineflickApi.deleteAdminContent(item.id).catch(() => {})
  }

  async function toggleUserStatus(user) {
    setUsers((current) =>
      current.map((entry) =>
        entry.id === user.id
          ? { ...entry, status: entry.status === 'Active' ? 'Suspended' : 'Active' }
          : entry
      )
    )
    try {
      const updated = await cineflickApi.toggleAdminUserStatus(user.id)
      if (updated) {
        setUsers((current) => current.map((entry) => entry.id === user.id ? updated : entry))
      }
    } catch {
      // Keep local toggle if offline
    }
  }

  async function removeUser(user) {
    setUsers((current) => current.filter((entry) => entry.id !== user.id))
    cineflickApi.deleteAdminUser(user.id).catch(() => {})
  }

  async function refundPayment(payment) {
    setPayments((current) =>
      current.map((entry) => entry.id === payment.id ? { ...entry, status: 'Refunded' } : entry)
    )
    try {
      const updated = await cineflickApi.refundAdminPayment(payment.id)
      if (updated) {
        setPayments((current) => current.map((entry) => entry.id === payment.id ? updated : entry))
      }
    } catch {
      // Keep local update if offline
    }
  }

  async function savePlatformSettings() {
    try {
      const saved = await cineflickApi.updateAdminSettings(settings)
      if (saved) setSettings(saved)
    } catch {
      // Keep local settings if offline
    }
    setSettingsSaved(true)
  }

  function renderDashboard() {
    return (
      <>
        <h3 className="mb-4 text-sm font-bold text-white">Dashboard Overview</h3>
        <div className="mb-6 grid gap-3 sm:grid-cols-3">
          {dashboardStats.map((stat) => (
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
            {activityFeed.map((activity, idx) => (
              <li className="flex items-start gap-3" key={`${activity.label}-${activity.sub}-${idx}`}>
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
            <p className="mt-1 text-[11px] text-slate-500">Manage demo movies and web series. Changes are local to this session.</p>
          </div>
          <button
            className="rounded-lg bg-red-600 px-3 py-2 text-[11px] font-bold text-white transition hover:bg-red-500"
            onClick={() => setShowAddTitle((open) => !open)}
            type="button"
          >
            {showAddTitle ? 'Cancel' : '+ Add title'}
          </button>
        </div>

        {showAddTitle && (
          <form className="mb-4 grid gap-3 rounded-xl border border-white/10 bg-white/[0.03] p-4 sm:grid-cols-2" onSubmit={addTitle}>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Title
              <input
                className={inputClass}
                maxLength={100}
                onChange={(event) => updateTitleForm('title', event.target.value)}
                placeholder="Enter movie or series title"
                required
                value={newTitleForm.title}
              />
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Content type
              <select
                className={inputClass}
                onChange={(event) => updateTitleForm('type', event.target.value)}
                value={newTitleForm.type}
              >
                <option value="Movie">Movie</option>
                <option value="Series">Web Series</option>
              </select>
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Genre
              <select
                className={inputClass}
                onChange={(event) => updateTitleForm('genre', event.target.value)}
                value={newTitleForm.genre}
              >
                {['Action', 'Romance', 'Horror', 'Drama', 'Sci-fi', 'Thriller', 'Documentary'].map((genre) => (
                  <option key={genre} value={genre}>{genre}</option>
                ))}
              </select>
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Release year
              <input
                className={inputClass}
                max={new Date().getFullYear() + 5}
                min="1900"
                onChange={(event) => updateTitleForm('year', event.target.value)}
                required
                type="number"
                value={newTitleForm.year}
              />
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Original language
              <select
                className={inputClass}
                onChange={(event) => {
                  const nextLang = event.target.value
                  updateTitleForm('originalLanguage', nextLang)
                  if (!newTitleForm.languages.toLowerCase().includes(nextLang.toLowerCase())) {
                    updateTitleForm('languages', `${nextLang}, English`)
                  }
                }}
                value={newTitleForm.originalLanguage}
              >
                {LANGUAGE_CATALOG.map((lang) => (
                  <option className="bg-slate-900" key={lang.code} value={lang.name}>{lang.name}</option>
                ))}
              </select>
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Audio languages
              <input
                className={inputClass}
                onChange={(event) => updateTitleForm('languages', event.target.value)}
                placeholder="Telugu, Hindi, English"
                required
                value={newTitleForm.languages}
              />
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Rating (0-10)
              <input
                className={inputClass}
                max="10"
                min="0"
                onChange={(event) => updateTitleForm('rating', event.target.value)}
                required
                step="0.1"
                type="number"
                value={newTitleForm.rating}
              />
            </label>

            {newTitleForm.type === 'Movie' ? (
              <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
                Runtime (minutes)
                <input
                  className={inputClass}
                  min="1"
                  onChange={(event) => updateTitleForm('durationMinutes', event.target.value)}
                  required
                  type="number"
                  value={newTitleForm.durationMinutes}
                />
              </label>
            ) : (
              <>
                <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
                  Number of seasons
                  <input
                    className={inputClass}
                    min="1"
                    onChange={(event) => updateTitleForm('seasons', event.target.value)}
                    required
                    type="number"
                    value={newTitleForm.seasons}
                  />
                </label>
                <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
                  Number of episodes
                  <input
                    className={inputClass}
                    min="1"
                    onChange={(event) => updateTitleForm('episodes', event.target.value)}
                    required
                    type="number"
                    value={newTitleForm.episodes}
                  />
                </label>
                <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
                  Average episode length (minutes)
                  <input
                    className={inputClass}
                    min="1"
                    onChange={(event) => updateTitleForm('episodeDurationMinutes', event.target.value)}
                    required
                    type="number"
                    value={newTitleForm.episodeDurationMinutes}
                  />
                </label>
                <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
                  Series status
                  <select
                    className={inputClass}
                    onChange={(event) => updateTitleForm('seriesStatus', event.target.value)}
                    value={newTitleForm.seriesStatus}
                  >
                    <option>Ongoing</option>
                    <option>Completed</option>
                  </select>
                </label>
              </>
            )}

            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400 sm:col-span-2">
              Synopsis
              <textarea
                className="min-h-20 rounded-xl border border-white/10 bg-white/[0.04] px-3 py-2 text-xs text-white outline-none placeholder:text-slate-500 focus:border-red-500/60"
                maxLength={500}
                onChange={(event) => updateTitleForm('description', event.target.value)}
                placeholder="Short description of the title"
                value={newTitleForm.description}
              />
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Poster image URL (optional)
              <input
                className={inputClass}
                onChange={(event) => updateTitleForm('image', event.target.value)}
                placeholder="https://example.com/poster.jpg"
                type="url"
                value={newTitleForm.image}
              />
            </label>
            <label className="grid gap-1.5 text-[10px] font-semibold text-slate-400">
              Or upload poster file (optional)
              <input
                accept="image/png,image/jpeg,image/webp"
                className="h-10 rounded-xl border border-white/10 bg-white/[0.04] px-3 py-2 text-[11px] text-slate-300 file:mr-2 file:rounded file:border-0 file:bg-white/10 file:px-2 file:py-0.5 file:text-[10px] file:text-white"
                onChange={(e) => setPosterFile(e.target.files?.[0] || null)}
                type="file"
              />
            </label>
            <div className="rounded-xl border border-dashed border-white/15 bg-white/[0.02] p-3 sm:col-span-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="text-[11px] font-semibold text-white">Original movie/video file (auto HLS transcoding)</p>
                  <p className="text-[10px] text-slate-400">
                    Upload once ({ALLOWED_VIDEO_EXTS.join(', ')}). FFprobe + FFmpeg automatically generate supported qualities without upscaling.
                  </p>
                </div>
                <input
                  accept={ALLOWED_VIDEO_EXTS.map((e) => `.${e}`).join(',')}
                  aria-label="Original movie video file"
                  className="text-[11px] text-slate-300 file:mr-2 file:rounded-lg file:border-0 file:bg-red-600/80 file:px-3 file:py-1.5 file:text-[11px] file:font-semibold file:text-white hover:file:bg-red-500"
                  onChange={handleVideoFileSelect}
                  type="file"
                />
              </div>
              {videoFile && (
                <p className="mt-2 text-[11px] text-green-300">
                  Selected: <strong>{videoFile.name}</strong> ({formatFileSize(videoFile.size)})
                </p>
              )}
              {uploadProgress !== null && (
                <div className="mt-2 space-y-1">
                  <div className="flex justify-between text-[10px] text-slate-300">
                    <span>Uploading movie file...</span>
                    <span>{uploadProgress}%</span>
                  </div>
                  <div className="h-1.5 overflow-hidden rounded-full bg-white/10">
                    <div className="h-full bg-red-500 transition-all" style={{ width: `${uploadProgress}%` }} />
                  </div>
                </div>
              )}
              {uploadError && (
                <p className="mt-2 text-[11px] text-red-300">{uploadError}</p>
              )}
            </div>
            <div className="flex items-center justify-end gap-2 sm:col-span-2">
              <button
                className={secondaryButtonClass}
                onClick={() => setShowAddTitle(false)}
                type="button"
              >
                Cancel
              </button>
              <button
                className="rounded-lg bg-red-600 px-4 py-2 text-[11px] font-bold text-white hover:bg-red-500 disabled:opacity-60"
                disabled={uploadProgress !== null}
                type="submit"
              >
                {uploadProgress !== null
                  ? `Uploading ${uploadProgress}%`
                  : `Upload & Add ${newTitleForm.type === 'Movie' ? 'movie' : 'web series'}`}
              </button>
            </div>
          </form>
        )}

        {selectedMediaId && (
          <AdminMediaManager
            mediaId={selectedMediaId}
            onClose={() => setSelectedMediaId(null)}
            onMediaUpdated={handleMediaItemUpdated}
          />
        )}

        <input
          aria-label="Search content"
          className={`${inputClass} mb-3 w-full sm:max-w-xs`}
          onChange={(event) => setContentSearch(event.target.value)}
          placeholder="Search title, type, or genre"
          value={contentSearch}
        />
        <div className="max-h-[460px] overflow-auto rounded-xl border border-white/[0.07]">
          <table className="w-full min-w-[760px] text-left text-xs">
            <thead className="sticky top-0 bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-3 py-3">Title</th>
                <th className="px-3 py-3">Type</th>
                <th className="px-3 py-3">Genre</th>
                <th className="px-3 py-3">Status</th>
                <th className="px-3 py-3">Media Pipeline</th>
                <th className="px-3 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {filteredContent.map((item) => (
                <tr key={item.id}>
                  <td className="px-3 py-3 font-semibold text-white">
                    {item.title}
                    {item.originalResolution && (
                      <span className="ml-2 text-[10px] font-normal text-slate-400">{item.originalResolution}</span>
                    )}
                  </td>
                  <td className="px-3 py-3 text-slate-400">{item.type === 'Series' ? 'Web Series' : item.type}</td>
                  <td className="px-3 py-3 text-slate-400">{item.genre}</td>
                  <td className="px-3 py-3">
                    <span className={item.published ? 'text-green-400' : 'text-amber-300'}>
                      {item.published ? 'Published' : 'Draft'}
                    </span>
                  </td>
                  <td className="px-3 py-3">
                    <span className={`rounded-full border px-2 py-0.5 text-[10px] font-bold ${statusBadgeClass(item.processingStatus)}`}>
                      {item.processingStatus || 'READY'}
                    </span>
                  </td>
                  <td className="px-3 py-3">
                    <div className="flex justify-end gap-2">
                    <button
                      className={secondaryButtonClass}
                      onClick={() => setSelectedMediaId((cur) => (cur === item.id ? null : item.id))}
                      type="button"
                    >
                      {selectedMediaId === item.id ? 'Hide Media' : 'Manage Media'}
                    </button>
                    <button
                      className={secondaryButtonClass}
                      onClick={() => togglePublish(item)}
                      type="button"
                    >
                      {item.published ? 'Unpublish' : 'Publish'}
                    </button>
                    <button
                      aria-label={`Remove ${item.title}`}
                      className={removeButtonClass}
                      onClick={() => {
                        if (selectedMediaId === item.id) setSelectedMediaId(null)
                        removeContent(item)
                      }}
                      type="button"
                    >
                      Remove
                    </button>
                    </div>
                  </td>
                </tr>
              ))}
              {filteredContent.length === 0 && (
                <tr><td className="px-3 py-8 text-center text-slate-500" colSpan="6">No titles match your search.</td></tr>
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
                      onClick={() => toggleUserStatus(user)}
                      type="button"
                    >
                      {user.status === 'Active' ? 'Suspend' : 'Activate'}
                    </button>
                    <button
                      aria-label={`Remove ${user.name}`}
                      className={removeButtonClass}
                      onClick={() => removeUser(user)}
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
    const data = liveAnalytics || analyticsData[analyticsRange]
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
                      onClick={() => refundPayment(payment)}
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
            onClick={savePlatformSettings}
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
              onClick={() => setActiveSection(link)}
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
