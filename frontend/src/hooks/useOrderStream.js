import { useEffect, useState } from 'react'
import { api, apiFetch } from '../api'
import { readSse } from '../lib/sse'
import { isFinished } from './useOrders'

const POLL_MS = 10_000

// Live order status over SSE. If the stream breaks we fall back to polling.
export function useOrderStream(orderId) {
  const [order, setOrder] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    const { signal } = controller
    const url = `/api/orders/${encodeURIComponent(orderId)}`
    let latest = null

    function show(next) {
      latest = next
      setOrder(next)
      setError('')
    }

    async function load() {
      try {
        show(await api(url, { signal }))
      } catch (err) {
        if (!signal.aborted) setError(err.message)
      }
    }

    async function follow() {
      await load()
      if (isFinished(latest) || signal.aborted) return
      try {
        const response = await apiFetch(`${url}/stream`, { signal })
        await readSse(response, (event, data) => {
          if (event === 'status') show(data)
        })
      } catch {
        // polling below takes over
      }
      while (!isFinished(latest) && !signal.aborted) {
        await new Promise((resolve) => setTimeout(resolve, POLL_MS))
        if (!signal.aborted) await load()
      }
    }

    follow()
    return () => controller.abort()
  }, [orderId])

  return { order, error, setOrder }
}
