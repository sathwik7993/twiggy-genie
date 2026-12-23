import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'

export function isFinished(order) {
  return order?.status === 'DELIVERED' || order?.status === 'CANCELLED'
}

export function useOrders() {
  const [orders, setOrders] = useState([])
  const [trackedId, setTrackedId] = useState(null)

  const refresh = useCallback(
    () =>
      api('/api/orders')
        .then((list) => {
          setOrders(list)
          return list
        })
        .catch(() => []),
    [],
  )

  // after a reload, go straight back to an order that is still on its way
  useEffect(() => {
    refresh().then((list) => {
      const active = list.find((order) => !isFinished(order))
      if (active) setTrackedId((current) => current ?? active.order_id)
    })
  }, [refresh])

  const track = useCallback(
    (orderId) => {
      setTrackedId(orderId)
      refresh()
    },
    [refresh],
  )

  return { orders, trackedId, track, refresh }
}
