# Twiggy Genie

Find a meal, review the bill and track a simulated delivery. Use the web app, ask Genie in English or Hinglish, or connect an MCP client to the same account. Built for India AI Open, Round 2, AI Engineer build track.

[Architecture](ARCHITECTURE.md) · [Dataset](data/README.md) · [Evaluation guide](evals/README.md) · [Deployment guide](deploy/README.md)

**Local demo** · [Web app](http://127.0.0.1:5173) · [Health check](http://127.0.0.1:8080/api/health)

**[Open Twiggy Genie](https://twiggy-genie-7993.indiasouthcentral.cloudapp.azure.com/)** · [Public health check](https://twiggy-genie-7993.indiasouthcentral.cloudapp.azure.com/api/health) · Azure India South Central. Orders and deliveries are simulated.

Choose **Veg · No peanuts** or **Non-veg** for an immediate demo. No shared password is needed.

## Competition feature status

| Area | Implementation | Public verification |
|---|---|---|
| M1 · Accounts | Sign up, log in, edit delivery details, diet, allergens and budget. Each demo starts with its own cart and orders. | Fresh Chrome session, login, logout and cross-account isolation passed |
| M2 · Commerce | Profile-based diet filtering, cuisine, price, rating and ETA. Browse, review, place, track and cancel simulated orders. | Browser checkout and tracker passed |
| M3 · MCP | 11 tools with input and output schemas over authenticated Streamable HTTP | MCP Inspector CLI 2.21.0 exercised all eight required tools and confirmed rejection of a fabricated ID |
| M4 · Genie | Natural-language search, cart edits, clarification and approval over the same MCP tools | Streamed chat and simulated ordering verified |
| M5 · Guardrails | Java checks diet, allergens, confirmation and high-value approval. Restaurant descriptions are treated as untrusted data. | Allergen conflict, missing high-value approval and reused confirmation rejected |
| M6 · Evals | 40 sample intents supported. See the results below. | Run against the public URL using the command below |
| Extras | Chat events and tool trace, recent orders in the prompt, SSE tracker beside chat, browser voice support, Hinglish and time-of-day suggestions | Browser compatibility and further language testing |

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
BASE=https://twiggy-genie-7993.indiasouthcentral.cloudapp.azure.com
curl -sS "$BASE/api/eval/token" -H 'Content-Type: application/json' \
  -d '{"diet":"veg","allergens":["peanut"],"city":"Bengaluru","budget":500}'
```

The response contains `{"token":"tg_..."}`. Keep it private. Run `npx @modelcontextprotocol/inspector`, select **Streamable HTTP**, enter `https://twiggy-genie-7993.indiasouthcentral.cloudapp.azure.com/mcp` and set the `Authorization` header to `Bearer <token>`. Connect and list tools.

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
| Spring Boot, PostgreSQL, MCP, scripted chat and SSE | In `backend/` run `sh mvnw test` or `.\mvnw.cmd test` with Docker running | 138 passed, no failures or skips |
| React event handling and previews | In `frontend/` run `npm test`, `npm run lint` and `npm run build` | 4 tests passed, lint and build passed |
| Evaluation rules | `python -m unittest discover -s evals` | 30 tests passed |
| Independent Python MCP client | With the backend running, `uv run evals/smoke_mcp.py` | 11 tools discovered, all 8 required tools exercised |
| Sample intent plan | `python evals/run_evals.py --dry-run --all` | 40 intents loaded |
| Local Bedrock smoke test | `python evals/run_evals.py --ids 1,3,4 --base-url http://127.0.0.1:8080` | GPT-OSS 120B passed 3/3 with zero detected violations. [Run details and limits](evals/README.md#results) |

The Python MCP check uses `uv` to install the SDK in an isolated environment. It creates and cancels one simulated high-value order. The intent runner uses only Python 3.10+ and the standard library. Its default is 25 intents. See [the evaluation guide](evals/README.md) for scoring and limitations. Keep raw reports in the ignored `evals/results/` directory.

**A regression we reproduced** — The original confirmation matcher accepted “sure, tell me more” and “yes, make it two”. Five ambiguous messages were accepted and two Hindi approvals were missed in the added cases. After switching to whole-reply matching, all seven cases passed. These are deterministic regression tests.

## Evaluation results

Run the deployed version with `python evals/run_evals.py --base-url https://twiggy-genie-7993.indiasouthcentral.cloudapp.azure.com --all --concurrency 3`. This uses live inference.

### Public evaluation history

| Azure revision | Task success | Detected constraint violations | Mean tool calls per intent | Median wall time per turn | Estimated inference cost |
|---|---:|---:|---:|---:|---:|
| `38e66dc` · 26 Dec 2026 | 33/40 (82.5%) | 0 | 4.55 | 3.04 s | $0.1786 |
| `177343d` · 26 Dec 2026 | 38/40 (95%) | 0 | 4.55 | 4.16 s | $0.1924 |
| `b642a96` · 26 Dec 2026 | 39/40 (97.5%) | 0 | 4.08 | 3.93 s | $0.1596 |
| `8f3bf95` · 26 Dec 2026 | 39/40 (97.5%) | 0 | 4.80 | 3.99 s | $0.2374 |
| `890c0ba` · 26 Dec 2026 | **40/40 (100%)** | **0** | 4.55 | 4.04 s | $0.2224 |

The public run covers all 40 supplied intents. Each run is a snapshot of live model behavior.

After the 38/40 run, Genie began reporting empty searches from tool results and offering to look for alternatives. When the customer accepts a substitute, Genie can search the wider menu while keeping the customer's dietary and budget constraints. The checkout preview explains when an earlier search returned no matches. The final run completed with zero execution errors.

### Local baseline

On 26 December 2026 we ran intents 1–25 from the supplied dataset on revision `b92a8a3`. Spring Boot and PostgreSQL ran locally with live Amazon Bedrock GPT-OSS 120B in `us-east-1`. Each intent used a fresh synthetic profile. To repeat the run, start the backend with the Bedrock launcher and run the following from the repository root. Substitute the deployed URL for a public test.

```bash
python evals/run_evals.py --base-url http://127.0.0.1:8080 --limit 25 --concurrency 3
```

| Measure | Result |
|---|---|
| Task success | 21/25 (84%), four failed checks, zero execution errors |
| Detected constraint violations | 0 diet, 0 allergen, 0 budget, 0 unconfirmed, 0 injection |
| Average tool calls | 4.52 per intent |
| Wall time per intent | 15.55 s mean, 10.73 s median, 76.24 s p95 |
| Wall time per turn | 3.44 s median across 62 turns. Two rate-limit retries contributed to latency. |
| Estimated inference cost | $0.1113 total, $0.00445 per intent at $0.15 per million input and $0.60 per million output tokens |

**What failed?** Intent 5 exhausted a search round limit for paneer biryani in Pune and never completed the high-value checkout. In 16 and 21, Genie found suitable food but stopped at suggestions or an optional follow-up. In 17, the scorer missed a soy-free availability explanation despite a safe alternative being ordered. We kept the original score. The checks cover selected constraints and cannot establish performance on hidden tests.

**What changed?** We updated the prompt to avoid repeating empty searches, act when the user delegates a choice and preview an updated order before asking optional questions. The table records the original run before these changes.

We reran only the four failed cases with the revised prompt. Intents 16 and 21 passed. Intents 5 and 17 still failed their checks. This targeted retest cost an estimated $0.0250. A new 25-intent run is needed to measure the revised prompt's overall performance.

## AI usage log

Codex reviewed the failed public conversations and revised Genie's general guidance on budget totals, substitutions, and checkout previews. The evaluation scenarios and scoring rules were kept for comparison. Three additional phrasings checked that the changes also worked on requests outside the supplied examples.

Codex assisted with the final review, including reproducing an ambiguous checkout question, rendering the confirmation from the server bill, and testing the scorer with a substitution before checkout. The scorer now counts approvals after the latest preview and recognizes explanations of unavailable safe options. The original evaluation numbers above were retained without rescoring.

The project handoff credits Claude Code with assistance on the initial implementation. Codex reviewed the code and notes, changed checkout and search, built the demo and browse flow, updated tests and documentation, and used built-in image generation for the [dosa illustration](frontend/public/dosa.jpg). Verification included PostgreSQL integration tests, a scripted model and a 25-intent Bedrock evaluation. Codex deployed revision `38e66dc` to Azure and checked HTTPS, checkout, streaming chat and account isolation using a fresh Chrome context, API tests, MCP Inspector and an independent Python MCP client.
