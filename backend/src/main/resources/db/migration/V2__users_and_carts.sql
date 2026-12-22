CREATE TABLE users (
    id             BIGSERIAL    PRIMARY KEY,
    email          VARCHAR(200) NOT NULL UNIQUE,
    password_hash  VARCHAR(100),               -- null for eval users, they only get a token
    name           VARCHAR(100) NOT NULL,
    diet           VARCHAR(12)  NOT NULL CHECK (diet IN ('veg', 'eggetarian', 'jain', 'nonveg')),
    allergens      TEXT[]       NOT NULL DEFAULT '{}',
    city           VARCHAR(40)  NOT NULL,
    address        VARCHAR(300) NOT NULL,
    lat            DOUBLE PRECISION NOT NULL,
    lng            DOUBLE PRECISION NOT NULL,
    default_budget INTEGER      CHECK (default_budget > 0),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- we only keep the sha-256 of each token, so a db leak does not leak working tokens
CREATE TABLE auth_tokens (
    token_hash VARCHAR(64) PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_auth_tokens_user ON auth_tokens (user_id);

-- one cart per user, and a cart only ever holds dishes from one restaurant
CREATE TABLE carts (
    id            BIGSERIAL   PRIMARY KEY,
    user_id       BIGINT      NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    restaurant_id VARCHAR(8)  REFERENCES restaurants (id),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE cart_items (
    id       BIGSERIAL  PRIMARY KEY,
    cart_id  BIGINT     NOT NULL REFERENCES carts (id) ON DELETE CASCADE,
    dish_id  VARCHAR(8) NOT NULL REFERENCES dishes (id),
    quantity INTEGER    NOT NULL CHECK (quantity BETWEEN 1 AND 25),
    UNIQUE (cart_id, dish_id)
);
