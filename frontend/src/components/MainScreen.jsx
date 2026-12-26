import { useEffect, useState } from 'react'
import { api } from '../api'
import { useChat } from '../hooks/useChat'
import { useCart } from '../hooks/useCart'
import { useOrders } from '../hooks/useOrders'
import CartPanel from './CartPanel'
import BrowsePanel from './BrowsePanel'
import Checkout from './Checkout'
import ChatPanel from './ChatPanel'
import Header from './Header'
import OrderPanel from './OrderPanel'
import ProfileModal from './ProfileModal'

export default function MainScreen({ user, onUserChange, onLogout }) {
  const cart = useCart()
  const orders = useOrders()
  const [editingProfile, setEditingProfile] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [configured, setConfigured] = useState(null)
  const [browse, setBrowse] = useState(false)
  const chat = useChat({ onCart: cart.show, onOrder: handlePlacedOrder, onFailure: resync })
  const showBrowse = browse || configured === false

  useEffect(() => {
    const controller = new AbortController()
    api('/api/chat/status', { signal: controller.signal })
      .then((status) => setConfigured(status.configured))
      .catch(() => { if (!controller.signal.aborted) setConfigured(true) })
    return () => controller.abort()
  }, [])

  function handlePlacedOrder(order) {
    orders.track(order.order_id)
    cart.refresh()
  }

  function resync() {
    cart.refresh()
    orders.refresh()
  }

  function handleProfileSaved(next) {
    onUserChange(next)
    cart.refresh() // the budget warning depends on the profile
  }

  return (
    <div className="shell">
      <Header
        user={user}
        cart={cart.cart}
        onEditProfile={() => setEditingProfile(true)}
        onLogout={onLogout}
      />
      <main className="columns">
        <section className="workspace card" aria-label="Order food">
          <div className="workspace-head">
            {configured ? (
              <div className="tabs">
                <button type="button" aria-pressed={!browse} onClick={() => setBrowse(false)}>Ask Genie</button>
                <button type="button" aria-pressed={browse} disabled={chat.busy} onClick={() => setBrowse(true)}>Browse</button>
              </div>
            ) : <h2>Explore {user.city}</h2>}
            {configured === false && <span className="muted">Chat offline</span>}
          </div>
          {configured === null ? <p role="status">Loading…</p> : showBrowse
            ? <BrowsePanel user={user} {...cart} />
            : <ChatPanel user={user} chat={chat} cart={cart.cart} />}
        </section>
        <aside className="side" aria-label="Cart and orders">
          <CartPanel {...cart} busy={cart.busy || chat.busy} onReview={() => setReviewing(true)} />
          <OrderPanel {...orders} />
        </aside>
      </main>
      {reviewing && <Checkout onClose={() => setReviewing(false)} onPlaced={handlePlacedOrder} onFailure={resync} />}
      {editingProfile && (
        <ProfileModal user={user} onSaved={handleProfileSaved} onClose={() => setEditingProfile(false)} />
      )}
    </div>
  )
}
