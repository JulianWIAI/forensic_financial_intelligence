"""
app_launcher.py — Root entry point for the Predictive Variance Analysis Tool.

Detects the host OS and starts both services:
  1. Java Spring Boot backend  (via Maven wrapper)
  2. Python FastAPI AI microservice  (via the ai_service/.venv interpreter)

Usage:
    python app_launcher.py

Prerequisites:
    The virtual environment must exist before running this script.
    Create it once with:
        python -m venv ai_service/.venv
        ai_service/.venv/Scripts/pip install -r ai_service/requirements.txt   # Windows
        ai_service/.venv/bin/pip  install -r ai_service/requirements.txt      # Mac/Linux
"""

import platform
import subprocess
import shutil
import sys
import os
import time
import signal
import threading

# ── Configuration ────────────────────────────────────────────────────────────

BACKEND_DIR    = os.path.join(os.path.dirname(__file__), "backend")
AI_SERVICE_DIR = os.path.join(os.path.dirname(__file__), "ai_service")

# The venv lives inside ai_service/ next to requirements.txt
VENV_DIR = os.path.join(AI_SERVICE_DIR, ".venv")

# Ports used by both services
JAVA_PORT   = 8080
PYTHON_PORT = 8000

# ── OS-aware path helpers ─────────────────────────────────────────────────────

def get_mvn_command() -> list[str]:
    """Return the platform-appropriate Maven wrapper command."""
    if platform.system() == "Windows":
        return ["mvnw.cmd", "spring-boot:run"]
    else:
        return ["./mvnw", "spring-boot:run"]


def resolve_java_home() -> str | None:
    """
    Return the JAVA_HOME path for a JDK 17+ installation, or None if one
    is already set in the environment.

    Resolution order (Windows):
      1. JAVA_HOME already in the environment → use it as-is.
      2. VS Code Red Hat Java extension's bundled Temurin 21 JDK.

    The wrapper scripts perform the same search independently, but resolving
    here lets the launcher print a clear message and pass JAVA_HOME explicitly
    to the subprocess environment so Maven sees it regardless of shell state.
    """
    if os.environ.get("JAVA_HOME"):
        return None  # already set — do not override

    if platform.system() == "Windows":
        # The VS Code Red Hat Java extension ships a full Temurin JDK
        vscode_jdk = os.path.join(
            os.path.expanduser("~"),
            ".vscode", "extensions",
            "redhat.java-1.55.0-win32-x64",
            "jre", "21.0.11-win32-x86_64",
        )
        if os.path.isfile(os.path.join(vscode_jdk, "bin", "javac.exe")):
            return vscode_jdk

    # On Mac/Linux the wrapper script handles discovery via /usr/libexec/java_home
    return None


def get_venv_python() -> str:
    """
    Return the absolute path to the Python interpreter inside the project venv.

    The Scripts/ vs bin/ layout is a Python packaging convention:
      Windows  →  .venv/Scripts/python.exe
      Mac/Linux →  .venv/bin/python

    Exits with a clear error message if the venv has not been created yet,
    so the developer gets actionable guidance rather than a cryptic ImportError.
    """
    if platform.system() == "Windows":
        python_path = os.path.join(VENV_DIR, "Scripts", "python.exe")
    else:
        python_path = os.path.join(VENV_DIR, "bin", "python")

    if not os.path.isfile(python_path):
        print("[Launcher] ERROR: Virtual environment not found.")
        print(f"           Expected interpreter at: {python_path}")
        print()
        print("           Create it with:")
        print(f"             python -m venv \"{VENV_DIR}\"")
        if platform.system() == "Windows":
            print(f"             \"{os.path.join(VENV_DIR, 'Scripts', 'pip')}\" "
                  f"install -r \"{os.path.join(AI_SERVICE_DIR, 'requirements.txt')}\"")
        else:
            print(f"             \"{os.path.join(VENV_DIR, 'bin', 'pip')}\" "
                  f"install -r \"{os.path.join(AI_SERVICE_DIR, 'requirements.txt')}\"")
        sys.exit(1)

    return python_path


# ── Process launchers ─────────────────────────────────────────────────────────

