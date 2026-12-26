# Twiggy Genie

Find a meal, review the bill and track a simulated delivery. Use the web app, ask Genie in English or Hinglish, or connect an MCP client to the same account. Built for India AI Open, Round 2, AI Engineer build track.

[Architecture](ARCHITECTURE.md) · [Dataset](data/README.md) · [Evaluation guide](evals/README.md) · [Deployment guide](deploy/README.md)

**Local demo** · [Web app](http://127.0.0.1:5173) · [Health check](http://127.0.0.1:8080/api/health)

**Public deployment** · Azure is the hosting target. No verified public URL yet. Orders and deliveries are simulated.

## Try it locally

Use Docker with Compose, JDK 21+, and Node 22.12+ with npm. The backend includes a Maven wrapper.

1. Copy [`.env.example`](.env.example) to `.env` at the repository root. Use `Copy-Item .env.example .env` in PowerShell or `cp .env.example .env` in Bash. Keep an existing `.env` if you have one. Set `POSTGRES_PASSWORD` before creating the database.
2. Run `docker compose up -d db` from the root. The development database listens on `127.0.0.1:5432`. If you rename `POSTGRES_DB`, update `DB_URL` too.
3. In `backend/` run `.\mvnw.cmd spring-boot:run` on Windows or `sh mvnw spring-boot:run` on Linux/macOS. Wait for the first seed of 120 restaurants and 3,000 dishes.
4. In a second terminal, enter `frontend/` and run `npm ci` followed by `npm run dev -- --host 127.0.0.1`. Vite forwards `/api` and `/mcp` to port 8080.

### A one-minute walkthrough

Choose **Veg · No peanuts** or **Non-veg** on the login screen. Both demos use Bengaluru and a ₹500 default budget. Each click creates an isolated test user. Use **Sign up** to return to an account after logging out.

1. Open **Browse**. This opens automatically when the model is unconfigured. Search for `Mysore Masala Dosa`. Under **Chaat Hub 1**, add one for ₹343.
2. Choose **Review order**. Check the address, delivery estimate and total, then confirm. The tracker shows the simulated kitchen and delivery stages. Cancel before preparation begins.
3. Try six of the same dosa. At ₹2,058, the app asks for a second confirmation. A budget warning is advisory. The checkout rules still apply.

### Enable Genie

Set `LLM_BASE_URL` to an OpenAI-compatible API base, `LLM_MODEL` to a tool-capable model and `LLM_API_KEY` to your private key. Restart Spring Boot. Try “Find something spicy under ₹300 in 30 minutes” and inspect the tool calls. Reply `yes` only after checking the preview.

- `LLM_TEMPERATURE` defaults to `0.2`. Set `LLM_PRICE_INPUT_PER_M` and `LLM_PRICE_OUTPUT_PER_M` in USD per million tokens before measuring cost. Zero prices produce a zero estimate.
- `GENIE_MCP_URL` defaults to this server's `/mcp`. An override receives the user's bearer token. Use only a trusted Twiggy server.
- `ORDER_TIME_SCALE=10` advances the delivery simulation ten times faster. The default is `1`.
- Chat sends conversation, profile and tool data to the configured provider. Use synthetic addresses for demos. Browser voice support varies.

### Local Bedrock check

The app runs locally during this check. Only model requests go to AWS. Start the database as above, then run these commands from the repository root with the AWS CLI and `uv` installed. Skip login if the `twiggy` profile is already signed in.

```powershell
aws login --profile twiggy --region us-east-1
Push-Location backend
.\mvnw.cmd -DskipTests package
Pop-Location
uv run scripts/run_bedrock.py
```

The launcher binds to loopback and requests a [short-term Bedrock key](https://docs.aws.amazon.com/bedrock/latest/userguide/api-keys-generate.html) for GPT-OSS 120B in `us-east-1`. It passes the key to Java in memory. Restart the launcher after 45 minutes or when the AWS session expires. Sign in again if needed. The launcher sets estimated input and output rates of $0.15 and $0.60 per million tokens. Check current pricing and credit eligibility in your AWS account.

## Connect an MCP client

Create a fresh test user. This Bash example uses the seed profile for the walkthrough.

```bash
BASE=http://127.0.0.1:8080
curl -sS "$BASE/api/eval/token" -H 'Content-Type: application/json' \
  -d '{"diet":"veg","allergens":["peanut"],"city":"Bengaluru","budget":500}'
```

The response contains `{"token":"tg_..."}`. Keep it private. Run `npx @modelcontextprotocol/inspector`, select **Streamable HTTP**, enter `http://127.0.0.1:8080/mcp` and set the `Authorization` header to `Bearer <token>`. Connect and list tools.

| Step | Tool | Example arguments |
| --- | --- | --- |
| Find a dish | `search_restaurants` | `{"query":"dosa","sort_by":"price"}` |
| Inspect all 25 dishes and restrictions | `get_menu` | `{"restaurant_id":"R001"}` |
| Add a dosa | `add_to_cart` | `{"dish_id":"D0001","quantity":1}` |
| Inspect the cart | `view_cart` | `{}` |
| Obtain a ten-minute confirmation | `preview_order` | `{}` |
| After showing the preview and getting approval | `place_order` | `{"confirmation_id":"<from preview>"}` |
| Check progress | `track_order` | `{"order_id":"<from placement>"}` |
| Cancel before preparation | `cancel_order` | `{"order_id":"<from placement>"}` |

The remaining tools are `get_profile`, `update_cart_item` and `clear_cart`. Above ₹2,000, ask again before passing `confirm_high_value: true`. External clients must collect consent. Genie's own chat enforces separate affirmative turns in Java.

## Verification

| Area | Reproduce | Local result |
| --- | --- | --- |
| Spring Boot, PostgreSQL, MCP, scripted chat and SSE | In `backend/` run `sh mvnw test` or `.\mvnw.cmd test` with Docker running | 134 passed in the earlier full run. The latest focused run passed 61 chat, confirmation and provider tests |
| React event handling and previews | In `frontend/` run `npm test`, `npm run lint` and `npm run build` | 4 tests passed, lint and build passed |
| Evaluation rules | `python -m unittest discover -s evals` | 28 tests passed |
| Independent Python MCP client | With the backend running, `uv run evals/smoke_mcp.py` | 11 tools discovered, all 8 required tools exercised |
| Sample intent plan | `python evals/run_evals.py --dry-run --all` | 40 intents loaded |
| Local Bedrock smoke test | `python evals/run_evals.py --ids 1,3,4 --base-url http://127.0.0.1:8080` | GPT-OSS 120B passed 3/3 with zero detected violations. [Run details and limits](evals/README.md#results) |

The Python MCP check uses `uv` to install the SDK in an isolated environment. It creates and cancels one simulated high-value order. The intent runner uses only Python 3.10+ and the standard library. Its default is 25 intents. See [the evaluation guide](evals/README.md) for scoring and limitations. Keep raw reports in the ignored `evals/results/` directory.

**A regression we reproduced** — The original confirmation matcher accepted “sure, tell me more” and “yes, make it two”. Five ambiguous messages were accepted and two Hindi approvals were missed in the added cases. After switching to whole-reply matching, all seven cases passed. These are deterministic regression tests.

## AI usage log

The project handoff credits Claude Code with assistance on the initial implementation. Codex reviewed the code and notes, changed checkout and search, built the demo and browse flow, updated tests and documentation, and used built-in image generation for the [dosa illustration](frontend/public/dosa.jpg). Verification included PostgreSQL integration tests, a scripted model, an independent MCP client, a local browser walkthrough and a live Bedrock smoke test. Azure deployment and the full live evaluation remain open.
