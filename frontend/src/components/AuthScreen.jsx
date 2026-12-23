import { useState } from 'react'
import { api } from '../api'
import { EMPTY_PROFILE, errorText, toRequest } from '../lib/profile'
import ProfileFields from './ProfileFields'

export default function AuthScreen({ notice, onSession }) {
  const [mode, setMode] = useState('login')
  const [account, setAccount] = useState({ name: '', email: '', password: '' })
  const [profile, setProfile] = useState(EMPTY_PROFILE)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const signingUp = mode === 'signup'

  const setField = (field) => (e) => setAccount({ ...account, [field]: e.target.value })

  function switchMode(next) {
    setMode(next)
    setError('')
  }

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const body = signingUp
        ? { ...account, ...toRequest(profile) }
        : { email: account.email, password: account.password }
      onSession(await api(`/api/auth/${mode}`, { method: 'POST', body }))
    } catch (err) {
      setError(errorText(err))
      setBusy(false)
    }
  }

  return (
    <main className="auth">
      <h1 className="logo">
        Twiggy <span>Genie</span>
      </h1>
      <p className="tagline">Tell us what you feel like eating. We handle the rest.</p>

      <div className="card">
        <div className="tabs">
          <button type="button" aria-pressed={!signingUp} onClick={() => switchMode('login')}>
            Log in
          </button>
          <button type="button" aria-pressed={signingUp} onClick={() => switchMode('signup')}>
            Sign up
          </button>
        </div>
        {notice && <p className="notice" role="status">{notice}</p>}

        <form onSubmit={submit}>
          {signingUp && (
            <label className="field">
              Name
              <input required maxLength="100" autoComplete="name" value={account.name} onChange={setField('name')} />
            </label>
          )}
          <label className="field">
            Email
            <input type="email" required autoComplete="email" value={account.email} onChange={setField('email')} />
          </label>
          <label className="field">
            Password
            <input
              type="password"
              required
              minLength={signingUp ? 8 : undefined}
              maxLength="72"
              autoComplete={signingUp ? 'new-password' : 'current-password'}
              value={account.password}
              onChange={setField('password')}
            />
          </label>
          {signingUp && <ProfileFields value={profile} onChange={setProfile} />}

          {error && <p className="error" role="alert">{error}</p>}
          <button type="submit" className="primary wide" disabled={busy}>
            {busy ? 'Please wait…' : signingUp ? 'Create account' : 'Log in'}
          </button>
        </form>
      </div>
    </main>
  )
}
