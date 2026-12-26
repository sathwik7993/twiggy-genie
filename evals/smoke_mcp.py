# /// script
# requires-python = ">=3.10"
# dependencies = ["mcp>=1.15,<2"]
# ///
"""Exercise the published tools over HTTP with a fresh simulated account."""

import argparse
import asyncio
import json

from mcp import ClientSession
from mcp.client.streamable_http import streamablehttp_client

from api import ApiClient


async def smoke(base_url):
    client = ApiClient(base_url)
    token = client.create_token({"diet": "veg", "city": "Bengaluru", "allergens": ["peanut"], "budget": 500})
    headers = {"Authorization": f"Bearer {token}"}
    async with streamablehttp_client(client.base_url + "/mcp", headers=headers) as (read, write, _):
        async with ClientSession(read, write) as session:
            await session.initialize()
            names = {tool.name for tool in (await session.list_tools()).tools}
            print(f"Connected to {len(names)} tools")

            async def call(name, expected_error=None, **args):
                result = await session.call_tool(name, args)
                if result.isError:
                    code = json.loads(result.content[0].text)["error"]["code"]
                    if code != expected_error:
                        raise RuntimeError(f"{name} failed with {code}")
                    print(f"{name} correctly refused with {code}")
                    return
                if expected_error:
                    raise RuntimeError(f"{name} should have failed with {expected_error}")
                print(f"{name} passed")
                return result.structuredContent

            found = await call("search_restaurants", query="Mysore Masala Dosa")
            if not any(r["id"] == "R001" for r in found["results"]):
                raise RuntimeError("R001 missing from search")
            menu = await call("get_menu", restaurant_id="R001")
            if len(menu["restaurant"]["dishes"]) != 25:
                raise RuntimeError("Incomplete menu")
            await call("add_to_cart", "ALLERGEN_CONFLICT", dish_id="D0010")
            await call("add_to_cart", dish_id="D0001", quantity=6)
            cart = await call("view_cart")
            preview = await call("preview_order")
            if cart["total"] != 2058 or preview["total"] != 2058 or not preview["requires_high_value_confirmation"]:
                raise RuntimeError("High-value preview mismatch")
            confirmation = preview["confirmation_id"]
            await call("place_order", "HIGH_VALUE_CONFIRMATION_REQUIRED", confirmation_id=confirmation)
            placed = await call("place_order", confirmation_id=confirmation, confirm_high_value=True)
            await call("place_order", "CONFIRMATION_ALREADY_USED", confirmation_id=confirmation)
            tracked = await call("track_order", order_id=placed["order_id"])
            if tracked["total"] != preview["total"]:
                raise RuntimeError("Total changed during checkout")
            cancelled = await call("cancel_order", order_id=placed["order_id"])
            if cancelled["status"] != "CANCELLED" or client.cart(token)["items"]:
                raise RuntimeError("Expected a cancelled order and an empty cart")
    print("All eight required tools passed on the simulated order.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    asyncio.run(smoke(parser.parse_args().base_url))
