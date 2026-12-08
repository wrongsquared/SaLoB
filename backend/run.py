#!/usr/bin/env python3
"""Run the four SaLoB backend services in terminal windows.

Use --seed to start user-service and food-service with
SPRING_PROFILES_ACTIVE=seed, which enables their seed data runners.
Run with --help for options.
"""

import argparse
import os
import platform
import shutil
import subprocess
import time

BACKEND_DIR = os.path.dirname(os.path.abspath(__file__))

all_services = [
    {
        "name": "Food Service",
        "path": os.path.join(BACKEND_DIR, "services", "food-service"),
    },
    {
        "name": "User Service",
        "path": os.path.join(BACKEND_DIR, "services", "user-service"),
    },
    {"name": "AI Service", "path": os.path.join(BACKEND_DIR, "services", "ai-service")},
    {
        "name": "API Gateway",
        "path": os.path.join(BACKEND_DIR, "services", "api-gateway"),
    },
]

# Only the seeding services read the seed profile.
SEED_SERVICES = {"Food Service", "User Service"}


def get_linux_terminal_command(name, cmd):
    """Detects available terminal and returns the command to open it."""
    # 1. Try Alacritty (with Zsh)
    if shutil.which("alacritty"):
        # -T is title, -e is the command
        # We wrap in zsh -c and then 'zsh' to keep the window open after gradle stops
        return ["alacritty", "-T", name, "-e", "zsh", "-c", f"{cmd}; zsh"]

    # 2. Try Gnome Terminal (Fallback)
    if shutil.which("gnome-terminal"):
        return ["gnome-terminal", "--title", name, "--", "zsh", "-c", f"{cmd}; zsh"]

    # 3. Last Resort
    return ["xterm", "-title", name, "-e", f"{cmd}; bash"]


def boot_command(service, seed):
    """Return the shell snippet that starts one service."""
    script_name = "gradlew.bat" if platform.system() == "Windows" else "./gradlew"
    command = f"{script_name} bootRun"

    if seed and service["name"] in SEED_SERVICES:
        if platform.system() == "Windows":
            command = f"set SPRING_PROFILES_ACTIVE=seed&& {command}"
        else:
            command = f"SPRING_PROFILES_ACTIVE=seed {command}"

    return command


def run_service(service, seed):
    os_type = platform.system()
    path = os.path.abspath(service["path"])
    name = service["name"]
    command = boot_command(service, seed)

    print(f"--- Launching {name} ---")

    if os_type == "Windows":
        subprocess.Popen(
            f'start cmd /k "title {name} && cd /d {path} && {command}"', shell=True
        )

    elif os_type == "Linux":
        term_cmd = get_linux_terminal_command(name, f"cd {path} && {command}")
        subprocess.Popen(term_cmd)

    elif os_type == "Darwin":  # Mac
        script = f'tell application "Terminal" to do script "cd {path} && {command}"'
        subprocess.Popen(["osascript", "-e", script])


def main():
    parser = argparse.ArgumentParser(
        description="Run SaLoB backend services in terminals"
    )
    parser.add_argument(
        "--seed",
        action="store_true",
        help="Start user-service and food-service with the seed profile",
    )
    args = parser.parse_args()

    for service in all_services:
        run_service(service, args.seed)
        time.sleep(0.333)  # Small gap so the CPU doesn't spike to 100% instantly


if __name__ == "__main__":
    main()
