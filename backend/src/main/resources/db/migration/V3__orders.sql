-- preview_order writes a row here, place_order consumes it exactly once
CREATE TABLE order_previews (
    confirmation_id VARCHAR(40) PRIMARY KEY,
    user_id         BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    restaurant_id   VARCHAR(8)  NOT NULL REFERENCES restaurants (id),
    cart_hash       VARCHAR(64) NOT NULL,   -- sha-256 of the cart at preview time
    total           INTEGER     NOT NULL,
    high_value      BOOLEAN     NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    used_at         TIMESTAMPTZ
);

CREATE INDEX idx_order_previews_user ON order_previews (user_id);

CREATE TABLE orders (
    id               VARCHAR(16)  PRIMARY KEY,
    user_id          BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    restaurant_id    VARCHAR(8)   NOT NULL REFERENCES restaurants (id),
    confirmation_id  VARCHAR(40)  NOT NULL UNIQUE REFERENCES order_previews (confirmation_id),
    total            INTEGER      NOT NULL CHECK (total > 0),
    delivery_address VARCHAR(300) NOT NULL,   -- copied from the profile, never from tool input
    delivery_lat     DOUBLE PRECISION NOT NULL,
    delivery_lng     DOUBLE PRECISION NOT NULL,
    prep_minutes     INTEGER      NOT NULL,
    eta_minutes      INTEGER      NOT NULL,
    placed_at        TIMESTAMPTZ  NOT NULL,
    cancelled_at     TIMESTAMPTZ,
    cancel_reason    VARCHAR(200)
);

CREATE INDEX idx_orders_user ON orders (user_id, placed_at DESC);

CREATE TABLE order_items (
    id         BIGSERIAL    PRIMARY KEY,
    order_id   VARCHAR(16)  NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    dish_id    VARCHAR(8)   NOT NULL REFERENCES dishes (id),
    name       VARCHAR(120) NOT NULL,
    unit_price INTEGER      NOT NULL,
    quantity   INTEGER      NOT NULL CHECK (quantity > 0)
);
