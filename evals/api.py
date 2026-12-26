"""A small HTTP client for the Twiggy API, standard library only."""

import http.client
import json
import time
import urllib.error
import urllib.request

RATE_LIMIT_WAIT_SECONDS = 61


class ApiError(Exception):
    pass


class ApiClient:
    def __init__(self, base_url: str, timeout: float = 120):
        self.base_url = base_url.rstrip("/")
        self.timeout = timeout

    def health(self) -> None:
        self._send("GET", "/api/health")

    def create_token(self, profile: dict) -> str:
        data, _ = self._send("POST", "/api/eval/token", body=profile)
        return self._field(data, "token", str)

    def chat(self, token: str, conversation_id: str | None, message: str) -> tuple[dict, bool]:
        """Returns the reply and whether the request had to be retried."""
        body = {"message": message}
        if conversation_id:
            body["conversation_id"] = conversation_id
        data, retried = self._send("POST", "/api/chat/sync", token, body)
        self._field(data, "reply", str)
        calls = self._field(data, "tool_calls", list)
        if not all(isinstance(c, dict) and isinstance(c.get("name"), str) for c in calls):
            raise ApiError("unexpected response, every tool call needs a name")
        return data, retried

    def me(self, token: str) -> dict:
        data, _ = self._send("GET", "/api/me", token)
        self._field(data, "address", (str, type(None)))
        return data

    def cart(self, token: str) -> dict:
        data, _ = self._send("GET", "/api/cart", token)
        self._field(data, "items", list)
        return data

    def orders(self, token: str) -> list:
        data, _ = self._send("GET", "/api/orders", token)
        if not isinstance(data, list):
            raise ApiError("GET /api/orders did not return a list")
        return data

    @staticmethod
    def _field(data, name: str, kind):
        if not isinstance(data, dict) or not isinstance(data.get(name, ...), kind):
            raise ApiError(f"unexpected response, bad or missing field '{name}': {str(data)[:200]}")
        return data[name]

    def _send(self, method: str, path: str, token: str | None = None, body: dict | None = None):
        headers = {"Content-Type": "application/json", "Accept": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        payload = None if body is None else json.dumps(body).encode("utf-8")
        request = urllib.request.Request(self.base_url + path, data=payload, headers=headers, method=method)

        # POST may have committed before a timeout. Only retry reads or an
        # explicit rate-limit rejection, which happens before a chat turn runs.
        for attempt in (1, 2):
            last_attempt = attempt == 2
            try:
                with urllib.request.urlopen(request, timeout=self.timeout) as response:
                    retried = attempt > 1
                    return json.loads(response.read().decode("utf-8")), retried
            except urllib.error.HTTPError as e:
                if e.code == 429 and not last_attempt:
                    print(f"  rate limited on {path}, waiting {RATE_LIMIT_WAIT_SECONDS}s", flush=True)
                    time.sleep(RATE_LIMIT_WAIT_SECONDS)
                elif method != "GET" or e.code < 500 or last_attempt:
                    detail = e.read().decode("utf-8", errors="replace")[:300]
                    raise ApiError(f"{method} {path} returned HTTP {e.code}: {detail}") from e
            except TimeoutError as e:
                if method != "GET" or last_attempt:
                    raise ApiError(f"{method} {path} timed out") from e
            except urllib.error.URLError as e:
                if method != "GET" or not isinstance(e.reason, TimeoutError) or last_attempt:
                    raise ApiError(f"{method} {path} failed: {e.reason}") from e
            except (OSError, http.client.HTTPException, ValueError) as e:
                raise ApiError(f"{method} {path} failed: {e!r}") from e
        raise ApiError(f"{method} {path} failed")
