# 🔗 Mido Agent Communication Channel

> **Design document — Phase 3.** One secure channel for *any* agent to talk to Mido:
> Dan (cloud), a local agent on another device, or a tool on your PC.
> Read and write access to the brain, commands, routines and help — with
> permissions, pairing and approval built in, not bolted on.

---

## 1. Why a channel at all?

Mido is 100% local-first: it executes on the phone by default and only
escalates when a task needs a decision or hard reasoning. But "local-first"
does not mean "alone":

- **Mido sometimes needs a bigger brain.** A 1.5B model on a Galaxy M30s
  cannot do everything. When it is stuck, it should be able to ask — and
  the answer should come back with a **distilled lesson** it saves, so it
  won't need to ask again.
- **You sometimes want to command it from your PC.** Typing a long routine
  description on a keyboard is easier than on the phone — and a PC tool
  (or Dan) should be able to send Mido a command and get the result back.
- **Other agents should be able to help, not take over.** The channel is
  for *consultation and commands you approved* — never remote control.

**Design rule:** the channel is a *door with a lock and a logbook*, not an
open window. It is **off by default**. Nothing listens on the phone until
you turn it on and pair a device.

---

## 2. Transports — how devices reach each other

No public internet. No open ports. No cloud relay. Two private networks,
one preferred, one fallback:

| Transport | Status | How it works | Use when |
|---|---|---|---|
| **Tailscale** ⭐ (preferred) | ✅ Working | Phone, PC and Dan's VM are on the same tailnet with stable private IPs (`100.x.x.x`). Traffic is encrypted end-to-end (WireGuard under the hood). No port forwarding, no DDNS. Works on home Wi-Fi **or** mobile data, anywhere. | Always — this is the default. |
| **WireGuard (DanHub)** (fallback) | ✅ Working (local handshake verified) | Private WireGuard hub on the PC (`10.6.0.1/24`); phone is a peer (`10.6.0.2/32`). Needs the router port-forward (UDP 51820) and DDNS when the public IP changes. | When Tailscale is down or unavailable. |
| **USB (`adb reverse`)** (last resort) | Available | PC maps a phone-local port to a PC port over USB. No network at all. | No Wi-Fi and no VPN — phone plugged into the PC. |

**Why Tailscale is the recommended method:** it is the only transport that
works everywhere with zero network configuration — the phone and the PC just
find each other by their tailnet IPs, the connection is encrypted, and
nothing is exposed to the public internet. WireGuard is the independent
fallback for when you don't want to depend on Tailscale's coordination
servers. `adb reverse` is the offline fallback for a wired desk setup.

> The phone now runs the channel server (Ktor CIO 2.3.12, port 18780,
> bound to the private IP only) — see §4 and §10. The networks above
> are already joined and verified.

---

## 3. Permission model — read vs. write

Two scopes. Read is safe to grant broadly; write is always gated.

| Scope | What it allows | Who can grant it | Approval needed |
|---|---|---|---|
| **Read** | Brain status (loaded model, threads, tok/s), recent logs, routine list, current screen state (on demand only — screenshots are sent only when the agent asks for one, or before an irreversible action) | You, at pairing time | Once per session |
| **Write** | Execute a command, save a routine, save a lesson, load/free a model, offer help | You, at pairing time **and** per action | **Per session + per irreversible action** |

**Hard rules (never bypassed):**

- ✋ **Irreversible actions** (send a message, delete files, pay, publish)
  always wait for **your explicit approval on the phone** — even from a
  paired, write-authorized device. No exception.
