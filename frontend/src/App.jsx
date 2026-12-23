import { useCallback, useEffect, useState } from 'react'
import { api, clearSession, loadUser, saveSession, saveUser, setUnauthorizedHandler } from './api'
import AuthScreen from './components/AuthScreen'
import MainScreen from './components/MainScreen'

export default function App() {
  const [user, setUser] = useState(loadUser)
  const [notice, setNotice] = useState('')

  const endSession = useCallback((message = '') => {
    clearSession()
    setUser(null)
    setNotice(message)
  }, [])

  useEffect(() => {
    setUnauthorizedHandler(() => endSession('Your session expired. Please log in again.'))
  }, [endSession])

  const updateUser = useCallback((next) => {
    saveUser(next)
    setUser(next)
  }, [])

  // the stored user can be stale, and this also catches an expired token on reload
  useEffect(() => {
    if (loadUser()) api('/api/me').then(updateUser).catch(() => {})
  }, [updateUser])

  function startSession(session) {
    saveSession(session)
    setNotice('')
    setUser(session.user)
  }

  async function logout() {
    // log out locally even if the server call fails
    await api('/api/auth/logout', { method: 'POST' }).catch(() => {})
    endSession()
  }

  if (!user) return <AuthScreen notice={notice} onSession={startSession} />
  return <MainScreen key={user.id} user={user} onUserChange={updateUser} onLogout={logout} />
}
