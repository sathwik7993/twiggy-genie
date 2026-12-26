const TOKEN_KEY = 'twiggy.token'
const USER_KEY = 'twiggy.user'

let onUnauthorized = () => {}

export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler
}

// localStorage survives reloads, but any XSS could read the token; an httpOnly cookie would not allow that
export function saveSession({ token, user }) {
  localStorage.setItem(TOKEN_KEY, token)
  saveUser(user)
}

export function saveUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function loadUser() {
  if (!localStorage.getItem(TOKEN_KEY)) return null
  try {
    return JSON.parse(localStorage.getItem(USER_KEY))
  } catch {
    return null
  }
}

export class ApiError extends Error {
  constructor(status, code, message, details) {
    super(message)
    this.status = status
    this.code = code
    this.details = details
  }
}

// returns the raw Response, so streaming endpoints can read the body themselves
export async function apiFetch(path, { method = 'GET', body, signal, token = localStorage.getItem(TOKEN_KEY) } = {}) {
  const headers = {}
  if (body) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(path, { method, headers, signal, body: body && JSON.stringify(body) })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(0, 'NETWORK', "Can't reach the server. Check your connection and try again.")
  }
  if (response.ok) return response

  // a late 401 from an old session must not log out a newer one
  if (response.status === 401 && token && token === localStorage.getItem(TOKEN_KEY)) {
    onUnauthorized()
  }
  const payload = await response.json().catch(() => null)
  throw new ApiError(
    response.status,
    payload?.error?.code ?? 'HTTP_ERROR',
    payload?.error?.message ?? `Request failed (${response.status})`,
    payload?.error?.details,
  )
}

export async function api(path, options) {
  const response = await apiFetch(path, options)
  return response.status === 204 ? null : response.json()
}

export async function demoSession(diet) {
  const body = { diet, city: 'Bengaluru', allergens: diet === 'veg' ? ['peanut'] : [], budget: 500 }
  const { token } = await api('/api/eval/token', { method: 'POST', body })
  return { token, user: await api('/api/me', { token }) }
}
