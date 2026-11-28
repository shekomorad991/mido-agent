#!/usr/bin/env python3
"""mido_client.py — PC client for Mido's agent channel.

Talks to the Mido app on your phone over your private network
(Tailscale preferred, WireGuard fallback). The phone runs a small
HTTP server on port 18780 bound to its private IP only — nothing
is exposed to the public internet.

Setup:
  1. On the phone, open Mido -> Channel, turn the channel ON.
  2. Tap "Show pairing code" and read the 6-digit code.
  3. On the PC, run:  python mido_client.py pair <host> <code>
     <host> is the phone's Tailscale MagicDNS hostname or its
     private IP (e.g. galaxy-m30s or 100.86.9.19).
     Pairing grants READ scope only. For write access, approve the
     request on the phone, then run your command again.

Commands:
  pair <host> <code>   Exchange a pairing code for a session token.
  status               Show brain/server status.
  cmd "<text>"         Send a command, wait up to ~20s, then poll
                       the job until it finishes. Prints
                       "waiting for approval on the phone..." while
                       the phone waits for your tap.
  cmd "<text>" --no-wait
                       Send a command and print the job id only.
  job <id>             Show one job's status/result.
  logs                 Show the last log lines.
  logs --follow        Stream live events (SSE) until Ctrl+C.

Config (token + host) is stored at:
  Windows: %APPDATA%\\phone-agent\\config.json
  other:   ~/.config/phone-agent/config.json
The token is a session token (read 24h, write 8h). It is bound to
this PC's IP — a token from another machine will not work.

Only the Python standard library is used (urllib) — no third-party
dependencies. Python 3.8+.
"""

import json
import os
import sys
import time
import urllib.error
import urllib.request

PORT = 18780
POLL_INTERVAL_S = 1.5


def config_path():
    appdata = os.environ.get("APPDATA")
    if appdata:
        base = os.path.join(appdata, "phone-agent")
    else:
        base = os.path.join(os.path.expanduser("~"), ".config", "phone-agent")
    return os.path.join(base, "config.json")


def load_config():
    try:
        with open(config_path(), "r", encoding="utf-8") as f:
            return json.load(f)
    except (OSError, ValueError):
        return {}


def save_config(cfg):
    path = config_path()
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(cfg, f, indent=2)