def start_java_backend() -> subprocess.Popen:
    """
    Launch the Spring Boot backend using the Maven wrapper.

    If JAVA_HOME is not already set in the environment, the launcher
    resolves a suitable JDK (Temurin 21 bundled with VS Code on Windows)
    and injects it into the subprocess environment so mvnw.cmd can find
    the Java compiler without requiring a manual JAVA_HOME export.

    Returns the subprocess handle so the caller can terminate it on shutdown.
    """
    print("[Launcher] Starting Java Spring Boot backend on port", JAVA_PORT)
    mvn_cmd = get_mvn_command()

    # Build the child-process environment with JAVA_HOME resolved if needed
    env = os.environ.copy()
    java_home = resolve_java_home()
    if java_home:
        env["JAVA_HOME"] = java_home
        print(f"[Launcher] JAVA_HOME -> {java_home}")

    proc = subprocess.Popen(
        mvn_cmd,
        cwd=BACKEND_DIR,
        stdout=sys.stdout,
        stderr=sys.stderr,
        env=env,
        # shell=True is required on Windows to resolve .cmd file extensions
        shell=(platform.system() == "Windows"),
    )
    return proc


def start_python_ai_service() -> subprocess.Popen:
    """
    Launch the FastAPI AI microservice using the venv's uvicorn.

    Uses the venv interpreter directly (not sys.executable) so the launcher
    works regardless of which Python is active in the calling shell — no
    manual 'activate' step required.
    """
    venv_python = get_venv_python()
    print("[Launcher] Starting Python FastAPI AI service on port", PYTHON_PORT)
    print(f"[Launcher] Using interpreter: {venv_python}")

    proc = subprocess.Popen(
        [
            venv_python,        # venv interpreter — has fastapi, uvicorn, sklearn etc.
            "-m", "uvicorn",
            "main:app",
            "--host", "0.0.0.0",
            "--port", str(PYTHON_PORT),
            "--reload",         # hot-reload on source changes during development
        ],
        cwd=AI_SERVICE_DIR,
        stdout=sys.stdout,
        stderr=sys.stderr,
    )
    return proc


# ── Graceful shutdown ─────────────────────────────────────────────────────────

def shutdown(processes: list[subprocess.Popen], *_) -> None:
    """Terminate all child processes when the launcher is interrupted."""
    print("\n[Launcher] Shutting down all services …")
    for proc in processes:
        proc.terminate()
    sys.exit(0)


# ── Health-check hint ─────────────────────────────────────────────────────────

def print_startup_hints() -> None:
    """Print endpoint URLs after both services have had time to start."""
    time.sleep(15)  # allow both services to complete their startup sequence
    print("\n" + "=" * 60)
    print("  Predictive Variance Analysis Tool — Services Ready")
    print("=" * 60)
    print(f"  Java  REST API : http://localhost:{JAVA_PORT}/api")
    print(f"  Python AI API  : http://localhost:{PYTHON_PORT}/docs")
    print("=" * 60 + "\n")


# ── Entry point ───────────────────────────────────────────────────────────────

def main() -> None:
    print("=" * 60)
    print("  PVA Tool — Launcher")
    print(f"  Detected OS: {platform.system()} {platform.release()}")
    print("=" * 60)

    # Verify required directories exist before launching
    for path, label in [(BACKEND_DIR, "backend"), (AI_SERVICE_DIR, "ai_service")]:
        if not os.path.isdir(path):
            print(f"[Launcher] ERROR: '{label}' directory not found at {path}")
            sys.exit(1)

    java_proc   = start_java_backend()
    python_proc = start_python_ai_service()

    processes = [java_proc, python_proc]

    # Register SIGINT / SIGTERM handlers so Ctrl-C cleanly stops both services
    signal.signal(signal.SIGINT,  lambda *a: shutdown(processes))
    signal.signal(signal.SIGTERM, lambda *a: shutdown(processes))

    # Print startup hints in a background thread so the log streams are not blocked
    threading.Thread(target=print_startup_hints, daemon=True).start()

    # Block until either child process exits unexpectedly
    while True:
        for proc in processes:
            if proc.poll() is not None:
                print(f"[Launcher] A service exited with code {proc.returncode}. Stopping all.")
                shutdown(processes)
        time.sleep(2)


if __name__ == "__main__":
    main()
