import { rupees } from '../lib/format'

function CartItem({ item, busy, onQuantity }) {
  return (
    <li>
      <div>
        <p className="item-name">{item.name}</p>
        <p className="muted">{rupees(item.unit_price)} each</p>
      </div>
      <div className="stepper">
        <button
          type="button"
          aria-label={`One less ${item.name}`}
          disabled={busy}
          onClick={() => onQuantity(item.dish_id, item.quantity - 1)}
        >
          −
        </button>
        <span aria-label="Quantity">{item.quantity}</span>
        <button
          type="button"
          aria-label={`One more ${item.name}`}
          disabled={busy}
          onClick={() => onQuantity(item.dish_id, item.quantity + 1)}
        >
          +
        </button>
      </div>
      <div className="item-end">
        <p>{rupees(item.line_total)}</p>
        <button
          type="button"
          className="link"
          aria-label={`Remove ${item.name}`}
          disabled={busy}
          onClick={() => onQuantity(item.dish_id, 0)}
        >
          Remove
        </button>
      </div>
    </li>
  )
}

export default function CartPanel({ cart, error, busy, setQuantity, clear }) {
  const empty = !cart?.items?.length

  return (
    <section id="cart" className="card" aria-labelledby="cart-title">
      <div className="card-head">
        <h2 id="cart-title">Your cart</h2>
        {!empty && (
          <button type="button" disabled={busy} onClick={clear}>
            Clear
          </button>
        )}
      </div>

      {error && <p className="error" role="alert">{error}</p>}
      {empty ? (
        <p className="muted">{cart ? 'Nothing here yet. Ask Genie for something tasty.' : 'Loading…'}</p>
      ) : (
        <>
          <p className="muted">
            {cart.restaurant_name}
            {cart.eta_minutes != null && ` · about ${cart.eta_minutes} min`}
          </p>
          <ul className="cart-items">
            {cart.items.map((item) => (
              <CartItem key={item.dish_id} item={item} busy={busy} onQuantity={setQuantity} />
            ))}
          </ul>
          <p className="total-row">
            <span>Total</span>
            <span>{rupees(cart.total)}</span>
          </p>
          {cart.over_budget && <p className="warning">Over your budget of {rupees(cart.budget)}</p>}
        </>
      )}
    </section>
  )
}
