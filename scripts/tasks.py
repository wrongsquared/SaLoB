#!/usr/bin/env python3
"""Manage docs/tasks.json.

The task list is command-managed so agents do not need to read or edit the JSON
directly. Tasks are grouped by `feature`; list with `--feature <name>` (or
`features` to discover categories) so a fetch only loads what is relevant.
Finished tasks should be removed, not kept as "done" entries.

Run with --help for the list, show, add, update, remove, prune-done, features
and validate subcommands.
"""

import argparse
import json
import re
import sys
from datetime import date

from validate_tasks import PRIORITIES, STATUSES, TASKS, validate

DEFAULT_STATUS = "todo"
DEFAULT_PRIORITY = "medium"


def load():
    if not TASKS.exists():
        raise SystemExit(f"tasks file not found: {TASKS}")
    try:
        data = json.loads(TASKS.read_text())
    except json.JSONDecodeError as exc:
        raise SystemExit(f"tasks file is not valid JSON: {exc}")
    return data


def save(data):
    errors = validate(data)
    if errors:
        raise SystemExit(
            "refusing to write invalid task list:\n"
            + "\n".join(f"  - {e}" for e in errors)
        )
    data["updated"] = date.today().isoformat()
    payload = json.dumps(data, indent=2) + "\n"
    tmp = TASKS.with_name(TASKS.name + ".tmp")
    tmp.write_text(payload)
    tmp.replace(TASKS)


def slugify(title):
    slug = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    return slug or "task"


def unique_id(data, base):
    existing = {task["id"] for task in data["tasks"]}
    if base not in existing:
        return base
    suffix = 2
    while f"{base}-{suffix}" in existing:
        suffix += 1
    return f"{base}-{suffix}"


def find(data, task_id):
    for task in data["tasks"]:
        if task["id"] == task_id:
            return task
    raise SystemExit(f"no such task: {task_id}")


def list_tasks(data, status, priority, feature, include_done):
    tasks = data["tasks"]
    if not include_done:
        tasks = [task for task in tasks if task["status"] != "done"]
    if status:
        tasks = [task for task in tasks if task["status"] == status]
    if priority:
        tasks = [task for task in tasks if task["priority"] == priority]
    if feature:
        tasks = [task for task in tasks if task["feature"] == feature]

    if not tasks:
        print("no matching tasks")
        return

    id_width = max(len("id"), *(len(task["id"]) for task in tasks))
    feature_width = max(len("feature"), *(len(task["feature"]) for task in tasks))
    print(
        f"{'id':<{id_width}}  {'status':<11}  {'priority':<8}  "
        f"{'feature':<{feature_width}}  title"
    )
    for task in tasks:
        print(
            f"{task['id']:<{id_width}}  {task['status']:<11}  "
            f"{task['priority']:<8}  {task['feature']:<{feature_width}}  "
            f"{task['title']}"
        )


def cmd_list(args):
    list_tasks(load(), args.status, args.priority, args.feature, args.all)


def cmd_show(args):
    print(json.dumps(find(load(), args.id), indent=2))


def cmd_features(args):
    data = load()
    rows = {}
    for task in data["tasks"]:
        counts = rows.setdefault(task["feature"], {status: 0 for status in STATUSES})
        counts[task["status"]] += 1

    if not rows:
        print("no features")
        return

    width = max(len("feature"), *(len(feature) for feature in rows))
    print(
        f"{'feature':<{width}}  {'todo':>4}  {'in_progress':>11}  "
        f"{'blocked':>7}  {'done':>4}  {'total':>5}"
    )
    for feature in sorted(rows):
        counts = rows[feature]
        print(
            f"{feature:<{width}}  {counts['todo']:>4}  "
            f"{counts['in_progress']:>11}  {counts['blocked']:>7}  "
            f"{counts['done']:>4}  {sum(counts.values()):>5}"
        )


