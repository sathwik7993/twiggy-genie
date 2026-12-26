import { rupees } from '../lib/format'

export default function PreviewCard({ preview, onReply, second }) {
  return (
    <section className="preview" aria-label="Order preview">
      <h3>Check your order · {preview.restaurant_name}</h3>
      <ul>
        {preview.items.map((item) => (
          <li key={item.dish_id}>
            <span>
              {item.quantity} × {item.name}
            </span>
            <span>{rupees(item.line_total)}</span>
          </li>
        ))}
      </ul>
      <p className="total-row">
        <span>Total</span>
        <span>{rupees(preview.total)}</span>
      </p>
      <p>Arrives in about {preview.eta_minutes} min</p>
      <p>Deliver to: {preview.delivery_address || 'no address saved'}</p>

      {preview.requires_high_value_confirmation && (
        <p className="warning" role="status">{second
          ? `Confirm the full amount of ${rupees(preview.total)} a second time to place this order.`
          : 'Orders above ₹2,000 need a second confirmation.'}</p>
      )}
      {preview.over_budget && <p className="warning">This is over your budget of {rupees(preview.budget)}.</p>}

      {onReply && <div className="actions">
        <button type="button" className="primary" disabled={!onReply} onClick={() => onReply('yes')}>
          Yes, place order
        </button>
        <button type="button" disabled={!onReply} onClick={() => onReply('no, I want to change something')}>
          No, change something
        </button>
      </div>}
    </section>
  )
}
