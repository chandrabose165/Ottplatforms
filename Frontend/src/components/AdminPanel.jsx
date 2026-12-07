import { useCallback, useEffect, useMemo, useState } from 'react'
import { cineflickApi } from '../api/cineflickApi.js'
import { formatDurationStorage, parseDurationSeconds } from '../utils/duration.js'
import { generateIdempotencyKey } from '../utils/paymentState.js'
import AddContentForm from './AddContentForm.jsx'
import AdminMediaManager from './AdminMediaManager.jsx'
import {
  AdminGamesManager,
  AdminLiveTvManager,
  AdminSeriesSeasonsManager,
  AdminSportsManager,
} from './AdminModuleManagers.jsx'
import Icon from './Icon.jsx'

const inputClass =
  'h-11 w-full rounded-xl border border-white/10 bg-white/[0.04] px-3 text-xs text-white outline-none placeholder:text-slate-600 focus:border-red-500/60'
const buttonClass =
  'rounded-lg border border-white/10 px-3 py-2 text-[11px] font-semibold text-slate-300 transition hover:border-white/25 hover:bg-white/[0.05] hover:text-white disabled:opacity-50'

function SectionTitle({ title, description }) {
  return (
    <div className="mb-5">
      <h3 className="text-base font-bold text-white">{title}</h3>
      {description && <p className="mt-1 text-[11px] text-slate-500">{description}</p>}
    </div>
  )
}

function normalizeContentRow(item) {
  if (!item) return item
  const published = item.published !== false
  const isScheduled = Boolean(published && item.publishAt && new Date(item.publishAt) > new Date())
  return {
    ...item,
    contentId: item.contentId || item.id,
    published,
    publishStatus: item.publishStatus || (isScheduled ? 'Scheduled' : (published ? 'Published' : 'Draft')),
    uploadStatus: item.uploadStatus || item.processingStatus || 'READY',
  }
}