def cmd_add(args):
    data = load()
    title = " ".join(args.title).strip()
    if not title:
        raise SystemExit("title is required")
    task_id = args.id or unique_id(data, slugify(title))
    if any(task["id"] == task_id for task in data["tasks"]):
        raise SystemExit(f"task already exists: {task_id}")
    if args.parent and not any(task["id"] == args.parent for task in data["tasks"]):
        raise SystemExit(f"parent does not exist: {args.parent}")

    data["tasks"].append(
        {
            "id": task_id,
            "title": title,
            "status": args.status,
            "priority": args.priority,
            "feature": args.feature,
            "parent": args.parent,
            "notes": args.notes or "",
        }
    )
    save(data)
    print(f"added {task_id}: {title} [{args.feature}/{args.priority}]")


def cmd_update(args):
    data = load()
    task = find(data, args.id)
    if args.title:
        task["title"] = " ".join(args.title)
    if args.status:
        task["status"] = args.status
    if args.priority:
        task["priority"] = args.priority
    if args.feature:
        task["feature"] = args.feature
    if args.parent is not None:
        if args.parent and not any(
            candidate["id"] == args.parent for candidate in data["tasks"]
        ):
            raise SystemExit(f"parent does not exist: {args.parent}")
        task["parent"] = args.parent or None
    if args.notes is not None:
        task["notes"] = args.notes
    save(data)
    print(f"updated {args.id}")


def detach_children(data, removed_ids):
    for task in data["tasks"]:
        if task["parent"] in removed_ids:
            task["parent"] = None


def cmd_remove(args):
    data = load()
    task = find(data, args.id)
    data["tasks"] = [
        candidate for candidate in data["tasks"] if candidate["id"] != task["id"]
    ]
    detach_children(data, {task["id"]})
    save(data)
    print(f"removed {task['id']}: {task['title']}")


def cmd_prune_done(args):
    data = load()
    removed = {task["id"] for task in data["tasks"] if task["status"] == "done"}
    data["tasks"] = [task for task in data["tasks"] if task["status"] != "done"]
    detach_children(data, removed)
    save(data)
    if removed:
        print(f"removed {len(removed)} done task(s): {', '.join(sorted(removed))}")
    else:
        print("no done tasks")


def cmd_validate(args):
    errors = validate(load())
    if errors:
        raise SystemExit("task list invalid:\n" + "\n".join(f"  - {e}" for e in errors))
    print("tasks ok")


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    p = sub.add_parser("list", help="list active tasks by default")
    p.add_argument("--status", choices=sorted(STATUSES))
    p.add_argument("--priority", choices=sorted(PRIORITIES))
    p.add_argument("--feature", help="only tasks in this feature category")
    p.add_argument("--all", action="store_true", help="include done tasks")
    p.set_defaults(func=cmd_list)

    p = sub.add_parser("features", help="list feature categories with task counts")
    p.set_defaults(func=cmd_features)

    p = sub.add_parser("show", help="show one task as JSON")
    p.add_argument("id")
    p.set_defaults(func=cmd_show)

    p = sub.add_parser("add", help="add a task")
    p.add_argument("title", nargs="+")
    p.add_argument("--id")
    p.add_argument("--status", choices=sorted(STATUSES), default=DEFAULT_STATUS)
    p.add_argument("--priority", choices=sorted(PRIORITIES), default=DEFAULT_PRIORITY)
    p.add_argument("--feature", required=True, help="feature category (kebab-case)")
    p.add_argument("--parent")
    p.add_argument("--notes")
    p.set_defaults(func=cmd_add)

    p = sub.add_parser("update", help="update a task")
    p.add_argument("id")
    p.add_argument("--title", nargs="+")
    p.add_argument("--status", choices=sorted(STATUSES))
    p.add_argument("--priority", choices=sorted(PRIORITIES))
    p.add_argument("--feature")
    p.add_argument("--parent")
    p.add_argument("--notes")
    p.set_defaults(func=cmd_update)

    p = sub.add_parser("remove", help="delete a task")
    p.add_argument("id")
    p.set_defaults(func=cmd_remove)

    p = sub.add_parser("prune-done", help="delete every done task")
    p.set_defaults(func=cmd_prune_done)

    p = sub.add_parser("validate", help="validate the task list")
    p.set_defaults(func=cmd_validate)

    return parser


def main():
    args = build_parser().parse_args()
    args.func(args)
    return 0


if __name__ == "__main__":
    sys.exit(main())
