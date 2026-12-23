import { rupees } from '../lib/format'

// The buttons only send "yes" or "no" as a normal message. The server is what enforces
// confirmation, so nothing here can place an order on its own.
export default function PreviewCard({ preview, onReply }) {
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
        <p className="warning">High value order: you will be asked to confirm the amount again.</p>
      )}
      {preview.over_budget && <p className="warning">This is over your budget of {rupees(preview.budget)}.</p>}

      <div className="actions">
        <button type="button" className="primary" disabled={!onReply} onClick={() => onReply('yes')}>
          Yes, place order
        </button>
        <button type="button" disabled={!onReply} onClick={() => onReply('no, I want to change something')}>
          No, change something
        </button>
      </div>
    </section>
  )
}
