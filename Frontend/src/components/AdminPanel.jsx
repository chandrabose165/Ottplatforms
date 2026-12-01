import { useEffect, useMemo, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import { catalog } from '../data/catalog.js'
import AddContentForm from './AddContentForm.jsx'
import Icon from './Icon.jsx'

const inputClass =
  'h-11 w-full rounded-xl border border-white/10 bg-white/[0.04] px-3 text-xs text-white outline-none placeholder:text-slate-600 focus:border-red-500/60'
const buttonClass =
  'rounded-lg border border-white/10 px-3 py-2 text-[11px] font-semibold text-slate-300 transition hover:border-white/25 hover:bg-white/[0.05] hover:text-white'

function SectionTitle({ title, description }) {
  return (
    <div className="mb-5">
      <h3 className="text-base font-bold text-white">{title}</h3>
      {description && <p className="mt-1 text-[11px] text-slate-500">{description}</p>}
    </div>
  )
}

function AdminPanel({ currentUserId }) {
  const [activeSection, setActiveSection] = useState('Content')
  const [contentItems, setContentItems] = useState(() =>
    catalog.map((item, index) => ({
      ...item,
      contentId: `CF-${String(index + 1001).padStart(4, '0')}`,
      published: true,
      publishStatus: 'Published',
      uploadStatus: 'Ready',
    })),
  )
  const [showUpload, setShowUpload] = useState(false)
  const [editingId, setEditingId] = useState(null)
  const [contentFormError, setContentFormError] = useState('')
  const [search, setSearch] = useState('')
  const [typeFilter, setTypeFilter] = useState('All')
  const [statusFilter, setStatusFilter] = useState('All')
  const [users, setUsers] = useState([])
  const [usersLoading, setUsersLoading] = useState(false)
  const [usersError, setUsersError] = useState('')
  const [userSearch, setUserSearch] = useState('')
  const [usersRefreshKey, setUsersRefreshKey] = useState(0)
  const [deletingUserId, setDeletingUserId] = useState(null)
  const [platformSettings, setPlatformSettings] = useState({
    newRegistrations: true,
    maintenanceMode: false,
    emailNotifications: true,
  })
  const [settingsSaved, setSettingsSaved] = useState(false)

  const filteredContent = useMemo(() => {
    const query = search.trim().toLowerCase()
    return contentItems.filter((item) => {
      const status = item.publishStatus || (item.published ? 'Published' : 'Draft')
      return (
        (!query || `${item.title} ${item.originalTitle || ''} ${item.genre || ''}`.toLowerCase().includes(query)) &&
        (typeFilter === 'All' || item.type === typeFilter) &&
        (statusFilter === 'All' || status === statusFilter)
      )
    })
  }, [contentItems, search, statusFilter, typeFilter])

  const filteredUsers = useMemo(() => {
    const query = userSearch.trim().toLowerCase()
    return users.filter((user) =>
      !query || `${user.name} ${user.email} ${user.plan} ${user.membership} ${user.role}`
        .toLowerCase()
        .includes(query),
    )
  }, [users, userSearch])

  useEffect(() => {
    if (activeSection !== 'Users') return undefined
    let cancelled = false
    cineflickApi.getAdminUsers()
      .then((result) => {
        if (!cancelled) setUsers(result)
      })
      .catch((error) => {
        if (!cancelled) setUsersError(error?.message || 'Unable to load user profiles.')
      })
      .finally(() => {
        if (!cancelled) setUsersLoading(false)
      })
    return () => { cancelled = true }
  }, [activeSection, usersRefreshKey])

  function refreshUsers() {
    setUsersLoading(true)
    setUsersError('')
    setUsersRefreshKey((current) => current + 1)
  }

  function updatePlatformSetting(field, value) {
    setPlatformSettings((current) => ({ ...current, [field]: value }))
    setSettingsSaved(false)
  }

  function renderSettings() {
    const settings = [
      ['newRegistrations', 'New registrations', 'Allow visitors to create new accounts.'],
      ['maintenanceMode', 'Maintenance mode', 'Show a maintenance notice across the service.'],
      ['emailNotifications', 'Email notifications', 'Send demo account and billing notifications.'],
    ]

    return (
      <>
        <SectionTitle
          description="These demo settings apply only in this page session."
          title="Platform Settings"
        />
        <div className="space-y-3">
          {settings.map(([field, label, description]) => (
            <div
              className="flex items-center justify-between gap-4 rounded-2xl border border-white/[0.08] bg-white/[0.03] px-5 py-5"
              key={field}
            >
              <span>
                <span className="block text-sm font-semibold text-white">{label}</span>
                <span className="mt-1 block text-xs text-slate-400">{description}</span>
              </span>
              <button
                aria-checked={platformSettings[field]}
                aria-label={label}
                className={`relative h-6 w-11 shrink-0 rounded-full transition ${
                  platformSettings[field] ? 'bg-red-500' : 'bg-slate-700'
                }`}
                onClick={() => updatePlatformSetting(field, !platformSettings[field])}
                role="switch"
                type="button"
              >
                <span
                  className={`absolute top-1 h-4 w-4 rounded-full bg-white transition-all ${
                    platformSettings[field] ? 'left-6' : 'left-1'
                  }`}
                />
              </button>
            </div>
          ))}
        </div>
        <div className="mt-6 flex flex-wrap items-center justify-between gap-3">
          {settingsSaved && (
            <p className="text-xs text-green-300" role="status">
              Settings saved for this session.
            </p>
          )}
          <button
            className="rounded-xl bg-red-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-red-500"
            onClick={() => setSettingsSaved(true)}
            type="button"
          >
            Save settings
          </button>
        </div>
      </>
    )
  }

  async function deleteUser(user) {
    if (String(user.id) === String(currentUserId)) {
      setUsersError('You cannot delete the administrator account currently signed in.')
      return
    }
    if (!window.confirm(`Permanently delete ${user.name} (${user.email})?`)) return

    setDeletingUserId(user.id)
    setUsersError('')
    try {
      await cineflickApi.deleteAdminUser(user.id)
      setUsers((current) => current.filter((entry) => entry.id !== user.id))
    } catch (error) {
      setUsersError(error?.message || `Unable to delete ${user.name}.`)
    } finally {
      setDeletingUserId(null)
    }
  }

  function openUpload(item = null) {
    setEditingId(item?.id || null)
    setContentFormError('')
    setShowUpload(true)
  }

  function saveContent(formData) {
    const existing = contentItems.find((item) => item.id === editingId)
    const publishStatus = formData.publishing.status || 'Draft'
    const licenseStart = formData.rights.licenseStart
    const licenseExpiry = formData.rights.licenseExpiry
    const year = Number(formData.releaseDate.slice(0, 4)) || existing?.year || new Date().getFullYear()
    const duplicate = contentItems.find((item) =>
      item.id !== editingId &&
      item.title.toLowerCase() === formData.title.trim().toLowerCase() &&
      Number(item.year) === year,
    )

    if (licenseStart && licenseExpiry && licenseExpiry < licenseStart) {
      setContentFormError('License expiry must be after the start date.')
      return
    }
    if (duplicate) {
      setContentFormError('Duplicate content detected.')
      return
    }

    const type = formData.type === 'Web Series' ? 'Series' : 'Movie'
    const seasons = formData.series.seasons
    const episodeCount = seasons.reduce((total, season) => total + season.episodes.length, 0)
    const item = {
      ...existing,
      id: editingId || `admin-${Date.now()}`,
      contentId: formData.contentId,
      title: formData.title.trim(),
      originalTitle: formData.originalTitle.trim(),
      type,
      genre: formData.genres[0] || formData.subgenre || existing?.genre || 'Drama',
      description: formData.description.trim(),
      year,
      rating: formData.movie.rating || formData.series.rating || existing?.rating || '',
      duration: type === 'Movie'
        ? (formData.movie.runtime ? `${formData.movie.runtime} min` : existing?.duration || '')
        : `${episodeCount} eps`,
      languages: [...formData.originalLanguages],
      image: formData.artwork.posterUrl || existing?.image || '',
      certificateFile: formData.certificateFile,
      certificateFileName: formData.certificateFile?.name || '',
      seasons: type === 'Series' ? seasons.length : undefined,
      episodes: type === 'Series' ? episodeCount : undefined,
      published: publishStatus === 'Published',
      publishStatus,
      uploadStatus: publishStatus === 'Draft' ? 'Draft' : 'Ready',
      videoName: formData.movie.videoFile?.name || '',
      formData,
    }

    setContentItems((current) =>
      editingId ? current.map((entry) => entry.id === editingId ? item : entry) : [item, ...current],
    )
    setShowUpload(false)
    setContentFormError('')
  }

  function renderContent() {
    if (showUpload) {
      return (
        <div>
          {contentFormError && (
            <div className="mb-4 rounded-xl border border-red-500/20 bg-red-500/[0.08] p-4 text-xs text-red-200" role="alert">
              {contentFormError}
            </div>
          )}
          <AddContentForm
            initialContent={contentItems.find((item) => item.id === editingId) || null}
            mode={editingId ? 'edit' : 'create'}
            onCancel={() => {
              setShowUpload(false)
              setEditingId(null)
              setContentFormError('')
            }}
            onSave={saveContent}
          />
        </div>
      )
    }

    return (
      <>
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <SectionTitle title="Content Library" description="Movies, web series, artwork, seasons, episodes, access and publishing." />
          <button
            className="rounded-lg bg-red-600 px-4 py-2.5 text-xs font-bold text-white transition hover:bg-red-500"
            onClick={() => openUpload()}
            type="button"
          >
            + Add content
          </button>
        </div>

        <div className="mb-4 grid gap-2 sm:grid-cols-[minmax(220px,1fr)_140px_150px]">
          <input
            aria-label="Search content"
            className={inputClass}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Search title or genre"
            value={search}
          />
          <select className={inputClass} onChange={(event) => setTypeFilter(event.target.value)} value={typeFilter}>
            <option>All</option><option>Movie</option><option>Series</option>
          </select>
          <select className={inputClass} onChange={(event) => setStatusFilter(event.target.value)} value={statusFilter}>
            <option>All</option><option>Published</option><option>Draft</option><option>Scheduled</option><option>Archived</option>
          </select>
        </div>

        <div className="overflow-x-auto rounded-xl border border-white/[0.07]">
          <table className="w-full min-w-[840px] text-left text-xs">
            <thead className="bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-3 py-3">Content</th><th className="px-3 py-3">Type</th><th className="px-3 py-3">Year</th>
                <th className="px-3 py-3">Status</th><th className="px-3 py-3">Upload</th><th className="px-3 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {filteredContent.map((item) => (
                <tr key={item.id}>
                  <td className="px-3 py-3">
                    <p className="font-semibold text-white">{item.title}</p>
                    <p className="mt-1 text-[10px] text-slate-500">{item.contentId}</p>
                  </td>
                  <td className="px-3 py-3 text-slate-400">{item.type === 'Series' ? 'Web Series' : 'Movie'}</td>
                  <td className="px-3 py-3 text-slate-400">{item.year}</td>
                  <td className="px-3 py-3">
                    <span className={item.publishStatus === 'Published' ? 'text-green-400' : 'text-amber-300'}>
                      {item.publishStatus || 'Published'}
                    </span>
                  </td>
                  <td className="px-3 py-3 text-slate-400">{item.uploadStatus || 'Ready'}</td>
                  <td className="px-3 py-3">
                    <div className="flex justify-end gap-2">
                      <button className={buttonClass} onClick={() => openUpload(item)} type="button">Edit</button>
                      <button
                        className={buttonClass}
                        onClick={() => setContentItems((current) =>
                          current.map((entry) => entry.id === item.id
                            ? { ...entry, publishStatus: entry.publishStatus === 'Published' ? 'Draft' : 'Published', published: entry.publishStatus !== 'Published' }
                            : entry,
                          ),
                        )}
                        type="button"
                      >
                        {item.publishStatus === 'Published' ? 'Unpublish' : 'Publish'}
                      </button>
                      <button
                        className="rounded-lg border border-red-500/20 px-3 py-2 text-[11px] font-semibold text-red-300 hover:bg-red-500/10"
                        onClick={() => setContentItems((current) => current.filter((entry) => entry.id !== item.id))}
                        type="button"
                      >
                        Delete
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
              {!filteredContent.length && (
                <tr><td className="px-3 py-10 text-center text-slate-500" colSpan="6">No content matches the filters.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </>
    )
  }

  function renderDashboard() {
    const published = contentItems.filter((item) => item.publishStatus !== 'Draft').length
    const stats = [
      ['Total Content', contentItems.length, 'movie'],
      ['Published', published, 'check'],
      ['Web Series', contentItems.filter((item) => item.type === 'Series').length, 'tv'],
      ['Movies', contentItems.filter((item) => item.type === 'Movie').length, 'movie'],
    ]
    return (
      <>
        <SectionTitle title="Dashboard Overview" description="Content operations and publishing summary." />
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {stats.map(([label, value, icon]) => (
            <div className="rounded-xl border border-white/[0.07] bg-white/[0.03] p-4" key={label}>
              <Icon name={icon} className="mb-3 h-4 w-4 text-red-400" />
              <p className="text-2xl font-black text-white">{value}</p>
              <p className="mt-1 text-[10px] text-slate-500">{label}</p>
            </div>
          ))}
        </div>
        <div className="mt-5 rounded-xl border border-white/[0.07] p-4">
          <p className="mb-3 text-xs font-bold text-slate-300">Recently uploaded</p>
          {contentItems.slice(0, 5).map((item) => (
            <div className="flex items-center justify-between border-b border-white/[0.05] py-3 last:border-0" key={item.id}>
              <div><p className="text-xs font-semibold text-white">{item.title}</p><p className="mt-1 text-[10px] text-slate-500">{item.contentId}</p></div>
              <span className="text-[10px] text-slate-400">{item.publishStatus || 'Published'}</span>
            </div>
          ))}
        </div>
      </>
    )
  }

  function renderAnalytics() {
    const bars = [38, 52, 47, 68, 74, 91, 82]
    return (
      <>
        <SectionTitle title="Content Analytics" description="Upload, playback and publishing overview." />
        <div className="grid gap-3 sm:grid-cols-3">
          {[['Streams', '842K'], ['Watch time', '1.8M hrs'], ['Published titles', contentItems.filter((item) => item.published).length]].map(([label, value]) => (
            <div className="rounded-xl border border-white/[0.07] bg-white/[0.03] p-4" key={label}>
              <p className="text-[10px] text-slate-500">{label}</p><p className="mt-1 text-xl font-black text-white">{value}</p>
            </div>
          ))}
        </div>
        <div className="mt-5 flex h-44 items-end gap-3 rounded-xl border border-white/[0.07] p-4">
          {bars.map((height, index) => (
            <div className="flex h-full flex-1 items-end" key={index}>
              <div className="w-full rounded-t bg-gradient-to-t from-red-700 to-red-400" style={{ height: `${height}%` }} />
            </div>
          ))}
        </div>
      </>
    )
  }

  function renderUsers() {
    return (
      <>
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <SectionTitle title="User Profiles" description="Account details loaded from the user database." />
          <button
            className={buttonClass}
            disabled={usersLoading}
            onClick={refreshUsers}
            type="button"
          >
            {usersLoading ? 'Loading…' : 'Refresh'}
          </button>
        </div>
        <input
          aria-label="Search users"
          className={`${inputClass} mb-4 max-w-md`}
          onChange={(event) => setUserSearch(event.target.value)}
          placeholder="Search name, email, plan or role"
          value={userSearch}
        />
        {usersError && (
          <div className="mb-4 rounded-xl border border-red-500/20 bg-red-500/[0.08] p-4 text-xs text-red-200" role="alert">
            {usersError}
          </div>
        )}
        {usersLoading ? (
          <p className="py-10 text-center text-xs text-slate-400">Loading user profiles…</p>
        ) : usersError && !users.length ? null : (
          <div className="overflow-x-auto rounded-xl border border-white/[0.07]">
            <table className="w-full min-w-[760px] text-left text-xs">
              <thead className="bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-3 py-3">User</th>
                  <th className="px-3 py-3">Email</th>
                  <th className="px-3 py-3">Plan</th>
                  <th className="px-3 py-3">Membership</th>
                  <th className="px-3 py-3">Status</th>
                  <th className="px-3 py-3">Role</th>
                  <th className="px-3 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.06]">
                {filteredUsers.map((user) => (
                  <tr key={user.id}>
                    <td className="px-3 py-3">
                      <p className="font-semibold text-white">{user.name}</p>
                      <p className="mt-1 text-[10px] text-slate-500">ID: {user.id}</p>
                    </td>
                    <td className="px-3 py-3 text-slate-300">{user.email}</td>
                    <td className="px-3 py-3 text-slate-300">{user.plan}</td>
                    <td className="px-3 py-3 text-slate-300">{user.membership}</td>
                    <td className="px-3 py-3">
                      <span className={user.status === 'Active' ? 'text-green-400' : 'text-amber-300'}>
                        {user.status}
                      </span>
                    </td>
                    <td className="px-3 py-3 text-slate-300">{user.role}</td>
                    <td className="px-3 py-3 text-right">
                      <button
                        className="rounded-lg border border-red-500/25 px-3 py-2 text-[11px] font-semibold text-red-300 transition hover:border-red-500/50 hover:bg-red-500/10 disabled:cursor-not-allowed disabled:opacity-50"
                        disabled={deletingUserId !== null || String(user.id) === String(currentUserId)}
                        onClick={() => deleteUser(user)}
                        title={String(user.id) === String(currentUserId) ? 'You cannot delete the account currently signed in.' : undefined}
                        type="button"
                      >
                        {deletingUserId === user.id ? 'Deleting...' : 'Delete'}
                      </button>
                    </td>
                  </tr>
                ))}
                {!filteredUsers.length && (
                  <tr>
                    <td className="px-3 py-10 text-center text-slate-500" colSpan="7">
                      {users.length ? 'No users match the search.' : 'No user profiles found.'}
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </>
    )
  }

  return (
    <div className="admin-panel mb-10 overflow-hidden rounded-2xl border border-white/[0.08] bg-midnight-900">
      <div className="grid lg:grid-cols-[190px_1fr]">
        <aside className="flex gap-1 overflow-x-auto border-b border-white/[0.07] bg-white/[0.02] p-3 lg:flex-col lg:border-b-0 lg:border-r">
          {[
            ['Dashboard', 'grid'], ['Content', 'movie'], ['Users', 'user'], ['Analytics', 'trendingUp'], ['Settings', 'settings'],
          ].map(([label, icon]) => (
            <button
              className={`flex shrink-0 items-center gap-2 rounded-lg px-3 py-2.5 text-xs font-semibold transition lg:w-full ${
                activeSection === label ? 'bg-red-500/15 text-red-300' : 'text-slate-500 hover:bg-white/[0.05] hover:text-white'
              }`}
              key={label}
              onClick={() => {
                if (label === 'Users') refreshUsers()
                setActiveSection(label)
              }}
              type="button"
            >
              <Icon name={icon} className="h-4 w-4" />{label}
            </button>
          ))}
        </aside>
        <section className="min-w-0 p-4 sm:p-6">
          {activeSection === 'Dashboard'
            ? renderDashboard()
            : activeSection === 'Analytics'
              ? renderAnalytics()
              : activeSection === 'Users'
                ? renderUsers()
                : activeSection === 'Settings'
                  ? renderSettings()
                  : renderContent()}
        </section>
      </div>

    </div>
  )
}

export default AdminPanel
