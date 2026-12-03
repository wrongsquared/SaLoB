#!/usr/bin/env python3
"""Check K8s env examples against the service application.yaml placeholders.

This caught the real Minikube failures: api-gateway AI_SERVICE_URI,
user-service GOOGLE_CLIENT_ID, food-service GOOGLE_PLACES_API_KEY, and a blank
ai-service DEEPSEEK_API_KEY.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[1]
SERVICES = ("api-gateway", "ai-service", "food-service", "user-service")
PLACEHOLDER = re.compile(r"\$\{([A-Z][A-Z0-9_]*)\}")


def placeholders(path: Path) -> set[str]:
    data = yaml.safe_load(path.read_text())
    found: set[str] = set()

    def walk(value: object) -> None:
        if isinstance(value, dict):
            for child in value.values():
                walk(child)
        elif isinstance(value, list):
            for child in value:
                walk(child)
        elif isinstance(value, str):
            found.update(PLACEHOLDER.findall(value))

    walk(data)
    return found


def env_values(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    for raw in path.read_text().splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        values[key.strip()] = value.strip()
    return values


def main() -> int:
    failed = False

    for service in SERVICES:
        app = (
            ROOT
            / "backend"
            / "services"
            / service
            / "src/main/resources/application.yaml"
        )
        env = ROOT / "backend/infra/k8s" / service / ".env.example"
        if not app.exists() or not env.exists():
            print(f"k8s-env: missing {app} or {env}", file=sys.stderr)
            failed = True
            continue

        needed = placeholders(app)
        values = env_values(env)
        missing = sorted(needed - set(values))
        if missing:
            print(
                f"k8s-env: {service} missing {missing} in {env.relative_to(ROOT)}",
                file=sys.stderr,
            )
            failed = True

        blanks = sorted(key for key in needed if key in values and values[key] == "")
        if blanks:
            print(f"k8s-env: {service} has blank values: {blanks}")

    # The DeepSeek starter rejects a blank key at context startup.
    deepseek = env_values(ROOT / "backend/infra/k8s/ai-service/.env.example").get(
        "DEEPSEEK_API_KEY", ""
    )
    if not deepseek:
        print(
            "k8s-env: ai-service DEEPSEEK_API_KEY must be non-blank",
            file=sys.stderr,
        )
        failed = True

    if not failed:
        print(f"k8s-env ok ({len(SERVICES)} services)")
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
