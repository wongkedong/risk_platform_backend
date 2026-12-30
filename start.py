#!/usr/bin/env python3
"""一键启动风控平台：复用/拉起 Docker 门户与数据库，并在空闲端口启动本地后端。

用法：
    python start.py                 # 一键启动并打开页面
    python start.py --port 18085    # 指定起始端口，冲突时自动顺延
    python start.py --no-browser    # 不自动打开浏览器
    python start.py --stop          # 停止本脚本启动的本地后端
"""

import argparse
import json
import os
import re
import signal
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request
import webbrowser
from pathlib import Path

ROOT = Path(__file__).resolve().parent
JAR = ROOT / "risk-app" / "target" / "risk-app-1.0.0-SNAPSHOT.jar"
ENV_FILE = ROOT / "deploy" / "docker" / ".env"
COMPOSE_FILE = ROOT / "deploy" / "docker" / "docker-compose.yml"
LOG_DIR = ROOT / "target"
STATE_FILE = LOG_DIR / "start-service.json"

DEFAULTS = {
    "MYSQL_PORT": "13306",
    "MYSQL_DATABASE": "cebrisk",
    "DB_PASSWORD": "demo",
    "CLICKHOUSE_HTTP_PORT": "18123",
    "PORTAL_PORT": "8080",
    "PLATFORM_JWT_SECRET": "risk-platform-docker-demo-jwt-secret-please-override-0123456789abcdef",
}


def load_env():
    values = dict(DEFAULTS)
    if ENV_FILE.exists():
        for raw in ENV_FILE.read_text(encoding="utf-8").splitlines():
            line = raw.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, value = line.split("=", 1)
            values[key.strip()] = value.strip()
    return values


def port_free(port):
    """同时用 connect 和 bind 探测，避免 Docker 端口映射在 Windows 下漏判。"""
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
        probe.settimeout(0.3)
        if probe.connect_ex(("127.0.0.1", port)) == 0:
            return False
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        try:
            sock.bind(("0.0.0.0", port))
            return True
        except OSError:
            return False


def find_free_port(start, attempts=50):
    for port in range(start, start + attempts):
        if port_free(port):
            return port
    raise RuntimeError(f"端口 {start}-{start + attempts - 1} 全部被占用")


def http_ok(url, timeout=1.5):
    try:
        with urllib.request.urlopen(url, timeout=timeout) as resp:
            return resp.status == 200
    except (urllib.error.URLError, OSError, ValueError):
        return False


def run(cmd, *, capture=False, check=False):
    result = subprocess.run(
        cmd,
        cwd=ROOT,
        text=True,
        encoding="utf-8",
        errors="replace",
        stdout=subprocess.PIPE if capture else None,
        stderr=subprocess.PIPE if capture else None,
    )
    if check and result.returncode != 0:
        raise RuntimeError(f"命令失败: {' '.join(cmd)}\n{result.stdout or ''}{result.stderr or ''}")
    return result


