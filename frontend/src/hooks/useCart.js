import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../api'

export function useCart() {
  const [cart, setCart] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const version = useRef(0)

  const show = useCallback((next) => {
    version.current++
    setCart(next)
    setError('')
  }, [])

  const refresh = useCallback(() => {
    const request = ++version.current
    return api('/api/cart')
      .then((next) => { if (request === version.current) show(next) })
      .catch((err) => { if (request === version.current) setError(err.message) })
  }, [show])

  useEffect(() => {
    refresh()
  }, [refresh])

  async function change(path, options) {
    setBusy(true)
    try {
      show(await api(path, options))
      return true
    } catch (err) {
      await refresh() // show what the server really has, then say what went wrong
      setError(err.message)
      return false
    } finally {
      setBusy(false)
    }
  }

  return {
    cart,
    error,
    busy,
    show,
    refresh,
    add: (dishId, replace) =>
      change('/api/cart/items', { method: 'POST', body: { dish_id: dishId, replace_cart: replace } }),
    setQuantity: (dishId, quantity) =>
      change(`/api/cart/items/${encodeURIComponent(dishId)}`, { method: 'PATCH', body: { quantity } }),
    clear: () => change('/api/cart', { method: 'DELETE' }),
  }
}
