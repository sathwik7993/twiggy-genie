import { useEffect, useRef, useState } from 'react'
import { api } from '../api'
import { rupees } from '../lib/format'
import PreviewCard from './PreviewCard'

export default function Checkout({ onClose, onPlaced, onFailure }) {
  const dialog = useRef(null)
  const [preview, setPreview] = useState(null)
  const [second, setSecond] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    dialog.current.showModal()
    const controller = new AbortController()
    const { signal } = controller
    api('/api/orders/preview', { method: 'POST', signal })
      .then(setPreview)
      .catch((err) => { if (!signal.aborted) setError(err.message) })
    return () => controller.abort()
  }, [])

  async function confirm() {
    if (preview.requires_high_value_confirmation && !second) {
      setSecond(true)
      return
    }
    setBusy(true)
    try {
      const body = { confirmation_id: preview.confirmation_id, confirm_high_value: second }
      const order = await api('/api/orders', { method: 'POST', body })
      onPlaced(order)
      onClose()
    } catch (err) {
      setError(err.message)
      setBusy(false)
      onFailure()
    }
  }

  return (
    <dialog ref={dialog} className="modal checkout" aria-label="Review your order"
      onCancel={(e) => { if (busy) e.preventDefault() }} onClose={onClose}>
      {error ? <p className="error" role="alert">{error}</p>
        : preview ? <PreviewCard preview={preview} second={second} />
        : <p role="status">Checking your cart…</p>}
      <div className="actions">
        <button type="button" disabled={busy} onClick={onClose}>Back to cart</button>
        {preview && !error && (second ? (
          <button key="second" type="button" className="primary" disabled={busy} onClick={confirm}>
            {busy ? 'Placing…' : `Confirm ${rupees(preview.total)} and place order`}
          </button>
        ) : (
          <button key="first" type="button" className="primary" disabled={busy} onClick={confirm}>
            {busy ? 'Placing…' : preview.requires_high_value_confirmation ? 'Continue' : `Place order · ${rupees(preview.total)}`}
          </button>
        ))}
      </div>
    </dialog>
  )
}