def docker_available():
    return subprocess.run(
        ["docker", "info"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
    ).returncode == 0


def docker_running_containers():
    result = run(["docker", "ps", "--format", "{{.Names}}"], capture=True)
    return set(result.stdout.splitlines()) if result.returncode == 0 else set()


def has_container(running, service):
    return any(
        name == service or name.startswith(service + "-")
        or name.endswith("-" + service) or f"-{service}-" in name
        for name in running
    )


def ensure_docker_stack(env):
    """保证数据库与门户页面可用；已运行则直接复用。"""
    if not docker_available():
        print("[WARN] Docker 不可用，跳过门户/数据库拉起（需自行提供 MySQL 与 ClickHouse）")
        return None

    running = docker_running_containers()
    if has_container(running, "risk-portal") and has_container(running, "risk-app"):
        print("[INFO] Docker 门户(risk-portal)与后端(risk-app)已在运行，直接复用")
    elif COMPOSE_FILE.exists():
        print("[INFO] 启动 Docker 门户与数据库 ...")
        run(
            [
                "docker", "compose", "-f", str(COMPOSE_FILE),
                "--env-file", str(ENV_FILE), "up", "-d",
            ],
            check=True,
        )
        running = docker_running_containers()
    else:
        print("[WARN] 未找到 compose 文件，跳过 Docker 拉起")

    if has_container(running, "risk-portal"):
        return f"http://localhost:{env['PORTAL_PORT']}"
    return None


def to_host_jdbc(url, host_port):
    """把容器内的服务名:端口替换为本机映射端口。"""
    return re.sub(r"//[^/:]+:\d+/", f"//127.0.0.1:{host_port}/", url)


def backend_env(env):
    runtime = os.environ.copy()
    runtime.update(
        {
            "DB_JDBC_URL": to_host_jdbc(env["DB_JDBC_URL"], env["MYSQL_PORT"]),
            "DB_USER": env.get("DB_USER", "root"),
            "DB_PASSWORD": env["DB_PASSWORD"],
            "PLATFORM_CLICKHOUSE_JDBC_URL": to_host_jdbc(
                env["PLATFORM_CLICKHOUSE_JDBC_URL"], env["CLICKHOUSE_HTTP_PORT"]
            ),
            "PLATFORM_JWT_SECRET": env["PLATFORM_JWT_SECRET"],
        }
    )
    return runtime


def pid_alive(pid):
    if os.name == "nt":
        result = run(["tasklist", "/FI", f"PID eq {pid}", "/NH"], capture=True)
        return str(pid) in result.stdout
    try:
        os.kill(pid, 0)
        return True
    except (OSError, ProcessLookupError):
        return False


def read_state():
    if not STATE_FILE.exists():
        return None
    try:
        state = json.loads(STATE_FILE.read_text(encoding="utf-8"))
        pid, port = int(state["pid"]), int(state["port"])
        return (pid, port) if pid_alive(pid) else None
    except (ValueError, KeyError, OSError, json.JSONDecodeError):
        return None


def stop_backend():
    state = read_state()
    if state is None:
        print("[INFO] 没有运行中的本地后端")
        STATE_FILE.unlink(missing_ok=True)
        return
    pid, _ = state
    if os.name == "nt":
        run(["taskkill", "/PID", str(pid), "/T", "/F"])
    else:
        try:
            os.kill(pid, signal.SIGTERM)
        except OSError as exc:
            print(f"[WARN] 停止进程 {pid} 失败: {exc}")
            return
    STATE_FILE.unlink(missing_ok=True)
    print(f"[INFO] 已停止本地后端 (PID {pid} 及其子进程)")


def launch_backend(port, env):
    LOG_DIR.mkdir(parents=True, exist_ok=True)
    log_path = LOG_DIR / f"start-service-{port}.log"
    cmd = [
        "java",
        "-Dloader.path=./ext",
        "-jar", str(JAR),
        "--spring.profiles.active=docker",
        f"--server.port={port}",
        "--app.role=all",
        "--jxdatamid.infra.mode=light",
        "--management.health.db.enabled=false",
    ]
    flags = subprocess.DETACHED_PROCESS | subprocess.CREATE_NEW_PROCESS_GROUP if os.name == "nt" else 0
    with log_path.open("ab") as log:
        proc = subprocess.Popen(
            cmd,
            cwd=ROOT,
            env=backend_env(env),
            stdout=log,
            stderr=subprocess.STDOUT,
            creationflags=flags,
        )
    STATE_FILE.write_text(json.dumps({"pid": proc.pid, "port": port}), encoding="utf-8")
    print(f"[INFO] 本地后端已拉起: PID {proc.pid}, 端口 {port}, 日志 {log_path}")
    return log_path


def wait_health(port, log_path, timeout=90):
    url = f"http://127.0.0.1:{port}/actuator/health"
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if http_ok(url, timeout=1.0):
            print(f"[INFO] 后端健康检查通过: {url}")
            return True
        if read_state() is None:
            break
        time.sleep(1)
    print(f"[ERROR] 后端 {port} 启动超时或已退出，日志尾部：")
    if log_path.exists():
        lines = log_path.read_text(encoding="utf-8", errors="replace").splitlines()
        print("\n".join(lines[-30:]))
    return False


def main():
    parser = argparse.ArgumentParser(description="一键启动风控平台服务")
    parser.add_argument("--port", type=int, default=18081, help="本地后端起始端口（冲突自动顺延，默认 18081）")
    parser.add_argument("--no-browser", action="store_true", help="不自动打开浏览器")
    parser.add_argument("--stop", action="store_true", help="停止本脚本启动的本地后端")
    args = parser.parse_args()

    if args.stop:
        stop_backend()
        return 0

    env = load_env()
    portal_url = ensure_docker_stack(env)

    if not JAR.exists():
        print(f"[ERROR] 未找到后端包 {JAR}，请先执行 mvn clean package")
        return 1

    state = read_state()
    if state is not None and http_ok(f"http://127.0.0.1:{state[1]}/actuator/health"):
        port = state[1]
        print(f"[INFO] 复用已启动的本地后端: PID {state[0]}, 端口 {port}")
    else:
        STATE_FILE.unlink(missing_ok=True)
        port = find_free_port(args.port)
        log_path = launch_backend(port, env)
        if not wait_health(port, log_path):
            return 1

    print("\n===== 服务已就绪 =====")
    print(f"本地后端 : http://localhost:{port}/actuator/health")
    if portal_url:
        print(f"门户页面 : {portal_url}")
        if http_ok(portal_url):
            print("演示账号 : padmin / Admin@12345（登录需图形验证码）")
            if not args.no_browser:
                webbrowser.open(portal_url)
    else:
        print("[WARN] 门户未运行，仅启动了本地后端")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (RuntimeError, subprocess.CalledProcessError) as exc:
        print(f"[ERROR] {exc}")
        sys.exit(1)
