import { useEffect, useState } from 'react'
import { api } from '../api'
import { rupees } from '../lib/format'

function DishRow({ dish, quantity, busy, onAdd }) {
  return (
    <li className="dish">
      <div>
        <strong><span className={`food-mark ${dish.veg_type}`} title={dish.veg_type} /> {dish.name}</strong>
        <p className="muted">
          {rupees(dish.price)} · {dish.eta_minutes} min · Spice {dish.spice_level}/5
          {dish.allergens.length > 0 && ' · ' + dish.allergens.join(', ').replaceAll('_', ' ')}
        </p>
      </div>
      <button type="button" className="add" disabled={busy || quantity >= 25}
        aria-label={`Add ${dish.name}, ${quantity} in cart`} onClick={onAdd}>
        {quantity ? `${quantity} +` : '+ Add'}
      </button>
    </li>
  )
}

export default function BrowsePanel({ user, cart, busy, add, error }) {
  const [query, setQuery] = useState('')
  const [sort, setSort] = useState('rating')
  const [quick, setQuick] = useState(false)
  const [budget, setBudget] = useState(false)
  const [response, setResponse] = useState(null)
  const [notice, setNotice] = useState('')
  const [retry, setRetry] = useState(0)
  const params = new URLSearchParams({ query: query.trim(), sort_by: sort, limit: 20 })
  if (quick) params.set('max_eta_minutes', 30)
  if (budget) params.set('max_price', user.default_budget || 300)
  const url = '/api/restaurants?' + params
  const current = response?.url === url && response.user === user && response.retry === retry ? response : null
  const results = current?.list
  const problem = current?.error
  const delay = query ? 250 : 0

  useEffect(() => {
    const controller = new AbortController()
    const { signal } = controller
    const timer = setTimeout(() => {
      setNotice('')
      api(url, { signal })
        .then((list) => { if (!signal.aborted) setResponse({ url, user, retry, list }) })
        .catch((err) => { if (!signal.aborted) setResponse({ url, user, retry, error: err.message }) })
    }, delay)
    return () => {
      clearTimeout(timer)
      controller.abort()
    }
  }, [url, user, retry, delay])

  async function choose(restaurant, dish) {
    const replace = Boolean(cart?.restaurant_id && cart.restaurant_id !== restaurant.id)
    if (replace && !window.confirm(`Replace your cart from ${cart.restaurant_name} with ${dish.name} from ${restaurant.name}?`)) return
    setNotice('')
    if (await add(dish.id, replace)) setNotice(dish)
  }

  return (
    <section className="browse" aria-label="Browse dishes">
      <div className="search-bar">
        <input type="search" aria-label="Search dishes or cuisines" placeholder="Search dishes or cuisines"
          value={query} onChange={(e) => setQuery(e.target.value)} />
        <select aria-label="Sort results" value={sort} onChange={(e) => setSort(e.target.value)}>
          <option value="rating">Top rated</option>
          <option value="price">Lowest price</option>
          <option value="eta">Fastest</option>
        </select>
      </div>
      <div className="chip-row">
        <button type="button" aria-pressed={quick} onClick={() => setQuick(!quick)}>Within 30 min</button>
        <button type="button" aria-pressed={budget} onClick={() => setBudget(!budget)}>
          Up to {rupees(user.default_budget || 300)} per dish
        </button>
      </div>
      <p className="muted" role="status">
        {error || (notice && cart?.items.some((item) => item.dish_id === notice.id)
          ? `Added ${notice.name} to your cart`
          : results ? `${results.length} restaurant${results.length === 1 ? '' : 's'} · Filtered for your profile`
          : problem || 'Finding dishes…')}
      </p>
      {problem && <button type="button" onClick={() => setRetry(retry + 1)}>Retry</button>}
      {results?.length === 0 && <p>No matches in {user.city}. Try another dish or remove a filter.</p>}
      {results && results.length > 0 && (
        <div className="restaurants" tabIndex="0" aria-label="Restaurant results">
          {results.map((restaurant) => (
            <section className="restaurant" key={restaurant.id}>
              <div className="restaurant-title">
                <div>
                  <h3>{restaurant.name}</h3>
                  <p className="muted">{restaurant.cuisine} · {restaurant.distance_km} km</p>
                </div>
                <strong>★ {restaurant.rating}</strong>
              </div>
              <ul>
                {restaurant.dishes.map((dish) => (
                  <DishRow key={dish.id} dish={dish} busy={busy || !cart}
                    quantity={cart?.items.find((item) => item.dish_id === dish.id)?.quantity || 0}
                    onAdd={() => choose(restaurant, dish)} />
                ))}
              </ul>
            </section>
          ))}
        </div>
      )}
    </section>
  )
}