def request(method, path, token=None, body=None, timeout=30):
    """One HTTP call. Returns (status_code, parsed_json_dict)."""
    cfg = load_config()
    host = cfg.get("host")
    if not host:
        print("No host saved. Run: python mido_client.py pair <host> <code>")
        sys.exit(2)
    url = "http://{}:{}{}".format(host, PORT, path)
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if data is not None:
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read() or b"{}"
            return resp.status, json.loads(raw.decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read() or b"{}"
        try:
            return e.code, json.loads(raw.decode("utf-8"))
        except ValueError:
            return e.code, {"error": "http_{}".format(e.code)}
    except urllib.error.URLError as e:
        print("Cannot reach the phone at {}: {}".format(url, e.reason))
        sys.exit(1)


def need_token():
    cfg = load_config()
    token = cfg.get("token")
    if not token:
        print("No token saved. Run: python mido_client.py pair <host> <code>")
        sys.exit(2)
    return token


def cmd_pair(host, code):
    url = "http://{}:{}/pair".format(host, PORT)
    data = json.dumps({"code": code}).encode("utf-8")
    req = urllib.request.Request(url, data=data, method="POST")
    req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        print("Pairing failed (HTTP {}): {}".format(e.code, e.read().decode("utf-8", "replace")))
        sys.exit(1)
    except urllib.error.URLError as e:
        print("Cannot reach the phone at {}: {}".format(url, e.reason))
        sys.exit(1)
    save_config({"host": host, "token": payload["token"], "scope": payload.get("scope", "read")})
    print("Paired with {} (scope: {}).".format(host, payload.get("scope", "read")))
    print("Write access needs your approval on the phone — run a write")
    print("command once and approve it there, then run it again.")


def cmd_status():
    status, payload = request("GET", "/status", token=need_token())
    if status != 200:
        print("status {}: {}".format(status, payload.get("error", payload)))
        sys.exit(1)
    print("Mido: {}".format(payload.get("mido", "?")))
    print("Brain loaded: {}".format(payload.get("brain_loaded")))
    print("Model present: {}".format(payload.get("brain_model_present")))
    print("Model: {}".format(payload.get("model_path")))
    print("Thermal severe: {}".format(payload.get("thermal_severe")))
    print("Server: {}".format(payload.get("server_address")))
    print("Channel enabled: {}".format(payload.get("channel_enabled")))


def poll_job(job_id):
    """Poll GET /jobs/{id} until a terminal state. Returns the payload."""
    while True:
        status, payload = request("GET", "/jobs/{}".format(job_id), token=need_token())
        if status != 200:
            print("job {}: {}".format(status, payload.get("error", payload)))
            sys.exit(1)
        state = payload.get("status")
        if state == "awaiting_approval":
            print("Waiting for approval on the phone... (approve or deny in the Channel screen)")
            time.sleep(POLL_INTERVAL_S)
            continue
        if state in ("done", "denied", "expired"):
            return payload
        time.sleep(POLL_INTERVAL_S)


def cmd_cmd(text, no_wait):
    status, payload = request(
        "POST", "/command", token=need_token(), body={"text": text}, timeout=35
    )
    if status == 423:
        print("Mido is busy with another task — try again in a moment.")
        sys.exit(1)
    if status not in (200, 202):
        print("command {}: {}".format(status, payload.get("error", payload)))
        if payload.get("error") == "write_scope_required":
            print("Approve write access on the phone (Channel screen), then retry.")
        sys.exit(1)
    job_id = payload.get("id")
    if no_wait:
        print("Job {} ({}). Poll with: python mido_client.py job {}".format(
            job_id, payload.get("status"), job_id))
        return
    if status == 200:
        print(payload.get("result") or "(no result)")
        return
    result = poll_job(job_id)
    print(result.get("result") or "(no result)")


def cmd_job(job_id):
    status, payload = request("GET", "/jobs/{}".format(job_id), token=need_token())
    if status != 200:
        print("job {}: {}".format(status, payload.get("error", payload)))
        sys.exit(1)
    print("Job {}: {}".format(payload.get("id"), payload.get("status")))
    print("Command: {}".format(payload.get("command")))
    if payload.get("result"):
        print("Result: {}".format(payload.get("result")))


def cmd_logs(follow):
    token = need_token()
    if not follow:
        status, payload = request("GET", "/logs", token=token)
        if status != 200:
            print("logs {}: {}".format(status, payload.get("error", payload)))
            sys.exit(1)
        for entry in payload:
            mark = "OK " if entry.get("success") else "FAIL"
            print("[{}] {} — {}".format(mark, entry.get("task"), entry.get("result")))
        return
    # Follow mode: read the SSE stream line by line until Ctrl+C.
    cfg = load_config()
    url = "http://{}:{}/events".format(cfg["host"], PORT)
    req = urllib.request.Request(url, method="GET")
    req.add_header("Authorization", "Bearer " + token)
    req.add_header("Accept", "text/event-stream")
    print("Streaming events from {} (Ctrl+C to stop)...".format(url))
    try:
        with urllib.request.urlopen(req, timeout=None) as resp:
            for raw_line in resp:
                line = raw_line.decode("utf-8", "replace").strip()
                if line.startswith("data:"):
                    print(line[5:].strip())
    except KeyboardInterrupt:
        print("\nStopped.")
    except urllib.error.URLError as e:
        print("Stream ended: {}".format(e.reason))


def usage():
    print(__doc__.split("Commands:")[0].strip())
    print("Commands:")
    print("  pair <host> <code>   Exchange a pairing code for a session token.")
    print('  status               Show brain/server status.')
    print('  cmd "<text>"         Send a command and wait for the result.')
    print('  cmd "<text>" --no-wait')
    print("                       Send a command and print the job id only.")
    print("  job <id>             Show one job's status/result.")
    print("  logs                 Show the last log lines.")
    print("  logs --follow        Stream live events (SSE) until Ctrl+C.")


def main(argv):
    if len(argv) < 2:
        usage()
        return 2
    command = argv[1]
    if command == "pair" and len(argv) == 4:
        cmd_pair(argv[2], argv[3])
        return 0
    if command == "status" and len(argv) == 2:
        cmd_status()
        return 0
    if command == "cmd" and len(argv) >= 3:
        no_wait = "--no-wait" in argv[3:]
        cmd_cmd(argv[2], no_wait)
        return 0
    if command == "job" and len(argv) == 3:
        cmd_job(argv[2])
        return 0
    if command == "logs":
        cmd_logs("--follow" in argv[2:])
        return 0
    usage()
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
