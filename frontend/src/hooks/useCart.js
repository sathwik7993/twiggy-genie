import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'

export function useCart() {
  const [cart, setCart] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const show = useCallback((next) => {
    setCart(next)
    setError('')
  }, [])

  const refresh = useCallback(
    () => api('/api/cart').then(show).catch((err) => setError(err.message)),
    [show],
  )

  useEffect(() => {
    refresh()
  }, [refresh])

  async function change(path, options) {
    setBusy(true)
    try {
      show(await api(path, options)) // both calls answer with the updated cart
    } catch (err) {
      await refresh() // show what the server really has, then say what went wrong
      setError(err.message)
    }
    setBusy(false)
  }

  return {
    cart,
    error,
    busy,
    show,
    refresh,
    setQuantity: (dishId, quantity) =>
      change(`/api/cart/items/${encodeURIComponent(dishId)}`, { method: 'PATCH', body: { quantity } }),
    clear: () => change('/api/cart', { method: 'DELETE' }),
  }
}
