import { rupees, statusLabel } from '../lib/format'
import OrderTracker from './OrderTracker'

export default function OrderPanel({ orders, trackedId, track, refresh }) {
  return (
    <>
      {trackedId && (
        <section className="card" aria-labelledby="tracker-title">
          <div className="card-head">
            <h2 id="tracker-title">Order tracker</h2>
          </div>
          {/* the key gives each order a fresh tracker and a fresh stream */}
          <OrderTracker key={trackedId} orderId={trackedId} onStatusChange={refresh} />
        </section>
      )}

      <section className="card" aria-labelledby="orders-title">
        <div className="card-head">
          <h2 id="orders-title">Recent orders</h2>
        </div>
        {orders.length === 0 ? (
          <p className="muted">No orders yet.</p>
        ) : (
          <ul className="order-list">
            {orders.map((order) => (
              <li key={order.order_id}>
                <button
                  type="button"
                  aria-pressed={order.order_id === trackedId}
                  onClick={() => track(order.order_id)}
                >
                  <span>{order.restaurant_name}</span>
                  <span className="muted">
                    {rupees(order.total)} · {statusLabel(order.status)}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  )
}
