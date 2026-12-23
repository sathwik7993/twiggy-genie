import { useState } from 'react'
import { useCart } from '../hooks/useCart'
import { useOrders } from '../hooks/useOrders'
import CartPanel from './CartPanel'
import ChatPanel from './ChatPanel'
import Header from './Header'
import OrderPanel from './OrderPanel'
import ProfileModal from './ProfileModal'

export default function MainScreen({ user, onUserChange, onLogout }) {
  const cart = useCart()
  const orders = useOrders()
  const [editingProfile, setEditingProfile] = useState(false)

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
        <ChatPanel user={user} onCart={cart.show} onOrder={handlePlacedOrder} onFailure={resync} />
        <aside className="side" aria-label="Cart and orders">
          <CartPanel {...cart} />
          <OrderPanel {...orders} />
        </aside>
      </main>
      {editingProfile && (
        <ProfileModal user={user} onSaved={handleProfileSaved} onClose={() => setEditingProfile(false)} />
      )}
    </div>
  )
}