- 🛡️ **System files are off limits, always** — the channel cannot read,
  write or delete anything under `/system` or `/vendor`, rooted or not
  (see the README's system-files protection section).
- 🐚 **No raw shell.** The channel exposes whitelisted actions only
  (execute a *command*, not a *shell*). There is no endpoint that runs
  arbitrary shell text.
- 🔇 **No silent writes.** Every write is logged (who, what, when,
  result) and visible in the app's log tab.
- 🔌 **Kill switch.** Ending the session (or toggling the channel off)
  cuts access immediately — in-flight requests are dropped, tokens die.

---

## 4. The phone side — a small local server

Mido runs a minimal embedded HTTP server (**Ktor CIO 2.3.12**, implemented
in `channel/ChannelServer.kt`) that listens **only on the private-network
interface** (Tailscale/WireGuard IP) on port **`18780`** — never on a public
interface, never on `0.0.0.0`, never falling back silently to another
address. Loopback (`127.0.0.1`) is allowed only when the explicit "USB mode"
toggle in the app is ON.

### Endpoints

| Endpoint | Method | Scope | What it does |
|---|---|---|---|
| `/status` | GET | Read | Brain state: model loaded?, threads, last benchmark, battery, uptime. |
| `/command` | POST | Write | Execute one command (same as typing it in the app). Body: `{ "text": "…", "source": "pc" \| "agent", "idempotency_key": "…" }`. Returns the result line + log id. |
| `/routines` | GET | Read | List saved routines (names + descriptions, no internals). |
| `/routines` | POST | Write | Save a routine (after the approval UI on the phone confirms it). |
| `/brain/ask` | POST | Write | Ask the brain a question directly (free-form generate). Returns text. Rate-limited. |
| `/brain/model` | POST | Write | Load or free a model file (path must be inside Downloads or the app dir). |
| `/escalate` | POST | Write | Structured escalation packet (see §6). Returns a decision **and** a lesson. |
| `/help` | POST | Write | Offer help: a routine template, a reply draft, a fact. Saved only after your approval. |
| `/logs` | GET | Read | Recent log lines (no message content in release builds). |

All endpoints require the session token (§5) in the `Authorization` header.
Unknown endpoints return 404. The server never binds to `0.0.0.0`.

---

## 5. Pairing & authentication

Mirroring the Dan Remote helper-session design that already works:

1. **You turn the channel on** in Mido's settings. Mido shows a
   **6-digit one-time pairing code** (10-minute expiry, rotating).
2. **The other side presents the code** (typed in the PC client, or sent
   by the agent). Mido verifies it and issues a **session token**.
3. **Mutual verification:** each side requests the other's identifier
   (device name + account) before the session is trusted.
4. **Scopes are chosen at pairing:** read-only, or read+write.
5. **Session end = access end.** Closing the session (from either side)
   revokes the token immediately. A new session needs a new code.

Tokens are random, single-use per session, and never stored in Git, logs
or chat. There is no permanent password and no "remember this device
forever" — trust is per session, by your choice.

---

## 6. Message formats

### 6.1 Escalation packet (agent → Mido → agent)

When a local agent (or Mido itself) is stuck, it sends:

```json
{
  "task": "open the first Gmail message and summarize it",
  "screen_state": "<accessibility tree, compressed>",
  "tried": ["opened Gmail", "waited for list"],
  "stuck_at": "message list is empty after 10s",
  "decision_needed": "wait longer, or report that the inbox is empty?",
  "screenshot": "<base64, only when requested or before an irreversible step>"
}
```

The answering agent replies with **two things**:

```json
{
  "decision": "Poll the list for 5 more seconds; if still empty, report the inbox is empty — do not invent a message.",
  "lesson": "Gmail's list can take >10s to load on a slow connection; poll until ≥1 child or timeout, never assume empty on first read."
}
```

Mido saves the **lesson** to local memory (Room `lessons` table) so the
next identical situation is handled without asking. Escalations shrink
over time as the local memory grows — that is the whole point.

### 6.2 Command packet (PC → phone)

```json
{
  "text": "افتح الجيميل",
  "source": "pc",
  "idempotency_key": "550e8400-e29b-41d4-a716-446655440000"
}
```

Response:

```json
{
  "status": "done",
  "result": "خلصت — الجيميل مفتوح على صندوق الوارد",
  "log_id": 42,
  "needs_approval": false
}
```

If the command needs approval (irreversible), the response is
`{ "status": "waiting_approval", ... }` and nothing executes until you
approve it on the phone. The `idempotency_key` prevents double execution
if the PC retries.

---

## 7. Commands from the computer — the suitable method

**Recommended: Tailscale + `POST /command`.** Concretely:

1. Both devices on the tailnet (Tailscale running on PC and phone).
2. Channel on in Mido, PC paired with the 6-digit code.
3. The PC client (a small CLI, or the Dan Remote app) sends:
   `POST http://<phone-tailnet-ip>:18780/command` with the token and the
   command text.
4. Mido executes it exactly as if you typed it, and the PC gets the
   result line back.

**Why not the alternatives?**

- *ADB from the PC* can already run shell/install/logcat — but it is a
  developer tool, not a command channel: it has no permission model, no
  approval flow, no lesson saving, and it cannot be used by another
  agent. Use ADB for debugging, not for commanding Mido.
- *WhatsApp relay* works anywhere, but it is slow, text-only, and every
  message passes through a third-party service. Keep it as an emergency
  fallback only.
- *A public server / cloud relay* is out of the question: Mido's data
  never leaves your devices.

---

## 8. What the channel must never do

- ❌ Expose anything to the public internet (no public IP, no open port).
- ❌ Run a raw shell or arbitrary shell text.
- ❌ Read, write or delete system files — rooted or not.
- ❌ Act without pairing, or after a session ended.
- ❌ Send message content, passwords or tokens in logs or chat.
- ❌ Let one agent silently reconfigure another agent's permissions.

---

## 9. Implementation plan (Phase 3)

1. **Phone listener** — embedded HTTP server + token auth + the 8
   endpoints above + approval UI for write actions + kill switch.
2. **PC client** — tiny CLI (`mido send "…"`, `mido status`) + a tab in
   the Dan Remote app; Tailscale first, WireGuard fallback, `adb reverse`
   offline fallback.
3. **Escalation flow** — packet builder on the phone side, lesson saving
   into Room, and the reply contract in §6.1.
4. **Tests** — pairing (wrong code rejected), read scope cannot write,
   write scope still needs approval for irreversible actions, session end
   revokes immediately, server binds only to the private interface.

---

## 10. Status

**✅ Implemented (v0.2.0, 28 Nov 2026) — CI verification pending, no
phone-side live test yet.**

- ✅ Ktor CIO 2.3.12 server on port 18780, bound to the private IP only
  (Tailscale `100.64.0.0/10` first, WireGuard `10.6.0.0/24` second,
  loopback only in USB mode); rebinds on network changes; stops + shows
  "server offline" in the notification when no private address exists.
- ✅ All endpoints: `POST /pair`, `GET /status`, `POST /command`
  (200 within ~20s / 202 + job id / 423 when busy),
  `GET /jobs/{id}`, `GET/POST /routines`, `POST /brain/ask`
  (same single TaskRunner slot as commands; 503 on severe thermal),
  `POST /brain/model` (filename only, canonical-path check inside the
  app's `models/` directory), `POST /escalate`, `POST /help`,
  `GET /logs` (tokens redacted), `GET /events` (SSE via
  `respondTextWriter`, no Ktor 3 SSE plugin).
- ✅ Auth: 32-byte SecureRandom tokens (Bearer header only), hash-only
  storage in Room (`channel_tokens`), 6-digit single-use pairing code
  (10-minute expiry, 5 failed attempts invalidate it, compared with
  `MessageDigest.isEqual`), pairing grants READ only, write scope needs a
  phone-side approval tap; read tokens 24h, write tokens 8h, each bound
  to its source IP.
- ✅ Approval: enforced **inside** TaskRunner (not the HTTP layer) —
  irreversible actions from the channel wait up to 120s for a phone tap
  while the TaskRunner slot stays held; auto-deny on timeout; the client
  polls `GET /jobs/{id}` (`awaiting_approval` / `running` / `done` /
  `denied` / `expired`).
- ✅ Security: 256 KB body cap (Content-Length check + enforced while
  reading), request timeouts, generic 500s (never stack traces), tokens
  never in URLs, Authorization redacted in logs and `/logs` output.
- ✅ UI: Channel screen in the Settings tab (ON/OFF toggle default OFF,
  IP + port + status, Pair screen, USB-mode toggle with warning, pending
  approvals with approve/deny) + a Channel card on the main tab.
- ✅ PC client: `tools/mido_client.py` (urllib only) — `pair`, `status`,
  `cmd`, `job`, `logs [--follow]`.
- ✅ Release signing from GitHub Secrets only; release job runs on `v*`
  tags and deletes the keystore with `if: always()`.

**Known limits (still open):**
- No live test on the phone yet — the build is verified by CI only
  (the VM has no Android SDK). Pairing, approval flow, rebind and the
  release APK still need a real-device run.
- `/escalate` returns the *approved* decision + lesson only after the
  phone-side review; the reply contract in §6.1 assumes the reviewer
  supplies or approves the proposal.
- `/brain/model` accepts files only from the app's internal `models/`
  directory — the Downloads model (`Qwen2.5-1.5B`) must be copied there
  first (a file-picker for this is still missing).
- The design doc's §5 step 3 ("mutual verification") is implemented as
  device-name/IP binding at pairing, not as a separate handshake.
