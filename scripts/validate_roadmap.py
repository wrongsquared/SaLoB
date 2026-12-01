#!/usr/bin/env python3
"""Validate docs/roadmap.json.

Fails with a readable message when the roadmap is malformed: missing fields,
unknown statuses or verdicts, duplicate ids, dangling parents, or parent cycles.
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ROADMAP = ROOT / "docs" / "roadmap.json"

REQUIRED = ("id", "title", "status", "phase", "verdict", "parent", "notes")
STATUSES = {"done", "in_progress", "todo", "blocked"}
VERDICTS = {"high", "medium", "low", "optional"}
ID_PATTERN = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")


def validate(data):
    errors = []
    tasks = data.get("tasks")
    if not isinstance(tasks, list):
        return ["'tasks' must be an array"]

    seen = set()
    parents = {}

    for index, task in enumerate(tasks):
        where = f"tasks[{index}]"
        if not isinstance(task, dict):
            errors.append(f"{where}: must be an object")
            continue

        missing = [field for field in REQUIRED if field not in task]
        if missing:
            errors.append(f"{where}: missing {', '.join(missing)}")
            continue

        task_id = task["id"]
        if not isinstance(task_id, str) or not ID_PATTERN.match(task_id):
            errors.append(f"{where}: id {task_id!r} must be kebab-case")
        elif task_id in seen:
            errors.append(f"{where}: duplicate id {task_id!r}")
        seen.add(task_id)

        if task["status"] not in STATUSES:
            errors.append(
                f"{task_id}: status {task['status']!r} not one of {sorted(STATUSES)}"
            )
        if task["verdict"] not in VERDICTS:
            errors.append(
                f"{task_id}: verdict {task['verdict']!r} not one of {sorted(VERDICTS)}"
            )
        if not isinstance(task["notes"], str):
            errors.append(f"{task_id}: notes must be a string")
        if not isinstance(task["phase"], str):
            errors.append(f"{task_id}: phase must be a string")

        parent = task["parent"]
        if parent is not None and not isinstance(parent, str):
            errors.append(f"{task_id}: parent must be a string or null")
        parents[task_id] = parent

    for task_id, parent in parents.items():
        if parent is None:
            continue
        if parent == task_id:
            errors.append(f"{task_id}: parent cannot be itself")
        elif parent not in parents:
            errors.append(f"{task_id}: parent {parent!r} does not exist")

    for task_id in parents:
        chain = []
        current = task_id
        while current is not None and current in parents:
            if current in chain:
                errors.append(f"{task_id}: parent cycle via {current}")
                break
            chain.append(current)
            current = parents[current]

    return errors


def main():
    if not ROADMAP.exists():
        print(f"roadmap not found: {ROADMAP}")
        return 1
    try:
        data = json.loads(ROADMAP.read_text())
    except json.JSONDecodeError as exc:
        print(f"roadmap is not valid JSON: {exc}")
        return 1

    errors = validate(data)
    if errors:
        print("roadmap validation failed:")
        for error in errors:
            print(f"  - {error}")
        return 1

    done = sum(1 for task in data["tasks"] if task["status"] == "done")
    total = len(data["tasks"])
    print(f"roadmap ok: {total} tasks ({done} done)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
