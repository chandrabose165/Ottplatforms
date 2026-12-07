const AUTH_TOKEN_KEY = 'cineflick.token'
const API_BASE = import.meta.env?.VITE_API_BASE_URL || '/api'

export function getAuthToken() {
  return localStorage.getItem(AUTH_TOKEN_KEY)
}

export function setAuthToken(token) {
  if (token) {
    localStorage.setItem(AUTH_TOKEN_KEY, token)
  } else {
    localStorage.removeItem(AUTH_TOKEN_KEY)
  }
}

async function request(path, { method = 'GET', body, auth = true, headers: extraHeaders, keepalive = false } = {}) {
  const headers = { ...(extraHeaders || {}) }
  if (body !== undefined && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json'
  }
  const token = auth ? getAuthToken() : null
  if (token) {
    headers.Authorization = `Bearer ${token}`
  }

  const response = await fetch(`${API_BASE}${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
    keepalive,
  })

  if (response.status === 204) {
    return null
  }

  const text = await response.text()
  let data = null
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      data = { message: text }
    }
  }

  if (!response.ok) {
    const error = new Error(data?.message || `Request failed (${response.status})`)
    error.status = response.status
    error.errors = data?.errors || null
    throw error
  }

  return data
}

function uploadWithProgress(path, formData, onProgress, method = 'POST') {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open(method, `${API_BASE}${path}`)
    const token = getAuthToken()
    if (token) {
      xhr.setRequestHeader('Authorization', `Bearer ${token}`)
    }
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && typeof onProgress === 'function') {
        onProgress(Math.round((event.loaded / event.total) * 100))
      }
    }
    xhr.onload = () => {
      let data = null
      if (xhr.responseText) {
        try {
          data = JSON.parse(xhr.responseText)
        } catch {
          data = { message: xhr.responseText }
        }
      }
      if (xhr.status >= 200 && xhr.status < 300) {
        resolve(data)
      } else {
        const error = new Error(data?.message || `Upload failed (${xhr.status})`)
        error.status = xhr.status
        error.errors = data?.errors || null
        reject(error)
      }
    }
    xhr.onerror = () => reject(new Error('Network error while uploading file'))
    xhr.send(formData)
  })
}

async function fetchTextWithAuth(urlOrPath) {
  const token = getAuthToken()
  const headers = token ? { Authorization: `Bearer ${token}` } : {}
  const target = urlOrPath.startsWith('http') || urlOrPath.startsWith('/api')
    ? urlOrPath
    : `${API_BASE}${urlOrPath}`
  const res = await fetch(target, { headers })
  if (!res.ok) {
    throw new Error(`Request failed (${res.status})`)
  }
  return res.text()
}

export const cineflickApi = {
  getGuestPreviewUrl: (assetKey) =>
    `${API_BASE.replace(/\/$/, '')}/media-assets/${encodeURIComponent(assetKey)}/preview/guest_preview.mp4`,

  // Health & Diagnostics
  health: () => request('/health', { auth: false }),

  // Auth
  login: (payload) => request('/auth/login', { method: 'POST', body: payload, auth: false }),
  register: (payload) => request('/auth/register', { method: 'POST', body: payload, auth: false }),
  oauthLogin: (payload) => request('/auth/oauth', { method: 'POST', body: payload, auth: false }),
  forgotPassword: (payload) => request('/auth/forgot-password', { method: 'POST', body: payload, auth: false }),
  resetPassword: (payload) => request('/auth/reset-password', { method: 'POST', body: payload, auth: false }),
  logout: () => request('/auth/logout', { method: 'POST' }).catch(() => null),
  me: () => request('/auth/me'),

  // Profiles
  getProfiles: () => request('/profiles'),
  createProfile: (payload) => request('/profiles', { method: 'POST', body: payload }),
  deleteProfile: (profileId) => request(`/profiles/${encodeURIComponent(profileId)}`, { method: 'DELETE' }),

  // Catalog & Browse
  getGenres: () => request('/genres', { auth: false }),
  getByGenre: (genre, { profileId = 'Person', type = 'All', language = 'All', year } = {}) => {
    const qs = new URLSearchParams({ profileId, type, language })
    if (year !== undefined && year !== null && year !== '') qs.set('year', String(year))
    return request(`/genres/${encodeURIComponent(genre)}?${qs.toString()}`)
  },
  getFeatured: (profileId = 'Person') =>
    request(`/featured?profileId=${encodeURIComponent(profileId)}`, { auth: false }),
  getCatalog: (params = {}) => {
    const qs = new URLSearchParams()
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') {
        qs.set(key, String(value))
      }
    })
    const query = qs.toString()
    return request(`/catalog${query ? `?${query}` : ''}`)
  },
  getMovies: (params = {}) => {
    const qs = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, String(v)) })
    return request(`/movies${qs.toString() ? `?${qs}` : ''}`)
  },
  getMovieGenres: () => request('/movies/genres', { auth: false }),
  getMoviesByGenre: (genre, params = {}) => {
    const qs = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, String(v)) })
    return request(`/movies/genre/${encodeURIComponent(genre)}${qs.toString() ? `?${qs}` : ''}`)
  },
  getSeries: (params = {}) => {
    const qs = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, String(v)) })
    return request(`/series${qs.toString() ? `?${qs}` : ''}`)
  },
  getSeriesGenres: () => request('/series/genres', { auth: false }),
  getSeriesByGenre: (genre, params = {}) => {
    const qs = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, String(v)) })
    return request(`/series/genre/${encodeURIComponent(genre)}${qs.toString() ? `?${qs}` : ''}`)
  },
  getSeriesDetails: (seriesId, profileId = 'Person') =>
    request(`/series/${encodeURIComponent(seriesId)}?profileId=${encodeURIComponent(profileId)}`),
  getEpisodeStream: (episodeId, profileId = 'Person') =>
    request(`/episodes/${episodeId}/stream?profileId=${encodeURIComponent(profileId)}`),
  updateEpisodeProgress: (episodeId, payload, options = {}) =>
    request(`/episodes/${episodeId}/progress`, { method: 'PUT', body: payload, ...options }),
  updateEpisodeTracks: (episodeId, payload) =>
    request(`/episodes/${episodeId}/tracks`, { method: 'PUT', body: payload }),
  getHomeFeed: (profileId = 'Person', genre = 'All') =>
    request(`/catalog/home?profileId=${encodeURIComponent(profileId)}&genre=${encodeURIComponent(genre)}`),
  getMediaDetails: (id, profileId = 'Person') =>
    request(`/catalog/${encodeURIComponent(id)}/details?profileId=${encodeURIComponent(profileId)}`),
  getGames: (category = 'All games', q = '') =>
    request(`/games?category=${encodeURIComponent(category)}&q=${encodeURIComponent(q)}`, { auth: false }),
  getGameCategories: () =>
    request('/games/categories', { auth: false }),
  getGameById: (id) =>
    request(`/games/${encodeURIComponent(id)}`, { auth: false }),
  getGameHistory: (profileId = 'Person') =>
    request(`/games/history?profileId=${encodeURIComponent(profileId)}`),
  launchGame: (id, profileId = 'Person') =>
    request(`/games/${encodeURIComponent(id)}/launch?profileId=${encodeURIComponent(profileId)}`, { method: 'POST' }),
  getLiveChannels: (category = 'All', language = 'All', q = '') => {
    const qs = new URLSearchParams({ category, language })
    if (q) qs.set('q', q)
    return request(`/live-tv/channels?${qs.toString()}`, { auth: false })
  },
  getLiveChannel: (id) =>
    request(`/live-tv/channels/${encodeURIComponent(id)}`, { auth: false }),
  getLiveChannelStream: (id) =>
    request(`/live-tv/channels/${encodeURIComponent(id)}/stream`),
  getLivePrograms: (channelId) =>
    request(`/live-tv/programs${channelId ? `?channelId=${channelId}` : ''}`, { auth: false }),
  watchLiveChannel: (id) =>
    request(`/live-tv/channels/${encodeURIComponent(id)}/watch`, { method: 'POST' }),
  getSportsCategories: () =>
    request('/sports/categories', { auth: false }),
  getSportsTeams: (sport = 'All') =>
    request(`/sports/teams?sport=${encodeURIComponent(sport)}`, { auth: false }),
  getSportsTournaments: (sport = 'All') =>
    request(`/sports/tournaments?sport=${encodeURIComponent(sport)}`, { auth: false }),
  getSports: (sport = 'All', status = 'All', tournamentId = '') => {
    const qs = new URLSearchParams({ sport, status })
    if (tournamentId) qs.set('tournamentId', tournamentId)
    return request(`/sports/matches?${qs.toString()}`, { auth: false })
  },
  getSportsMatch: (eventId) =>
    request(`/sports/matches/${encodeURIComponent(eventId)}`, { auth: false }),
  getSportsStream: (eventId) =>
    request(`/sports/matches/${encodeURIComponent(eventId)}/stream`),
  getExternalSportsStatus: () =>
    request('/sports/external-status', { auth: false }),
  getKidsCatalog: (q = '', genre = 'All', category = 'All', ageGroup = 'All', profileId = 'Kids') => {
    const qs = new URLSearchParams({ q, genre, category, ageGroup, profileId })
    return request(`/kids/content?${qs.toString()}`)
  },
  getKidsProfiles: () => request('/kids/profiles'),

  // Favorites
  getFavorites: () => request('/favorites'),
  toggleFavorite: (mediaId) => request(`/favorites/${encodeURIComponent(mediaId)}/toggle`, { method: 'PUT' }),

  // Movies & Multi-Audio Streaming
  getMovieAudioTracks: (movieId, profileId = 'Person') =>
    request(`/movies/${encodeURIComponent(movieId)}/audio-tracks?profileId=${encodeURIComponent(profileId)}`),
  getMovieSubtitles: (movieId, profileId = 'Person') =>
    request(`/movies/${encodeURIComponent(movieId)}/subtitles?profileId=${encodeURIComponent(profileId)}`),
  getMovieStream: (movieId, { profileId = 'Person', quality, audio, subs } = {}) => {
    const qs = new URLSearchParams({ profileId })
    if (quality) qs.set('quality', quality)
    if (audio) qs.set('audio', audio)
    if (subs) qs.set('subs', subs)
    return request(`/movies/${encodeURIComponent(movieId)}/stream?${qs.toString()}`)
  },

  // Playback & Watch Counts
  getWatchCounts: () => request('/watch-counts'),
  startPlayback: (payload) => request('/playback/start', { method: 'POST', body: payload }),
  updatePlaybackProgress: (mediaId, payload, options = {}) =>
    request(`/playback/${encodeURIComponent(mediaId)}/progress`, { method: 'PUT', body: payload, ...options }),
  getPlaybackStream: (mediaId, { profileId = 'Person', quality, audio, subs } = {}) => {
    const qs = new URLSearchParams({ profileId })
    if (quality) qs.set('quality', quality)
    if (audio) qs.set('audio', audio)
    if (subs) qs.set('subs', subs)
    return request(`/playback/${encodeURIComponent(mediaId)}/stream?${qs.toString()}`)
  },
  updatePlaybackTracks: (mediaId, payload) =>
    request(`/playback/${encodeURIComponent(mediaId)}/tracks`, { method: 'PUT', body: payload }),
  getSubtitleVttText: (subtitleUrl) => fetchTextWithAuth(subtitleUrl),

  // Ratings
  getUserRatings: () => request('/ratings'),
  getRating: (mediaId) => request(`/ratings/${encodeURIComponent(mediaId)}`),
  rateMedia: (mediaId, rating) =>
    request(`/ratings/${encodeURIComponent(mediaId)}`, { method: 'PUT', body: { rating } }),

  // Subscriptions, Plans & Razorpay Payments
  getPlans: () => request('/plans', { auth: false }),
  getCurrentSubscription: () => request('/subscriptions/current'),
  getSubscriptionManagement: () => request('/subscriptions/manage'),
  cancelSubscription: (cancelAtPeriodEnd = true) =>
    request('/subscriptions/cancel', { method: 'POST', body: { cancelAtPeriodEnd } }),
  changeSubscriptionPlan: (payload, idempotencyKey) =>
    request('/subscriptions/change-plan', {
      method: 'POST',
      body: payload,
      headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    }),
  getPaymentConfig: () => request('/payments/config', { auth: false }),
  createPaymentOrder: (payload, idempotencyKey) =>
    request('/payments/orders', {
      method: 'POST',
      body: payload,
      headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    }),
  createSubscriptionCheckout: (payload, idempotencyKey) =>
    request('/payments/subscriptions', {
      method: 'POST',
      body: payload,
      headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    }),
  verifyPayment: (payload) =>
    request('/payments/verify', { method: 'POST', body: payload }),
  markPaymentFailed: (payload) =>
    request('/payments/fail', { method: 'POST', body: payload }),
  getPaymentStatus: (transactionId) =>
    request(`/payments/${encodeURIComponent(transactionId)}/status`),
  getTransactionRefunds: (transactionId) =>
    request(`/payments/${encodeURIComponent(transactionId)}/refunds`),
  getPaymentHistory: () => request('/payments/history'),
  getUserPurchases: () => request('/payments/purchases'),
  checkMediaEntitlement: (mediaId) =>
    request(`/payments/entitlements/${encodeURIComponent(mediaId)}`),

  // Viewing Preferences
  getPreferences: () => request('/settings/preferences'),
  updatePreferences: (payload) =>
    request('/settings/preferences', { method: 'PUT', body: payload }),
  getPlaybackPreferences: () => request('/users/me/playback-preferences'),
  updatePlaybackPreferences: (payload) =>
    request('/users/me/playback-preferences', { method: 'PUT', body: payload }),

  // Notifications
  getNotifications: () => request('/notifications'),
  markNotificationRead: (id) => request(`/notifications/${id}/read`, { method: 'PATCH' }),
  markAllNotificationsRead: () => request('/notifications/read-all', { method: 'POST' }),

  // Watch History
  getHistory: (profileId = 'Person') =>
    request(`/history?profileId=${encodeURIComponent(profileId)}`),
  removeHistoryItem: (mediaId, profileId = 'Person') =>
    request(`/history/${encodeURIComponent(mediaId)}?profileId=${encodeURIComponent(profileId)}`, { method: 'DELETE' }),
  clearHistory: (profileId = 'Person') =>
    request(`/history?profileId=${encodeURIComponent(profileId)}`, { method: 'DELETE' }),

  // Downloads
  getDownloads: () => request('/downloads'),
  addDownload: (mediaId, quality = '1080p') =>
    request(`/downloads/${encodeURIComponent(mediaId)}`, { method: 'POST', body: { quality } }),
  removeDownload: (mediaId) =>
    request(`/downloads/${encodeURIComponent(mediaId)}`, { method: 'DELETE' }),

  // Parental Controls
  getParentalControls: () => request('/parental-controls'),
  updateParentalControls: (payload) =>
    request('/parental-controls', { method: 'PUT', body: payload }),
  verifyParentalPin: (pin) =>
    request('/parental-controls/verify-pin', { method: 'POST', body: { pin } }),

  // Support & Footer Pages
  getSupportPages: () => request('/support/pages', { auth: false }),
  getSupportPage: (slug) => request(`/support/pages/${encodeURIComponent(slug)}`, { auth: false }),
  getFaq: () => request('/support/faq', { auth: false }),
  getSupportTickets: () => request('/support/tickets'),
  submitSupportTicket: (payload) => request('/support/tickets', { method: 'POST', body: payload }),
  submitPublicContact: (payload) => request('/support/contact', { method: 'POST', body: payload, auth: false }),

  // Admin
  getAdminDashboard: () => request('/admin/dashboard'),
  getAdminContent: (q = '') =>
    request(`/admin/content${q ? `?q=${encodeURIComponent(q)}` : ''}`),
  createAdminContent: (payload) =>
    request('/admin/content', { method: 'POST', body: payload }),
  uploadAdminContent: (formData, onProgress) =>
    uploadWithProgress('/admin/content/upload', formData, onProgress),
  getAdminMediaAssets: (id) =>
    request(`/admin/content/${encodeURIComponent(id)}/media`),
  updateAdminContent: (id, payload) =>
    request(`/admin/content/${encodeURIComponent(id)}`, { method: 'PUT', body: payload }),
  uploadAdminContentVideo: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/video`, formData, onProgress),
  uploadAdminContentPoster: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/poster`, formData, onProgress),
  uploadAdminContentBackdrop: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/backdrop`, formData, onProgress),
  uploadAdminContentThumbnail: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/thumbnail`, formData, onProgress),
  uploadAdminContentTrailer: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/trailer`, formData, onProgress),
  // Admin Series / Seasons / Episodes
  getAdminSeasons: (seriesId) =>
    request(`/admin/series/${encodeURIComponent(seriesId)}/seasons`),
  createAdminSeason: (seriesId, payload) =>
    request(`/admin/series/${encodeURIComponent(seriesId)}/seasons`, { method: 'POST', body: payload }),
  updateAdminSeason: (seasonId, payload) =>
    request(`/admin/seasons/${seasonId}`, { method: 'PUT', body: payload }),
  deleteAdminSeason: (seasonId) =>
    request(`/admin/seasons/${seasonId}`, { method: 'DELETE' }),
  getAdminEpisodes: (seasonId) =>
    request(`/admin/seasons/${seasonId}/episodes`),
  getAdminEpisode: (episodeId) =>
    request(`/admin/episodes/${episodeId}`),
  createAdminEpisode: (seasonId, formData, onProgress) =>
    uploadWithProgress(`/admin/seasons/${seasonId}/episodes`, formData, onProgress),
  updateAdminEpisode: (episodeId, payload) =>
    request(`/admin/episodes/${episodeId}`, { method: 'PUT', body: payload }),
  toggleAdminEpisodePublish: (episodeId) =>
    request(`/admin/episodes/${episodeId}/publish`, { method: 'PATCH' }),
  deleteAdminEpisode: (episodeId) =>
    request(`/admin/episodes/${episodeId}`, { method: 'DELETE' }),
  addAdminEpisodeAudio: (episodeId, formData, onProgress) =>
    uploadWithProgress(`/admin/episodes/${episodeId}/audio`, formData, onProgress),
  removeAdminEpisodeAudio: (episodeId, trackId) =>
    request(`/admin/episodes/${episodeId}/audio/${trackId}`, { method: 'DELETE' }),
  addAdminEpisodeSubtitle: (episodeId, formData, onProgress) =>
    uploadWithProgress(`/admin/episodes/${episodeId}/subtitles`, formData, onProgress),
  removeAdminEpisodeSubtitle: (episodeId, subId) =>
    request(`/admin/episodes/${episodeId}/subtitles/${subId}`, { method: 'DELETE' }),
  // Admin Live TV
  getAdminLiveChannels: () => request('/admin/live-tv/channels'),
  createAdminLiveChannel: (payload) =>
    request('/admin/live-tv/channels', { method: 'POST', body: payload }),
  updateAdminLiveChannel: (id, payload) =>
    request(`/admin/live-tv/channels/${id}`, { method: 'PUT', body: payload }),
  deleteAdminLiveChannel: (id) =>
    request(`/admin/live-tv/channels/${id}`, { method: 'DELETE' }),
  uploadAdminChannelLogo: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/live-tv/channels/${id}/logo`, formData, onProgress),
  createAdminLiveProgram: (channelId, payload) =>
    request(`/admin/live-tv/channels/${channelId}/programs`, { method: 'POST', body: payload }),
  updateAdminLiveProgram: (programId, payload) =>
    request(`/admin/live-tv/programs/${programId}`, { method: 'PUT', body: payload }),
  deleteAdminLiveProgram: (programId) =>
    request(`/admin/live-tv/programs/${programId}`, { method: 'DELETE' }),
  // Admin Sports
  getAdminSportsMatches: () => request('/admin/sports/matches'),
  createAdminTournament: (payload) =>
    request('/admin/sports/tournaments', { method: 'POST', body: payload }),
  deleteAdminTournament: (id) =>
    request(`/admin/sports/tournaments/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  createAdminTeam: (payload) =>
    request('/admin/sports/teams', { method: 'POST', body: payload }),
  deleteAdminTeam: (id) =>
    request(`/admin/sports/teams/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  createAdminSportsMatch: (payload) =>
    request('/admin/sports/matches', { method: 'POST', body: payload }),
  updateAdminSportsMatch: (id, payload) =>
    request(`/admin/sports/matches/${encodeURIComponent(id)}`, { method: 'PUT', body: payload }),
  deleteAdminSportsMatch: (id) =>
    request(`/admin/sports/matches/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  uploadAdminSportsHighlight: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/sports/matches/${encodeURIComponent(id)}/highlight`, formData, onProgress),
  syncExternalSports: () =>
    request('/admin/sports/sync', { method: 'POST' }),
  // Admin Games
  getAdminGames: () => request('/admin/games'),
  createAdminGame: (payload) =>
    request('/admin/games', { method: 'POST', body: payload }),
  updateAdminGame: (id, payload) =>
    request(`/admin/games/${encodeURIComponent(id)}`, { method: 'PUT', body: payload }),
  uploadAdminGameThumbnail: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/games/${encodeURIComponent(id)}/thumbnail`, formData, onProgress),
  deleteAdminGame: (id) =>
    request(`/admin/games/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  retryAdminProcessing: (id) =>
    request(`/admin/content/${encodeURIComponent(id)}/retry`, { method: 'POST' }),
  getAdminMovieAudioTracks: (movieId) =>
    request(`/admin/movies/${encodeURIComponent(movieId)}/audio-tracks`),
  getAdminMovieAudioStatus: (movieId) =>
    request(`/admin/movies/${encodeURIComponent(movieId)}/audio-tracks/status`),
  uploadAdminMovieAudioTrack: (movieId, formData, onProgress) =>
    uploadWithProgress(`/admin/movies/${encodeURIComponent(movieId)}/audio-tracks`, formData, onProgress),
  replaceAdminMovieAudioTrack: (movieId, trackId, formData, onProgress) =>
    uploadWithProgress(`/admin/movies/${encodeURIComponent(movieId)}/audio-tracks/${trackId}`, formData, onProgress, 'PUT'),
  deleteAdminMovieAudioTrack: (movieId, trackId) =>
    request(`/admin/movies/${encodeURIComponent(movieId)}/audio-tracks/${trackId}`, { method: 'DELETE' }),
  retryAdminMovieAudioTrack: (movieId, trackId) =>
    request(`/admin/movies/${encodeURIComponent(movieId)}/audio-tracks/${trackId}/retry`, { method: 'POST' }),
  addAdminAudioTrack: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/audio`, formData, onProgress),
  setAdminDefaultAudio: (id, trackId) =>
    request(`/admin/content/${encodeURIComponent(id)}/audio/${trackId}/default`, { method: 'PATCH' }),
  removeAdminAudioTrack: (id, trackId) =>
    request(`/admin/content/${encodeURIComponent(id)}/audio/${trackId}`, { method: 'DELETE' }),
  retryAdminContentAudioTrack: (id, trackId) =>
    request(`/admin/content/${encodeURIComponent(id)}/audio/${trackId}/retry`, { method: 'POST' }),
  addAdminSubtitleTrack: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/subtitles`, formData, onProgress),
  setAdminDefaultSubtitle: (id, subId) =>
    request(`/admin/content/${encodeURIComponent(id)}/subtitles/${subId}/default`, { method: 'PATCH' }),
  removeAdminSubtitleTrack: (id, subId) =>
    request(`/admin/content/${encodeURIComponent(id)}/subtitles/${subId}`, { method: 'DELETE' }),
  toggleAdminContentPublish: (id) =>
    request(`/admin/content/${encodeURIComponent(id)}/publish`, { method: 'PATCH' }),
  deleteAdminContent: (id) =>
    request(`/admin/content/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  getAdminUsers: (q = '') =>
    request(`/admin/users${q ? `?q=${encodeURIComponent(q)}` : ''}`),
  toggleAdminUserStatus: (id) =>
    request(`/admin/users/${id}/status`, { method: 'PATCH' }),
  deleteAdminUser: (id) =>
    request(`/admin/users/${id}`, { method: 'DELETE' }),
  getAdminAnalytics: (range = '30 days') =>
    request(`/admin/analytics?range=${encodeURIComponent(range)}`),
  getAdminPayments: (status = 'All') =>
    request(`/admin/payments?status=${encodeURIComponent(status)}`),
  refundAdminPayment: (id) =>
    request(`/admin/payments/${encodeURIComponent(id)}/refund`, { method: 'PATCH' }),
  issueAdminRefund: (id, payload = {}, idempotencyKey) =>
    request(`/admin/payments/${encodeURIComponent(id)}/refund`, {
      method: 'POST',
      body: payload,
      headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    }),
  getAdminPaymentRefunds: (id) =>
    request(`/admin/payments/${encodeURIComponent(id)}/refunds`),
  verifyAdminRefund: (refundId) =>
    request(`/admin/payments/refunds/${encodeURIComponent(refundId)}/verify`, { method: 'POST' }),
  reconcileAdminPayments: () =>
    request('/admin/payments/reconcile', { method: 'POST' }),
  getAdminWebhookLogs: () =>
    request('/admin/payments/webhooks'),
  getAdminSettings: () => request('/admin/settings'),
  updateAdminSettings: (payload) =>
    request('/admin/settings', { method: 'PUT', body: payload }),
}