function AdminPanel({ currentUserId }) {
  const [activeSection, setActiveSection] = useState('Content')
  const [contentItems, setContentItems] = useState([])
  const [contentLoading, setContentLoading] = useState(true)
  const [contentError, setContentError] = useState('')
  const [showUpload, setShowUpload] = useState(false)
  const [uploadDefaultKids, setUploadDefaultKids] = useState(false)
  const [editingId, setEditingId] = useState(null)
  const [savingContent, setSavingContent] = useState(false)
  const [uploadPct, setUploadPct] = useState(null)
  const [contentFormError, setContentFormError] = useState('')
  const [contentNotice, setContentNotice] = useState('')
  const [managingMediaId, setManagingMediaId] = useState(null)
  const [managingSeries, setManagingSeries] = useState(null)
  const [search, setSearch] = useState('')
  const [typeFilter, setTypeFilter] = useState('All')
  const [statusFilter, setStatusFilter] = useState('All')

  const [dashboardData, setDashboardData] = useState(null)
  const [analyticsData, setAnalyticsData] = useState(null)
  const [analyticsRange, setAnalyticsRange] = useState('7 days')

  const [users, setUsers] = useState([])
  const [usersLoading, setUsersLoading] = useState(false)
  const [usersError, setUsersError] = useState('')
  const [userSearch, setUserSearch] = useState('')
  const [usersRefreshKey, setUsersRefreshKey] = useState(0)
  const [deletingUserId, setDeletingUserId] = useState(null)

  const [payments, setPayments] = useState([])
  const [paymentsLoading, setPaymentsLoading] = useState(false)
  const [paymentsError, setPaymentsError] = useState('')
  const [paymentsNotice, setPaymentsNotice] = useState('')
  const [paymentStatusFilter, setPaymentStatusFilter] = useState('All')
  const [refundingId, setRefundingId] = useState(null)
  const [reconcilingPayments, setReconcilingPayments] = useState(false)
  const [expandedRefundTx, setExpandedRefundTx] = useState(null)
  const [refundHistoryMap, setRefundHistoryMap] = useState({})
  const [webhookLogs, setWebhookLogs] = useState([])
  const [showWebhookLogs, setShowWebhookLogs] = useState(false)

  const [platformSettings, setPlatformSettings] = useState({
    registrationsOpen: true,
    maintenanceMode: false,
    emailNotifications: true,
  })
  const [settingsSaved, setSettingsSaved] = useState(false)

  const refreshContent = useCallback(async () => {
    setContentError('')
    try {
      const res = await cineflickApi.getAdminContent()
      if (Array.isArray(res)) {
        setContentItems(res.map(normalizeContentRow))
      }
    } catch (err) {
      setContentError(err?.message || 'Unable to load catalog content.')
    } finally {
      setContentLoading(false)
    }
  }, [])

  useEffect(() => {
    let cancelled = false
    cineflickApi.getAdminContent()
      .then((res) => {
        if (!cancelled && Array.isArray(res)) {
          setContentItems(res.map(normalizeContentRow))
        }
      })
      .catch((err) => {
        if (!cancelled) setContentError(err?.message || 'Unable to load catalog content.')
      })
      .finally(() => {
        if (!cancelled) setContentLoading(false)
      })
    return () => { cancelled = true }
  }, [])

  useEffect(() => {
    if (activeSection !== 'Dashboard') return undefined
    let cancelled = false
    cineflickApi.getAdminDashboard()
      .then((res) => { if (!cancelled && res) setDashboardData(res) })
      .catch(() => {})
    return () => { cancelled = true }
  }, [activeSection])

  useEffect(() => {
    if (activeSection !== 'Analytics') return undefined
    let cancelled = false
    cineflickApi.getAdminAnalytics(analyticsRange)
      .then((res) => { if (!cancelled && res) setAnalyticsData(res) })
      .catch(() => {})
    return () => { cancelled = true }
  }, [activeSection, analyticsRange])

  useEffect(() => {
    if (activeSection !== 'Settings') return undefined
    let cancelled = false
    cineflickApi.getAdminSettings()
      .then((res) => {
        if (!cancelled && res) {
          setPlatformSettings({
            registrationsOpen: Boolean(res.registrationsOpen),
            maintenanceMode: Boolean(res.maintenanceMode),
            emailNotifications: Boolean(res.emailNotifications),
          })
        }
      })
      .catch(() => {})
    return () => { cancelled = true }
  }, [activeSection])

  const filteredContent = useMemo(() => {
    const query = search.trim().toLowerCase()
    const now = new Date()
    return contentItems.filter((item) => {
      const futureScheduled = Boolean(item.published && item.publishAt && new Date(item.publishAt) > now)
      const status = item.publishStatus || (futureScheduled ? 'Scheduled' : (item.published ? 'Published' : 'Draft'))
      return (
        (!query || `${item.title} ${item.originalTitle || ''} ${item.genre || ''}`.toLowerCase().includes(query)) &&
        (typeFilter === 'All' || item.type === typeFilter) &&
        (statusFilter === 'All' || status === statusFilter)
      )
    })
  }, [contentItems, search, statusFilter, typeFilter])

  const kidsItems = useMemo(
    () => contentItems.filter((item) => item.kidsFriendly || item.ageRating === 'U'),
    [contentItems],
  )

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

  function loadPayments(status = paymentStatusFilter) {
    setPaymentsLoading(true)
    setPaymentsError('')
    cineflickApi.getAdminPayments(status)
      .then((res) => setPayments(Array.isArray(res) ? res : []))
      .catch((err) => setPaymentsError(err?.message || 'Unable to load payment transactions.'))
      .finally(() => setPaymentsLoading(false))
  }

  async function handleRefundPayment(tx, partial = false) {
    const remainingPaise = Math.max(0, (tx.amountPaise || 0) - (tx.refundedAmountPaise || 0))
    let amountPaise = null
    if (partial) {
      const input = window.prompt(
        `Enter partial refund amount in INR (max ₹${(remainingPaise / 100).toFixed(2)}):`,
        remainingPaise > 100 ? String(Math.floor(remainingPaise / 200)) : '1',
      )
      if (input === null) return
      const parsedInr = Number(input)
      if (!Number.isFinite(parsedInr) || parsedInr <= 0) {
        setPaymentsError('Please enter a valid positive refund amount in INR.')
        return
      }
      amountPaise = Math.round(parsedInr * 100)
    } else if (!window.confirm(`Issue full Razorpay refund for transaction ${tx.id}?`)) {
      return
    }

    setRefundingId(tx.id)
    setPaymentsError('')
    setPaymentsNotice('')
    try {
      const idempKey = generateIdempotencyKey(`rf_${tx.id}`)
      const refund = await cineflickApi.issueAdminRefund(
        tx.id,
        {
          amountPaise: amountPaise || undefined,
          reason: partial ? 'Admin partial refund' : 'Admin full refund',
          idempotencyKey: idempKey,
        },
        idempKey,
      )
      setPaymentsNotice(`Refund ${refund.razorpayRefundId || refund.id} recorded (${refund.status})`)
      loadPayments()
      if (expandedRefundTx === tx.id) {
        loadRefundsForTx(tx.id)
      }
    } catch (err) {
      setPaymentsError(err?.message || 'Unable to process refund.')
    } finally {
      setRefundingId(null)
    }
  }

  async function loadRefundsForTx(txId) {
    if (expandedRefundTx === txId) {
      setExpandedRefundTx(null)
      return
    }
    setExpandedRefundTx(txId)
    try {
      const list = await cineflickApi.getAdminPaymentRefunds(txId)
      setRefundHistoryMap((prev) => ({ ...prev, [txId]: Array.isArray(list) ? list : [] }))
    } catch {
      setRefundHistoryMap((prev) => ({ ...prev, [txId]: [] }))
    }
  }

  async function handleVerifyRefund(refundId, txId) {
    setPaymentsError('')
    try {
      const updated = await cineflickApi.verifyAdminRefund(refundId)
      setPaymentsNotice(`Refund ${updated.razorpayRefundId || updated.id} status verified: ${updated.status}`)
      loadPayments()
      const list = await cineflickApi.getAdminPaymentRefunds(txId)
      setRefundHistoryMap((prev) => ({ ...prev, [txId]: Array.isArray(list) ? list : [] }))
    } catch (err) {
      setPaymentsError(err?.message || 'Unable to verify refund status.')
    }
  }

  async function handleReconcilePayments() {
    setReconcilingPayments(true)
    setPaymentsError('')
    setPaymentsNotice('')
    try {
      const sum = await cineflickApi.reconcileAdminPayments()
      setPaymentsNotice(
        `Reconciled ${sum.scannedTransactions} open tx(s): ${sum.capturedTransactions} captured, ${sum.failedTransactions} failed, ${sum.expiredTransactions} expired, ${sum.reconciledRefunds} refund(s) updated.`,
      )
      loadPayments()
    } catch (err) {
      setPaymentsError(err?.message || 'Reconciliation failed.')
    } finally {
      setReconcilingPayments(false)
    }
  }

  async function toggleWebhookLogs() {
    if (showWebhookLogs) {
      setShowWebhookLogs(false)
      return
    }
    setShowWebhookLogs(true)
    try {
      const logs = await cineflickApi.getAdminWebhookLogs()
      setWebhookLogs(Array.isArray(logs) ? logs : [])
    } catch {
      setWebhookLogs([])
    }
  }

  function updatePlatformSetting(field, value) {
    setPlatformSettings((current) => ({ ...current, [field]: value }))
    setSettingsSaved(false)
  }

  async function savePlatformSettings() {
    try {
      const saved = await cineflickApi.updateAdminSettings(platformSettings)
      if (saved) setPlatformSettings(saved)
      setSettingsSaved(true)
    } catch {
      setSettingsSaved(false)
    }
  }

  function renderSettings() {
    const settings = [
      ['registrationsOpen', 'New registrations', 'Allow visitors to create new accounts.'],
      ['maintenanceMode', 'Maintenance mode', 'Show a maintenance notice across the service.'],
      ['emailNotifications', 'Email notifications', 'Send account and billing notifications.'],
    ]

    return (
      <>
        <SectionTitle
          description="Platform-wide operational settings saved in the backend database."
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
                aria-checked={Boolean(platformSettings[field])}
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
              Settings saved to database.
            </p>
          )}
          <button
            className="rounded-xl bg-red-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-red-500"
            onClick={savePlatformSettings}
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

  function openUpload(item = null, kidsPreset = false) {
    setEditingId(item?.id || null)
    setUploadDefaultKids(Boolean(kidsPreset || item?.kidsFriendly))
    setContentFormError('')
    setContentNotice('')
    setManagingMediaId(null)
    setManagingSeries(null)
    setShowUpload(true)
  }

  async function saveContent(formData) {
    const existing = contentItems.find((item) => item.id === editingId)
    const publishStatus = formData.publishing?.status || 'Published'
    const rawPublishAt = formData.publishing?.publishAt ? String(formData.publishing.publishAt).trim() : ''
    const parsedPublishAt = rawPublishAt ? new Date(rawPublishAt) : null
    if (rawPublishAt && (!parsedPublishAt || Number.isNaN(parsedPublishAt.getTime()))) {
      setContentFormError('Please enter a valid publish date and time.')
      return
    }
    if (publishStatus === 'Scheduled' && !parsedPublishAt) {
      setContentFormError('Please select a publish date and time when status is Scheduled.')
      return
    }
    const rawAvailableUntil = formData.publishing?.availableUntil ? String(formData.publishing.availableUntil).trim() : ''
    const parsedAvailableUntil = rawAvailableUntil ? new Date(rawAvailableUntil) : null
    if (rawAvailableUntil && (!parsedAvailableUntil || Number.isNaN(parsedAvailableUntil.getTime()))) {
      setContentFormError('Please enter a valid Availability ending date and time.')
      return
    }
    if (parsedPublishAt && parsedAvailableUntil && parsedAvailableUntil <= parsedPublishAt) {
      setContentFormError('Availability ending must be after Publish date and time.')
      return
    }
    const publishAtIso = parsedPublishAt ? parsedPublishAt.toISOString() : null
    const availableUntilIso = parsedAvailableUntil ? parsedAvailableUntil.toISOString() : null
    const isPublished = publishStatus === 'Published' || publishStatus === 'Scheduled'
    const licenseStart = formData.rights?.licenseStart
    const licenseExpiry = formData.rights?.licenseExpiry
    const year = Number(formData.releaseDate?.slice(0, 4)) || existing?.year || new Date().getFullYear()
    if (!Number.isFinite(year) || year < 1900 || year > 2100) {
      setContentFormError('Release year must be between 1900 and 2100.')
      return
    }

    if (licenseStart && licenseExpiry && licenseExpiry < licenseStart) {
      setContentFormError('License expiry must be after the start date.')
      return
    }

    const type = formData.type === 'Web Series' ? 'Series' : 'Movie'
    const seasonsList = Array.isArray(formData.series?.seasons) ? formData.series.seasons : []
    const episodeCount = seasonsList.reduce((total, season) => total + (season.episodes?.length || 0), 0)
    const combinedLangs = Array.from(new Set([
      ...(formData.originalLanguages || []),
      ...(formData.dubbingLanguages || []),
    ].map((l) => String(l || '').trim()).filter(Boolean)))
    const langs = combinedLangs.length ? combinedLangs : (existing?.languages?.length ? existing.languages : ['English'])
    const extraGenres = Array.isArray(formData.genres) ? formData.genres.slice(1) : []
    const parsedTags = Array.from(new Set([
      ...String(formData.tags || '')
        .split(',')
        .map((t) => t.trim())
        .filter(Boolean),
      ...extraGenres,
    ]))
    const genre = formData.genres?.[0] || formData.subgenre || existing?.genre || 'Action'
    const rating = (type === 'Series' ? formData.series?.rating : formData.movie?.rating) || existing?.rating || '7.5'
    const rawDesc = (formData.description || '').trim()
    const safeDesc = rawDesc.length > 1000 ? rawDesc.slice(0, 1000) : rawDesc
    const imdbValue = String(type === 'Series' ? (formData.series?.imdbId ?? '') : (formData.movie?.imdbId ?? '')).trim()
    const accessTier = String(formData.access?.type || '').toUpperCase() === 'FREE' ? 'FREE' : 'PREMIUM'
    const kidsFlag = Boolean(formData.kidsFriendly)
    const isFeatured = Boolean(formData.publishing?.featured)
    const movieRuntimeSeconds = parseDurationSeconds(formData.movie?.runtime)

    setSavingContent(true)
    setContentFormError('')
    setContentNotice('')
    setUploadPct(null)
    try {
      if (editingId) {
        const durationText = type === 'Movie'
          ? (movieRuntimeSeconds > 0 ? formatDurationStorage(formData.movie.runtime) : existing?.duration)
          : undefined
        let latestAssets = await cineflickApi.updateAdminContent(editingId, {
          title: formData.title.trim(),
          type,
          genre,
          description: safeDesc,
          year,
          originalLanguage: langs[0],
          languages: langs,
          rating: String(rating),
          duration: durationText,
          seasons: type === 'Series' ? Math.max(1, seasonsList.length || existing?.seasons || 1) : undefined,
          episodes: type === 'Series' ? episodeCount : undefined,
          seriesStatus: type === 'Series' ? (formData.series?.status || 'Ongoing') : undefined,
          published: isPublished,
          country: formData.country ?? '',
          ageRating: formData.certification || (kidsFlag ? 'U' : existing?.ageRating),
          kidsFriendly: kidsFlag,
          contentCategory: kidsFlag ? (formData.contentCategory || type) : undefined,
          targetAgeGroup: kidsFlag ? (formData.targetAgeGroup || '5-8') : undefined,
          image: formData.artwork?.posterCleared
            ? ''
            : (formData.artwork?.posterUrl || existing?.image || ''),
          backdropUrl: formData.artwork?.backdropCleared
            ? ''
            : (formData.artwork?.backdropUrl || existing?.backdropUrl || undefined),
          trailerUrl: formData.movie?.trailerUrl
            ? formData.movie.trailerUrl.trim()
            : (!formData.movie?.trailerFile ? (type === 'Movie' ? '' : (existing?.trailerUrl ?? undefined)) : undefined),
          thumbnailUrl: formData.artwork?.thumbnailCleared
            ? ''
            : (formData.artwork?.thumbnailUrl || existing?.thumbnailUrl || undefined),
          tags: parsedTags,
          featured: isFeatured,
          imdb: imdbValue,
          accessTier,
          publishAt: publishAtIso ?? '',
          availableUntil: availableUntilIso ?? '',
        })
        if (formData.artwork?.poster instanceof File) {
          const pfd = new FormData()
          pfd.append('file', formData.artwork.poster)
          latestAssets = await cineflickApi.uploadAdminContentPoster(editingId, pfd)
        }
        if (formData.artwork?.backdrop instanceof File) {
          const bfd = new FormData()
          bfd.append('file', formData.artwork.backdrop)
          latestAssets = await cineflickApi.uploadAdminContentBackdrop(editingId, bfd)
        }
        if (formData.artwork?.thumbnail instanceof File) {
          const thfd = new FormData()
          thfd.append('file', formData.artwork.thumbnail)
          latestAssets = await cineflickApi.uploadAdminContentThumbnail(editingId, thfd)
        }
        if (formData.movie?.trailerFile instanceof File) {
          const tfd = new FormData()
          tfd.append('file', formData.movie.trailerFile)
          latestAssets = await cineflickApi.uploadAdminContentTrailer(editingId, tfd)
        }
        if (type === 'Movie' && formData.movie?.videoFile instanceof File) {
          const vfd = new FormData()
          vfd.append('file', formData.movie.videoFile)
          latestAssets = await cineflickApi.uploadAdminContentVideo(editingId, vfd, setUploadPct)
        }
        if (type === 'Series' && seasonsList.some((s) => (s.episodes || []).length > 0)) {
          const existingSeasons = await cineflickApi.getAdminSeasons(editingId).catch(() => [])
          for (let sIdx = 0; sIdx < seasonsList.length; sIdx++) {
            const srcSeason = seasonsList[sIdx]
            let targetSeason = existingSeasons.find((es) => Number(es.seasonNumber) === Number(srcSeason.number || sIdx + 1)) || existingSeasons[sIdx]
            if (!targetSeason) {
              targetSeason = await cineflickApi.createAdminSeason(editingId, {
                seasonNumber: Number(srcSeason.number) || sIdx + 1,
                title: srcSeason.name?.trim() || `Season ${sIdx + 1}`,
                description: srcSeason.description || '',
                releaseYear: year,
                published: isPublished,
              })
            }
            if (targetSeason?.id && Array.isArray(srcSeason.episodes)) {
              const existingEps = Array.isArray(targetSeason.episodes) ? targetSeason.episodes : []
              for (let eIdx = 0; eIdx < srcSeason.episodes.length; eIdx++) {
                const ep = srcSeason.episodes[eIdx]
                if (!ep.title?.trim()) continue
                const epNum = Number(ep.number) || eIdx + 1
                const existingEpisode = existingEps.find((ee) => Number(ee.episodeNumber) === epNum)
                if (existingEpisode) {
                  const duration = formatDurationStorage(ep.runtime)
                  if (duration && duration !== formatDurationStorage(existingEpisode.duration)) {
                    await cineflickApi.updateAdminEpisode(existingEpisode.id, { duration })
                  }
                  continue
                }
                const epFd = new FormData()
                epFd.append('title', ep.title.trim())
                epFd.append('episodeNumber', String(epNum))
                const duration = formatDurationStorage(ep.runtime)
                if (duration) epFd.append('duration', duration)
                if (ep.description) epFd.append('description', ep.description.trim())
                epFd.append('originalLanguage', ep.originalLanguages?.[0] || langs[0])
                epFd.append('published', String(isPublished))
                if (ep.thumbnail instanceof File) epFd.append('thumbnailFile', ep.thumbnail)
                if (ep.videoFile instanceof File) epFd.append('videoFile', ep.videoFile)
                await cineflickApi.createAdminEpisode(targetSeason.id, epFd)
              }
            }
          }
        }
        if (latestAssets?.media) {
          setContentItems((current) =>
            current.map((entry) => (entry.id === editingId ? normalizeContentRow(latestAssets.media) : entry)),
          )
        }
      } else {
        const fd = new FormData()
        fd.append('title', formData.title.trim())
        fd.append('type', type)
        fd.append('genre', genre)
        fd.append('description', safeDesc)
        fd.append('year', String(year))
        fd.append('originalLanguage', langs[0])
        fd.append('languages', langs.join(','))
        fd.append('rating', String(rating))
        if (type === 'Movie' && movieRuntimeSeconds > 0) {
          fd.append('durationMinutes', String(Math.max(1, Math.floor(movieRuntimeSeconds / 60))))
          fd.append('duration', formatDurationStorage(formData.movie.runtime))
        }
        if (type === 'Series') {
          fd.append('seasons', String(Math.max(1, seasonsList.length)))
          fd.append('episodes', String(episodeCount))
          fd.append('seriesStatus', formData.series?.status || 'Ongoing')
        }
        fd.append('published', String(isPublished))
        if (formData.country) fd.append('country', formData.country)
        if (formData.certification) fd.append('ageRating', formData.certification)
        else if (kidsFlag) fd.append('ageRating', 'U')
        fd.append('kidsFriendly', String(kidsFlag))
        if (kidsFlag) {
          fd.append('contentCategory', formData.contentCategory || type)
          if (formData.targetAgeGroup) fd.append('targetAgeGroup', formData.targetAgeGroup)
        }
        fd.append('accessTier', accessTier)
        fd.append('featured', String(isFeatured))
        if (parsedTags.length) fd.append('tags', parsedTags.join(','))
        if (imdbValue) fd.append('imdb', imdbValue)
        if (publishAtIso) fd.append('publishAt', publishAtIso)
        if (availableUntilIso) fd.append('availableUntil', availableUntilIso)
        if (formData.artwork?.posterUrl) fd.append('imageUrl', formData.artwork.posterUrl.trim())
        if (formData.artwork?.backdropUrl) fd.append('backdropUrl', formData.artwork.backdropUrl.trim())
        if (formData.artwork?.thumbnailUrl) fd.append('thumbnailUrl', formData.artwork.thumbnailUrl.trim())
        if (formData.movie?.trailerUrl) fd.append('trailerUrl', formData.movie.trailerUrl.trim())
        if (formData.artwork?.poster instanceof File) fd.append('posterFile', formData.artwork.poster)
        if (formData.artwork?.backdrop instanceof File) fd.append('backdropFile', formData.artwork.backdrop)
        if (formData.artwork?.thumbnail instanceof File) fd.append('thumbnailFile', formData.artwork.thumbnail)
        if (formData.movie?.trailerFile instanceof File) fd.append('trailerFile', formData.movie.trailerFile)
        if (type === 'Movie' && formData.movie?.videoFile instanceof File) fd.append('videoFile', formData.movie.videoFile)

        const createdAssets = await cineflickApi.uploadAdminContent(fd, setUploadPct)
        const createdId = createdAssets?.media?.id

        // Create any custom seasons/episodes entered during Web Series wizard
        if (createdId && type === 'Series' && seasonsList.some((s) => (s.episodes || []).length > 0)) {
          const existingSeasons = await cineflickApi.getAdminSeasons(createdId).catch(() => [])
          for (let sIdx = 0; sIdx < seasonsList.length; sIdx++) {
            const srcSeason = seasonsList[sIdx]
            let targetSeason = existingSeasons[sIdx]
            if (!targetSeason) {
              targetSeason = await cineflickApi.createAdminSeason(createdId, {
                seasonNumber: Number(srcSeason.number) || sIdx + 1,
                title: srcSeason.name?.trim() || `Season ${sIdx + 1}`,
                description: srcSeason.description || '',
                releaseYear: year,
                published: isPublished,
              })
            }
            if (targetSeason?.id && Array.isArray(srcSeason.episodes)) {
              for (let eIdx = 0; eIdx < srcSeason.episodes.length; eIdx++) {
                const ep = srcSeason.episodes[eIdx]
                if (!ep.title?.trim()) continue
                const epFd = new FormData()
                epFd.append('title', ep.title.trim())
                epFd.append('episodeNumber', String(Number(ep.number) || eIdx + 1))
                const duration = formatDurationStorage(ep.runtime)
                if (duration) epFd.append('duration', duration)
                if (ep.description) epFd.append('description', ep.description.trim())
                epFd.append('originalLanguage', ep.originalLanguages?.[0] || langs[0])
                epFd.append('published', String(isPublished))
                if (ep.thumbnail instanceof File) epFd.append('thumbnailFile', ep.thumbnail)
                if (ep.videoFile instanceof File) epFd.append('videoFile', ep.videoFile)
                await cineflickApi.createAdminEpisode(targetSeason.id, epFd)
              }
            }
          }
        }
      }

      const wasEditing = Boolean(editingId)
      await refreshContent()
      try {
        localStorage.setItem('cineflick.catalogUpdatedAt', String(Date.now()))
      } catch {
        // ignore storage restrictions
      }
      setShowUpload(false)
      setEditingId(null)
      setContentFormError('')
      setContentNotice(wasEditing ? 'Content updated successfully.' : 'Content added successfully.')
    } catch (err) {
      setContentFormError(err?.message || 'Unable to save content to backend database.')
    } finally {
      setSavingContent(false)
      setUploadPct(null)
    }
  }

  async function handleTogglePublish(item) {
    setContentError('')
    try {
      const updated = await cineflickApi.toggleAdminContentPublish(item.id)
      setContentItems((current) =>
        current.map((entry) => (entry.id === item.id ? normalizeContentRow(updated) : entry)),
      )
    } catch (err) {
      setContentError(err?.message || 'Unable to update publish status.')
    }
  }

  async function handleDeleteContent(item) {
    if (!window.confirm(`Permanently delete "${item.title}"?`)) return
    setContentError('')
    try {
      await cineflickApi.deleteAdminContent(item.id)
      setContentItems((current) => current.filter((entry) => entry.id !== item.id))
      if (managingMediaId === item.id) setManagingMediaId(null)
      if (managingSeries?.id === item.id) setManagingSeries(null)
    } catch (err) {
      setContentError(err?.message || 'Unable to delete content.')
    }
  }

  function renderContent(kidsOnly = false) {
    if (showUpload) {
      return (
        <div>
          {contentFormError && (
            <div className="mb-4 rounded-xl border border-red-500/20 bg-red-500/[0.08] p-4 text-xs text-red-200" role="alert">
              {contentFormError}
            </div>
          )}
          {uploadPct !== null && (
            <div className="mb-4 space-y-1 rounded-xl border border-white/10 bg-white/[0.03] p-3">
              <div className="flex justify-between text-xs text-slate-300">
                <span>Uploading content to server...</span>
                <span>{uploadPct}%</span>
              </div>
              <div className="h-1.5 overflow-hidden rounded-full bg-white/10">
                <div className="h-full bg-red-500 transition-all" style={{ width: `${uploadPct}%` }} />
              </div>
            </div>
          )}
          <AddContentForm
            defaultKidsFriendly={uploadDefaultKids}
            formError={contentFormError}
            initialContent={contentItems.find((item) => item.id === editingId) || null}
            key={`${editingId || 'new'}:${uploadDefaultKids ? 'kids' : 'std'}`}
            mode={editingId ? 'edit' : 'create'}
            onCancel={() => {
              setShowUpload(false)
              setEditingId(null)
              setContentFormError('')
            }}
            onSave={saveContent}
            saving={savingContent}
          />
        </div>
      )
    }

    const rows = kidsOnly ? kidsItems : filteredContent
    const managingSeriesItem = contentItems.find((item) => item.id === managingSeries?.id) || managingSeries

    return (
      <>
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <SectionTitle
            title={kidsOnly ? 'Kids Zone Content' : 'Content Library'}
            description={kidsOnly
              ? 'Titles marked Kids-Friendly and visible on the Kids page.'
              : 'Movies, web series, artwork, seasons, episodes, access and publishing.'}
          />
          <div className="flex items-center gap-2">
            <button className={buttonClass} disabled={contentLoading} onClick={refreshContent} type="button">
              {contentLoading ? 'Loading…' : 'Refresh'}
            </button>
            <button
              className="rounded-lg bg-red-600 px-4 py-2.5 text-xs font-bold text-white transition hover:bg-red-500"
              onClick={() => openUpload(null, kidsOnly)}
              type="button"
            >
              {kidsOnly ? '+ Add Kids content' : '+ Add content'}
            </button>
          </div>
        </div>

        {contentNotice && (
          <div className="mb-4 rounded-xl border border-emerald-500/25 bg-emerald-500/[0.08] p-4 text-xs text-emerald-200" role="status">
            {contentNotice}
          </div>
        )}

        {contentError && (
          <div className="mb-4 rounded-xl border border-red-500/20 bg-red-500/[0.08] p-4 text-xs text-red-200" role="alert">
            {contentError}
          </div>
        )}

        {!kidsOnly && (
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
        )}

        <div className="overflow-x-auto rounded-xl border border-white/[0.07]">
          <table className="w-full min-w-[840px] text-left text-xs">
            <thead className="bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-3 py-3">Content</th><th className="px-3 py-3">Type</th><th className="px-3 py-3">Year</th>
                <th className="px-3 py-3">Status</th><th className="px-3 py-3">Upload</th><th className="px-3 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {rows.map((item) => (
                <tr key={item.id}>
                  <td className="px-3 py-3">
                    <p className="font-semibold text-white">
                      {item.title}
                      {item.kidsFriendly && (
                        <span className="ml-2 rounded bg-blue-500/20 px-1.5 py-0.5 text-[9px] font-bold text-blue-300">Kids</span>
                      )}
                      {item.accessTier === 'PREMIUM' && (
                        <span className="ml-1.5 rounded bg-amber-500/20 px-1.5 py-0.5 text-[9px] font-bold text-amber-300">Premium</span>
                      )}
                    </p>
                    <p className="mt-1 text-[10px] text-slate-500">{item.contentId}</p>
                  </td>
                  <td className="px-3 py-3 text-slate-400">{item.type === 'Series' ? 'Web Series' : 'Movie'}</td>
                  <td className="px-3 py-3 text-slate-400">{item.year}</td>
                  <td className="px-3 py-3">
                    {!item.published ? (
                      <span className="text-amber-300">Draft</span>
                    ) : item.availableUntil && new Date(item.availableUntil) <= new Date() ? (
                      <span className="text-slate-400">
                        Ended · {new Date(item.availableUntil).toLocaleString()}
                      </span>
                    ) : item.publishAt && new Date(item.publishAt) > new Date() ? (
                      <span className="text-blue-300">
                        Scheduled · {new Date(item.publishAt).toLocaleString()}
                      </span>
                    ) : (
                      <span className="text-green-400">Published</span>
                    )}
                  </td>
                  <td className="px-3 py-3 text-slate-400">{item.processingStatus || item.uploadStatus || 'READY'}</td>
                  <td className="px-3 py-3">
                    <div className="flex flex-wrap justify-end gap-1.5">
                      <button className={buttonClass} onClick={() => openUpload(item)} type="button">Edit</button>
                      <button
                        className={buttonClass}
                        onClick={() => {
                          setManagingSeries(null)
                          setManagingMediaId((curr) => (curr === item.id ? null : item.id))
                        }}
                        type="button"
                      >
                        {item.type === 'Series' ? 'Media' : 'Media & Audio'}
                      </button>
                      {item.type === 'Series' && (
                        <button
                          className={buttonClass}
                          onClick={() => {
                            setManagingMediaId(null)
                            setManagingSeries((curr) => (curr?.id === item.id ? null : item))
                          }}
                          type="button"
                        >
                          Seasons
                        </button>
                      )}
                      <button
                        className={buttonClass}
                        onClick={() => handleTogglePublish(item)}
                        type="button"
                      >
                        {item.published ? 'Unpublish' : 'Publish'}
                      </button>
                      <button
                        className="rounded-lg border border-red-500/20 px-3 py-2 text-[11px] font-semibold text-red-300 hover:bg-red-500/10"
                        onClick={() => handleDeleteContent(item)}
                        type="button"
                      >
                        Delete
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
              {!rows.length && !contentLoading && (
                <tr>
                  <td className="px-3 py-10 text-center text-slate-500" colSpan="6">
                    {kidsOnly ? 'No kids content added yet. Click "+ Add Kids content" to publish.' : 'No content found. Click "+ Add content" to add movies or series.'}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {managingMediaId && (
          <AdminMediaManager
            mediaId={managingMediaId}
            onClose={() => setManagingMediaId(null)}
            onMediaUpdated={(updatedMedia) => {
              setContentItems((current) =>
                current.map((entry) => (entry.id === updatedMedia.id ? normalizeContentRow(updatedMedia) : entry)),
              )
            }}
          />
        )}

        {managingSeriesItem && (
          <AdminSeriesSeasonsManager
            onClose={() => {
              setManagingSeries(null)
              refreshContent()
            }}
            series={managingSeriesItem}
          />
        )}
      </>
    )
  }

  function renderDashboard() {
    const published = contentItems.filter((item) => item.published).length
    const stats = dashboardData?.stats?.length
      ? dashboardData.stats.map((s) => [s.label, s.value, 'grid'])
      : [
          ['Total Content', contentItems.length, 'movie'],
          ['Published', published, 'check'],
          ['Web Series', contentItems.filter((item) => item.type === 'Series').length, 'tv'],
          ['Movies', contentItems.filter((item) => item.type === 'Movie').length, 'movie'],
        ]
    return (
      <>
        <SectionTitle title="Dashboard Overview" description="Live platform operations and content summary." />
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
              <span className="text-[10px] text-slate-400">{item.published ? 'Published' : 'Draft'}</span>
            </div>
          ))}
          {!contentItems.length && <p className="text-xs text-slate-500">No catalog titles uploaded yet.</p>}
        </div>
      </>
    )
  }

  function renderAnalytics() {
    const bars = analyticsData?.bars?.length ? analyticsData.bars : [0, 0, 0, 0, 0, 0, 0]
    const maxBar = Math.max(1, ...bars)
    return (
      <>
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <SectionTitle title="Content Analytics" description="Upload, playback and publishing overview." />
          <select
            className="h-9 rounded-lg border border-white/10 bg-[#17171d] px-3 text-xs text-white outline-none"
            onChange={(e) => setAnalyticsRange(e.target.value)}
            value={analyticsRange}
          >
            {['7 days', '30 days', '90 days'].map((r) => <option key={r} value={r}>{r}</option>)}
          </select>
        </div>
        <div className="grid gap-3 sm:grid-cols-3">
          {[
            ['Streams', analyticsData?.streams ?? '0'],
            ['New Users', analyticsData?.newUsers ?? '0'],
            ['Published titles', contentItems.filter((item) => item.published).length],
          ].map(([label, value]) => (
            <div className="rounded-xl border border-white/[0.07] bg-white/[0.03] p-4" key={label}>
              <p className="text-[10px] text-slate-500">{label}</p><p className="mt-1 text-xl font-black text-white">{value}</p>
            </div>
          ))}
        </div>
        <div className="mt-5 flex h-44 items-end gap-3 rounded-xl border border-white/[0.07] p-4">
          {bars.map((val, index) => (
            <div className="flex h-full flex-1 flex-col items-center justify-end gap-1" key={index}>
              <div
                className="w-full rounded-t bg-gradient-to-t from-red-700 to-red-400"
                style={{ height: `${Math.max(4, Math.round((val / maxBar) * 100))}%` }}
              />
              {analyticsData?.labels?.[index] && (
                <span className="text-[9px] text-slate-500">{analyticsData.labels[index]}</span>
              )}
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

  function renderPayments() {
    return (
      <>
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <SectionTitle title="Payments & Refunds" description="Verified Razorpay orders, subscriptions, refunds, reconciliation, and webhook logs." />
          <div className="flex flex-wrap items-center gap-2">
            <select
              className="h-9 rounded-lg border border-white/10 bg-[#17171d] px-3 text-xs text-white outline-none"
              onChange={(e) => {
                setPaymentStatusFilter(e.target.value)
                loadPayments(e.target.value)
              }}
              value={paymentStatusFilter}
            >
              {['All', 'CREATED', 'PENDING', 'PROCESSING', 'AUTHORIZED', 'CAPTURED', 'FAILED', 'PARTIALLY_REFUNDED', 'REFUNDED'].map((st) => (
                <option key={st} value={st}>{st}</option>
              ))}
            </select>
            <button className={buttonClass} disabled={reconcilingPayments} onClick={handleReconcilePayments} type="button">
              {reconcilingPayments ? 'Reconciling…' : 'Reconcile Pending'}
            </button>
            <button className={buttonClass} onClick={toggleWebhookLogs} type="button">
              {showWebhookLogs ? 'Hide Webhooks' : 'Webhook Logs'}
            </button>
            <button className={buttonClass} disabled={paymentsLoading} onClick={() => loadPayments()} type="button">
              {paymentsLoading ? 'Loading…' : 'Refresh'}
            </button>
          </div>
        </div>
        {paymentsNotice && (
          <div className="mb-4 rounded-xl border border-emerald-500/20 bg-emerald-500/[0.08] p-4 text-xs text-emerald-200" role="status">
            {paymentsNotice}
          </div>
        )}
        {paymentsError && (
          <div className="mb-4 rounded-xl border border-red-500/20 bg-red-500/[0.08] p-4 text-xs text-red-200" role="alert">
            {paymentsError}
          </div>
        )}
        <div className="overflow-x-auto rounded-xl border border-white/[0.07]">
          <table className="w-full min-w-[820px] text-left text-xs">
            <thead className="bg-[#17171d] text-[10px] uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-3 py-3">Tx ID</th>
                <th className="px-3 py-3">Customer</th>
                <th className="px-3 py-3">Plan / Title</th>
                <th className="px-3 py-3">Amount</th>
                <th className="px-3 py-3">Method</th>
                <th className="px-3 py-3">Status</th>
                <th className="px-3 py-3">Date</th>
                <th className="px-3 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.06]">
              {payments.map((tx) => {
                const canRefund = tx.status === 'CAPTURED' || tx.status === 'PARTIALLY_REFUNDED' || tx.status === 'Paid'
                return (
                  <tr key={tx.id}>
                    <td className="px-3 py-3">
                      <span className="font-mono text-[11px] text-white">{tx.id}</span>
                      {tx.mode && <p className="text-[10px] text-slate-500">{tx.mode}</p>}
                    </td>
                    <td className="px-3 py-3 text-slate-300">{tx.customer}</td>
                    <td className="px-3 py-3 text-slate-300">{tx.plan}</td>
                    <td className="px-3 py-3 font-semibold text-white">
                      {tx.amount}
                      {tx.refundedAmountPaise > 0 && (
                        <p className="text-[10px] text-amber-300">
                          Refunded ₹{(tx.refundedAmountPaise / 100).toFixed(tx.refundedAmountPaise % 100 ? 2 : 0)}
                        </p>
                      )}
                    </td>
                    <td className="px-3 py-3 text-slate-400">{tx.paymentMethod}</td>
                    <td className="px-3 py-3">
                      <span className={tx.status === 'CAPTURED' || tx.status === 'Paid' ? 'text-emerald-400' : tx.status === 'REFUNDED' || tx.status === 'PARTIALLY_REFUNDED' ? 'text-slate-400' : tx.status === 'FAILED' ? 'text-red-400' : 'text-amber-300'}>
                        {tx.status}
                      </span>
                    </td>
                    <td className="px-3 py-3 text-slate-400">{tx.date}</td>
                    <td className="px-3 py-3 text-right">
                      <div className="flex justify-end gap-1.5">
                        <button
                          className="rounded-lg border border-red-500/25 px-2.5 py-1.5 text-[11px] font-semibold text-red-300 transition hover:bg-red-500/10 disabled:opacity-40"
                          disabled={refundingId === tx.id || !canRefund}
                          onClick={() => handleRefundPayment(tx, false)}
                          type="button"
                        >
                          {refundingId === tx.id ? 'Refunding…' : tx.status === 'REFUNDED' ? 'Refunded' : 'Refund'}
                        </button>
                        {canRefund && (
                          <button
                            className="rounded-lg border border-amber-500/25 px-2.5 py-1.5 text-[11px] font-semibold text-amber-300 transition hover:bg-amber-500/10 disabled:opacity-40"
                            disabled={refundingId === tx.id}
                            onClick={() => handleRefundPayment(tx, true)}
                            type="button"
                          >
                            Partial
                          </button>
                        )}
                        {(tx.refundedAmountPaise > 0 || tx.status === 'REFUNDED' || tx.status === 'PARTIALLY_REFUNDED') && (
                          <button
                            className="rounded-lg border border-white/15 px-2.5 py-1.5 text-[11px] font-semibold text-slate-300 hover:bg-white/[0.05]"
                            onClick={() => loadRefundsForTx(tx.id)}
                            type="button"
                          >
                            {expandedRefundTx === tx.id ? 'Hide' : 'History'}
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                )
              })}
              {!payments.length && !paymentsLoading && (
                <tr><td className="px-3 py-10 text-center text-slate-500" colSpan="8">No payment transactions found.</td></tr>
              )}
            </tbody>
          </table>
        </div>

        {expandedRefundTx && (
          <div className="mt-4 rounded-xl border border-white/[0.08] bg-white/[0.02] p-4">
            <p className="text-xs font-bold text-white">Refund Records for {expandedRefundTx}</p>
            {(refundHistoryMap[expandedRefundTx] || []).length > 0 ? (
              <div className="mt-2 space-y-2 text-xs">
                {refundHistoryMap[expandedRefundTx].map((rf) => (
                  <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-white/[0.05] px-3 py-2" key={rf.id}>
                    <div>
                      <span className="font-mono text-white">{rf.razorpayRefundId || rf.id}</span>
                      <span className="ml-2 text-slate-400">{rf.refundType} · {rf.amountDisplay} · {rf.status}</span>
                    </div>
                    {rf.status === 'PENDING' && (
                      <button
                        className="rounded border border-amber-500/30 px-2 py-1 text-[10px] font-semibold text-amber-300"
                        onClick={() => handleVerifyRefund(rf.id, expandedRefundTx)}
                        type="button"
                      >
                        Verify Status
                      </button>
                    )}
                  </div>
                ))}
              </div>
            ) : (
              <p className="mt-2 text-xs text-slate-500">No individual refund entries found.</p>
            )}
          </div>
        )}

        {showWebhookLogs && (
          <div className="mt-5 rounded-xl border border-white/[0.08] bg-white/[0.02] p-4">
            <div className="mb-2 flex items-center justify-between">
              <p className="text-xs font-bold text-white">Recent Razorpay Webhook Events</p>
              <button className={buttonClass} onClick={toggleWebhookLogs} type="button">Close</button>
            </div>
            {webhookLogs.length > 0 ? (
              <div className="max-h-64 space-y-1.5 overflow-y-auto text-[11px]">
                {webhookLogs.map((w) => (
                  <div className="flex flex-wrap items-center justify-between gap-2 border-b border-white/[0.05] py-1.5" key={w.id}>
                    <div>
                      <span className="font-semibold text-white">{w.eventType}</span>
                      <span className="ml-2 font-mono text-slate-400">{w.eventId}</span>
                      {w.note && <p className="text-[10px] text-slate-400">{w.note}</p>}
                    </div>
                    <span className={w.status === 'PROCESSED' ? 'text-emerald-400' : w.status === 'FAILED' ? 'text-red-400' : 'text-amber-300'}>
                      {w.status}
                    </span>
                  </div>
                ))}
              </div>
            ) : (
              <p className="text-xs text-slate-500">No webhook events logged yet.</p>
            )}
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
            ['Dashboard', 'grid'],
            ['Content', 'movie'],
            ['Live TV', 'live'],
            ['Sports', 'sports'],
            ['Games', 'play'],
            ['Kids', 'kids'],
            ['Users', 'user'],
            ['Payments', 'crown'],
            ['Analytics', 'trendingUp'],
            ['Settings', 'settings'],
          ].map(([label, icon]) => (
            <button
              className={`flex shrink-0 items-center gap-2 rounded-lg px-3 py-2.5 text-xs font-semibold transition lg:w-full ${
                activeSection === label ? 'bg-red-500/15 text-red-300' : 'text-slate-500 hover:bg-white/[0.05] hover:text-white'
              }`}
              key={label}
              onClick={() => {
                setShowUpload(false)
                if (label === 'Users') refreshUsers()
                if (label === 'Payments') loadPayments()
                if (label === 'Content' || label === 'Kids') refreshContent()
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
            : activeSection === 'Live TV'
              ? <AdminLiveTvManager />
              : activeSection === 'Sports'
                ? <AdminSportsManager />
                : activeSection === 'Games'
                  ? <AdminGamesManager />
                  : activeSection === 'Kids'
                    ? renderContent(true)
                    : activeSection === 'Analytics'
                      ? renderAnalytics()
                      : activeSection === 'Users'
                        ? renderUsers()
                        : activeSection === 'Payments'
                          ? renderPayments()
                          : activeSection === 'Settings'
                            ? renderSettings()
                            : renderContent(false)}
        </section>
      </div>
    </div>
  )
}

export default AdminPanel
