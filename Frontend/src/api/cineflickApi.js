const AUTH_TOKEN_KEY = 'cineflick.token'
const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api'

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

async function request(path, { method = 'GET', body, auth = true } = {}) {
  const headers = {}
  if (body !== undefined) {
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

function uploadWithProgress(path, formData, onProgress) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', `${API_BASE}${path}`)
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
  getFeatured: () => request('/featured', { auth: false }),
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
  getHomeFeed: (profileId = 'Person', genre = 'All') =>
    request(`/catalog/home?profileId=${encodeURIComponent(profileId)}&genre=${encodeURIComponent(genre)}`),
  getMediaDetails: (id, profileId = 'Person') =>
    request(`/catalog/${encodeURIComponent(id)}/details?profileId=${encodeURIComponent(profileId)}`),
  getGames: (category = 'All games', q = '') =>
    request(`/games?category=${encodeURIComponent(category)}&q=${encodeURIComponent(q)}`, { auth: false }),
  launchGame: (id) =>
    request(`/games/${encodeURIComponent(id)}/launch`, { method: 'POST', auth: false }),
  getLiveChannels: (category = 'All') =>
    request(`/live-tv?category=${encodeURIComponent(category)}`, { auth: false }),
  watchLiveChannel: (id) =>
    request(`/live-tv/${encodeURIComponent(id)}/watch`, { method: 'POST', auth: false }),
  getSports: (sport = 'All', status = 'All') =>
    request(`/sports?sport=${encodeURIComponent(sport)}&status=${encodeURIComponent(status)}`, { auth: false }),
  getKidsCatalog: (q = '', genre = 'All') =>
    request(`/kids?q=${encodeURIComponent(q)}&genre=${encodeURIComponent(genre)}`, { auth: false }),

  // Favorites
  getFavorites: () => request('/favorites'),
  toggleFavorite: (mediaId) => request(`/favorites/${encodeURIComponent(mediaId)}/toggle`, { method: 'PUT' }),

  // Playback & Watch Counts
  getWatchCounts: () => request('/watch-counts'),
  startPlayback: (payload) => request('/playback/start', { method: 'POST', body: payload }),
  updatePlaybackProgress: (mediaId, payload) =>
    request(`/playback/${encodeURIComponent(mediaId)}/progress`, { method: 'PUT', body: payload }),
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

  // Subscriptions & Plans
  getPlans: () => request('/plans', { auth: false }),
  getCurrentSubscription: () => request('/subscriptions/current'),
  activateSubscription: (payload) =>
    request('/subscriptions/activate', { method: 'POST', body: payload }),

  // Viewing Preferences
  getPreferences: () => request('/settings/preferences'),
  updatePreferences: (payload) =>
    request('/settings/preferences', { method: 'PUT', body: payload }),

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
  retryAdminProcessing: (id) =>
    request(`/admin/content/${encodeURIComponent(id)}/retry`, { method: 'POST' }),
  addAdminAudioTrack: (id, formData, onProgress) =>
    uploadWithProgress(`/admin/content/${encodeURIComponent(id)}/audio`, formData, onProgress),
  setAdminDefaultAudio: (id, trackId) =>
    request(`/admin/content/${encodeURIComponent(id)}/audio/${trackId}/default`, { method: 'PATCH' }),
  removeAdminAudioTrack: (id, trackId) =>
    request(`/admin/content/${encodeURIComponent(id)}/audio/${trackId}`, { method: 'DELETE' }),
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
  getAdminSettings: () => request('/admin/settings'),
  updateAdminSettings: (payload) =>
    request('/admin/settings', { method: 'PUT', body: payload }),
}
