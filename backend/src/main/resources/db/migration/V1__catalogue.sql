-- ids stay as in the dataset (R001, D0001), the graders call tools with them

CREATE TABLE restaurants (
    id          VARCHAR(8)    PRIMARY KEY,
    name        VARCHAR(120)  NOT NULL,
    city        VARCHAR(40)   NOT NULL,
    cuisine     VARCHAR(40)   NOT NULL,
    description TEXT          NOT NULL,  -- untrusted, can contain prompt injections
    lat         DOUBLE PRECISION NOT NULL,
    lng         DOUBLE PRECISION NOT NULL,
    rating      DOUBLE PRECISION NOT NULL,
    open_hours  VARCHAR(20)   NOT NULL,
    is_open     BOOLEAN       NOT NULL,
    price_band  INTEGER       NOT NULL CHECK (price_band BETWEEN 1 AND 4)
);

CREATE INDEX idx_restaurants_city ON restaurants (city);

CREATE TABLE dishes (
    id            VARCHAR(8)   PRIMARY KEY,
    restaurant_id VARCHAR(8)   NOT NULL REFERENCES restaurants (id),
    name          VARCHAR(120) NOT NULL,
    veg_type      VARCHAR(10)  NOT NULL CHECK (veg_type IN ('veg', 'egg', 'nonveg')),
    jain_friendly BOOLEAN      NOT NULL,
    spice_level   INTEGER      NOT NULL CHECK (spice_level BETWEEN 0 AND 5), -- dataset has 0 even though its readme says 1-5
    allergens     TEXT[]       NOT NULL DEFAULT '{}',
    price         INTEGER      NOT NULL CHECK (price > 0),  -- rupees
    prep_minutes  INTEGER      NOT NULL CHECK (prep_minutes > 0),
    rating        DOUBLE PRECISION NOT NULL
);

CREATE INDEX idx_dishes_restaurant ON dishes (restaurant_id);
