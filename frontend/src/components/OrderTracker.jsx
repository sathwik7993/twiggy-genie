import { useEffect, useState } from 'react'
import { api } from '../api'
import { isFinished } from '../hooks/useOrders'
import { useOrderStream } from '../hooks/useOrderStream'
import { clockTime, countdown, rupees, statusLabel } from '../lib/format'

function Countdown({ until }) {
  const [now, setNow] = useState(Date.now)

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [])

  const left = new Date(until) - now
  if (left <= 0) return <p className="eta">Arriving any moment now</p>
  return (
    <p className="eta">
      Arriving in <strong>{countdown(left)}</strong>
    </p>
  )
}

function Timeline({ steps }) {
  const current = steps.findLast((step) => step.reached)
  return (
    <ol className="timeline">
      {steps.map((step) => (
        <li
          key={step.status}
          className={step.reached ? 'reached' : undefined}
          aria-current={step === current ? 'step' : undefined}
        >
          <span>{statusLabel(step.status)}</span>
          <time dateTime={step.at}>{clockTime(step.at)}</time>
        </li>
      ))}
    </ol>
  )
}

export default function OrderTracker({ orderId, onStatusChange }) {
  const { order, error, setOrder } = useOrderStream(orderId)
  const [cancelError, setCancelError] = useState('')
  const [busy, setBusy] = useState(false)

  // keeps the status shown in the recent orders list up to date
  useEffect(() => {
    if (order?.status) onStatusChange()
  }, [order?.status, onStatusChange])

  async function cancel() {
    if (!window.confirm('Cancel this order?')) return
    setBusy(true)
    setCancelError('')
    try {
      setOrder(await api(`/api/orders/${encodeURIComponent(orderId)}/cancel`, { method: 'POST' }))
    } catch (err) {
      setCancelError(err.message)
    }
    setBusy(false)
  }

  if (!order) return <p className={error ? 'error' : 'muted'}>{error || 'Loading order…'}</p>

  const cancelled = order.status === 'CANCELLED'

  return (
    <div className="tracker">
      <p className="item-name">{order.restaurant_name}</p>
      <p className="muted">
        {order.order_id} · {rupees(order.total)}
      </p>
      <p className={`status ${cancelled ? 'status-cancelled' : ''}`} aria-live="polite">
        {statusLabel(order.status)}
      </p>
      {cancelled ? (
        order.cancel_reason && <p className="muted">{order.cancel_reason}</p>
      ) : (
        <>
          {!isFinished(order) && <Countdown until={order.estimated_delivery_at} />}
          <Timeline steps={order.timeline} />
        </>
      )}
      {(cancelError || error) && <p className="error" role="alert">{cancelError || error}</p>}
      {order.cancellable && (
        <button type="button" disabled={busy} onClick={cancel}>
          Cancel order
        </button>
      )}
    </div>
  )
}
