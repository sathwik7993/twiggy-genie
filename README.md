# Twiggy Genie

Order food from any AI assistant over MCP. Built for India AI Open, Round 2 (AI Engineer, Build track).

Three pieces:

1. **Twiggy Commerce API**: restaurants, menus, carts, orders and an order-status simulator.
2. **Twiggy MCP server**: remote Streamable HTTP endpoint at `/mcp`, authenticated per user.
3. **Genie**: Twiggy's own web chat agent, which uses the same MCP tools.

Stack: Java 21, Spring Boot, Postgres, React (Vite).

> Work in progress. Setup, test token instructions and eval results will be added here.

## Dataset

The seed dataset lives in [`data/`](data/README.md): 120 restaurants, 3,000 dishes and 40 sample intents.
