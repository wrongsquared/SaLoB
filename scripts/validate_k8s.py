#!/usr/bin/env python3
"""Render backend/k8s with example env files in a throwaway copy.

This catches broken kustomization paths, secretGenerator env files, and
malformed manifests without creating real `.env` files or leaking secrets.
"""

from __future__ import annotations

import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
K8S = ROOT / "backend" / "k8s"
SERVICES = ("api-gateway", "ai-service", "food-service", "user-service")


def main() -> int:
    if shutil.which("kubectl") is None:
        print("k8s-render: kubectl not found; skipping")
        return 0
    if not K8S.is_dir():
        print(f"k8s-render: {K8S} not found", file=sys.stderr)
        return 1

    with tempfile.TemporaryDirectory(prefix="salob-k8s-") as tmp:
        dst = Path(tmp) / "k8s"
        shutil.copytree(K8S, dst)
        # secretGenerator requires these files at render time.
        for example in dst.glob("*/.env.example"):
            shutil.copy(example, example.with_name(".env"))

        result = subprocess.run(
            ["kubectl", "kustomize", str(dst)],
            capture_output=True,
            text=True,
        )
        if result.returncode != 0:
            print(result.stderr, file=sys.stderr)
            return result.returncode

        rendered = result.stdout
        missing_kinds = [
            kind
            for kind in ("kind: Deployment", "kind: Service", "kind: Secret")
            if kind not in rendered
        ]
        if missing_kinds:
            print(
                f"k8s-render: rendered output missing {missing_kinds}", file=sys.stderr
            )
            return 1

        for service in SERVICES:
            if f"name: {service}" not in rendered:
                print(f"k8s-render: missing {service}", file=sys.stderr)
                return 1

        print(f"k8s-render ok ({len(rendered.splitlines())} lines)")
        return 0


if __name__ == "__main__":
    raise SystemExit(main())
