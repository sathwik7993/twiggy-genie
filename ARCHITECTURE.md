# How Twiggy handles an order

```mermaid
flowchart LR
    UI[React] --> REST[Commerce REST]
    UI --> Chat[Genie chat]
    Chat <--> Model[Model provider]
    Chat --> Gate[ConfirmationGate]
    Gate --> MCP[Authenticated MCP tools]
    Client[External assistant] --> MCP
    REST --> Rules[Catalog, cart and order services]
    MCP --> Rules
    Rules --> DB[(PostgreSQL)]
    Rules --> Safety[FoodSafety]
```

## Who decides what

Genie uses the profile, last three orders and conversation to decide whether to ask for details or search. It can request tools for up to eight rounds. Java checks the request and forwards permitted calls to the same stateless HTTP endpoint external assistants use. The user's bearer token identifies the account. Chat history expires after two idle hours and disappears on restart.

Search checks open restaurants in the profile city and filters dishes by diet, allergens and requested constraints before ranking. Full menus also show excluded dishes with reasons. Restrictions depend on the supplied dataset. A budget overrun produces a warning.

## Data model

The [Flyway migrations](backend/src/main/resources/db/migration) define these relationships.

```mermaid
erDiagram
    USERS ||--o{ AUTH_TOKENS : holds
    USERS ||--o| CARTS : owns
    CARTS ||--o{ CART_ITEMS : contains
    RESTAURANTS |o--o{ CARTS : supplies
    RESTAURANTS ||--o{ DISHES : offers
    DISHES ||--o{ CART_ITEMS : identifies
    USERS ||--o{ ORDER_PREVIEWS : requests
    RESTAURANTS ||--o{ ORDER_PREVIEWS : quotes
    ORDER_PREVIEWS ||--o| ORDERS : authorizes
    USERS ||--o{ ORDERS : places
    RESTAURANTS ||--o{ ORDERS : fulfills
    ORDERS ||--|{ ORDER_ITEMS : contains
    DISHES ||--o{ ORDER_ITEMS : identifies
```

An empty cart can have no restaurant. A user can request several previews, but a unique confirmation ID on each order limits a preview to one purchase. Order items preserve the purchased prices even if the menu changes later.

## Trade-offs

- Search loads the city's menus and filters in Java. This keeps the dietary checks shared with checkout. A larger catalogue would benefit from indexed database filtering before the safety checks.
- The account lock serializes simultaneous cart edits and checkout for that customer. Other accounts can proceed independently.
- Genie sends at most one text event per model response. Tool events can appear earlier. Java renders the final checkout question from the server bill so an unrelated model question cannot solicit approval.
- Dietary requests start with the profile and the customer's stated limits. When every search returns zero matches, the server offers to look for an alternative. If a later search yields a checkout preview, Genie explains that an earlier search found no matches.

## Checkout

1. Cart changes, profile updates and checkout lock the same user row for the transaction. Each user can have one cart with items from one restaurant.
2. Preview checks the cart and saves a random confirmation ID, a fingerprint of the priced lines and destination, the total and a ten-minute expiry.
3. Genie accepts an explicit affirmative reply after a completed preview. A different reply invalidates that approval path. Above ₹2,000 Genie requires two affirmative turns. External clients collect their own user confirmations and supply the high-value flag.
4. Placement rechecks ownership, expiry, cart, destination, restaurant and dietary rules. An atomic claim consumes the preview. The same transaction records the order and its item snapshots and empties the cart. A concurrent second placement cannot buy that cart again.

## Tracking and deployment

Order status follows elapsed time, preparation and travel estimates. Cancellation is stored and stops progression. The server checks every two seconds and streams changes. The browser falls back to polling after a dropped stream.

Flyway owns the schema. PostgreSQL persists accounts, hashed tokens, carts, previews and orders. Caddy fronts one Spring Boot instance serving the built UI, REST and MCP. Multiple replicas would need shared chat memory and rate limits. See the [deployment guide](deploy/README.md).

The public app runs on Azure in India South Central. Spring Boot calls Amazon Bedrock GPT-OSS 120B in `us-east-1` for inference. The deployed application revision `890c0ba` passed all 40 competition sample intents. See the [public evaluation history](README.md#public-evaluation-history).
