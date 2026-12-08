#!/usr/bin/env python3
"""Validate docs/tasks.json.

Fails with a readable message when the task file is malformed: missing or
unknown fields, unknown statuses or priorities, non-kebab ids/features,
duplicate ids, dangling parents, or parent cycles.
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TASKS = ROOT / "docs" / "tasks.json"

REQUIRED = ("id", "title", "status", "priority", "feature", "parent", "notes")
STATUSES = {"done", "in_progress", "todo", "blocked"}
PRIORITIES = {"high", "medium", "low", "optional"}
ALLOWED = set(REQUIRED)
ID_PATTERN = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")


def validate(data):
    errors = []
    if not isinstance(data, dict):
        return ["top level must be an object"]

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

        unknown = sorted(set(task) - ALLOWED)
        if unknown:
            errors.append(f"{where}: unknown fields {', '.join(unknown)}")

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

        title = task["title"]
        if not isinstance(title, str) or not title.strip():
            errors.append(f"{task_id}: title must be a non-empty string")

        status = task["status"]
        if not isinstance(status, str) or status not in STATUSES:
            errors.append(f"{task_id}: status {status!r} not one of {sorted(STATUSES)}")

        priority = task["priority"]
        if not isinstance(priority, str) or priority not in PRIORITIES:
            errors.append(
                f"{task_id}: priority {priority!r} not one of {sorted(PRIORITIES)}"
            )

        feature = task["feature"]
        if not isinstance(feature, str) or not ID_PATTERN.match(feature):
            errors.append(f"{task_id}: feature {feature!r} must be kebab-case")

        if not isinstance(task["notes"], str):
            errors.append(f"{task_id}: notes must be a string")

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
    if not TASKS.exists():
        print(f"tasks file not found: {TASKS}")
        return 1
    try:
        data = json.loads(TASKS.read_text())
    except json.JSONDecodeError as exc:
        print(f"tasks file is not valid JSON: {exc}")
        return 1

    errors = validate(data)
    if errors:
        print("task validation failed:")
        for error in errors:
            print(f"  - {error}")
        return 1

    done = sum(1 for task in data["tasks"] if task["status"] == "done")
    total = len(data["tasks"])
    print(f"tasks ok: {total} tasks ({done} done)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
