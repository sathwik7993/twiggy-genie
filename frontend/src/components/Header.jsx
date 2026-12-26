import { rupees } from '../lib/format'

export default function Header({ user, cart, onEditProfile, onLogout }) {
  return (
    <header className="header">
      <h1 className="logo">
        Twiggy <span>Genie</span>
      </h1>
      <div className="header-user">
        <span className="user-name">{user.email.endsWith('@eval.twiggy.local') ? 'Demo profile' : user.name}</span>
        <span className="badge">
          {user.diet} · {user.city}
        </span>
      </div>
      <nav aria-label="Account">
        {/* only shown on small screens, where the cart sits below the chat */}
        {cart?.item_count > 0 && (
          <a className="cart-link" href="#cart">
            Cart {cart.item_count} · {rupees(cart.total)}
          </a>
        )}
        <button type="button" onClick={onEditProfile}>Profile</button>
        <button type="button" onClick={onLogout}>Log out</button>
      </nav>
    </header>
  )
}
