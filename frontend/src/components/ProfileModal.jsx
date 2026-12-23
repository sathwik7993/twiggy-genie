import { useEffect, useRef, useState } from 'react'
import { api } from '../api'
import { errorText, toForm, toRequest } from '../lib/profile'
import ProfileFields from './ProfileFields'

// a native dialog gives us the focus trap, Escape to close and focus return for free
export default function ProfileModal({ user, onSaved, onClose }) {
  const dialogRef = useRef(null)
  const [profile, setProfile] = useState(() => toForm(user))
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog.open) dialog.showModal()
  }, [])

  async function save(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      onSaved(await api('/api/me', { method: 'PUT', body: toRequest(profile) }))
      dialogRef.current?.close()
    } catch (err) {
      setError(errorText(err))
      setBusy(false)
    }
  }

  return (
    <dialog ref={dialogRef} className="modal" aria-labelledby="profile-title" onClose={onClose}>
      <h2 id="profile-title">Your food profile</h2>
      <form onSubmit={save}>
        <ProfileFields value={profile} onChange={setProfile} />
        {error && <p className="error" role="alert">{error}</p>}
        <div className="actions">
          <button type="button" onClick={() => dialogRef.current.close()}>
            Cancel
          </button>
          <button type="submit" className="primary" disabled={busy}>
            {busy ? 'Saving…' : 'Save'}
          </button>
        </div>
      </form>
    </dialog>
  )
}
