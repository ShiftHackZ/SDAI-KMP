#!/usr/bin/env python3
"""Validate the shared payment feed and its complete public OpenAPI descriptions."""

import json
import sys
from pathlib import Path

sys.dont_write_bytecode = True
from provider_contracts.schema import operation, payload, resolve, validate_documentation

ROOT = Path(__file__).resolve().parents[1]


def validate_value(document, schema, value, path):
    """Check each published value against the documented type and required fields."""
    schema = resolve(document, schema)
    kind = schema["type"]
    if isinstance(kind, list):
        if value is None and "null" in kind:
            return
        kind = next(item for item in kind if item != "null")
    if kind == "object":
        assert isinstance(value, dict), path
        assert set(value) == set(schema["required"]) == set(schema["properties"]), path
        for key, field in value.items():
            validate_value(document, schema["properties"][key], field, f"{path}.{key}")
    elif kind == "array":
        assert isinstance(value, list), path
        for index, item in enumerate(value):
            validate_value(document, schema["items"], item, f"{path}[{index}]")
    elif kind == "string":
        assert isinstance(value, str) and len(value.strip()) >= schema.get("minLength", 0), path
    elif kind == "boolean":
        assert isinstance(value, bool), path
    elif kind == "integer":
        assert type(value) is int, path
    else:
        raise AssertionError(f"Unsupported contract type at {path}: {kind}")


def main():
    """Validate destinations, identifiers, documented fields and the canonical Jekyll source."""
    document = json.loads((ROOT / "network/donations.openapi.json").read_text())
    validate_documentation(document)
    endpoint = operation(document, "/donations.json", "GET")
    assert endpoint["operationId"] == "fetchDonationOptions"
    catalog = json.loads((ROOT / "docs/_data/donations.json").read_text())
    validate_value(document, payload(document, endpoint, "response"), catalog, "$")
    group_ids, option_ids = set(), set()
    for group in catalog["groups"]:
        assert group["id"] not in group_ids
        group_ids.add(group["id"])
        for option in group["options"]:
            assert option["id"] not in option_ids
            option_ids.add(option["id"])
            assets = option["assets"]
            assert len({asset["symbol"] for asset in assets}) == len(assets)
            for asset in assets:
                icon = asset["icon"]
                if icon in {"btc", "eth", "usdt", "usdc", "bnb"}:
                    assert (ROOT / f"docs/assets/crypto/{icon}.svg").is_file()
                    assert (ROOT / f"presentation/donate/src/commonMain/composeResources/drawable/crypto_{icon}.xml").is_file()
            if option["kind"] == "crypto":
                assert group["network"] and option["address"] and option["url"] is None
                assert option["address"].strip() == option["address"]
            elif option["kind"] == "link":
                assert option["url"].startswith("https://") and option["address"] is None
    assert "site.data.donations | jsonify" in (ROOT / "docs/donations.json").read_text()
    assert "site.data.donations.groups" in (ROOT / "docs/donate.html").read_text()
    print("Donation OpenAPI documentation and canonical website catalog passed.")


if __name__ == "__main__":
    main()
