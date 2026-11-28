# 🤖 Mido

### An on-device AI agent that lives on your phone — not in the cloud

> **Mido** understands your commands in Egyptian Arabic (and English) and carries them out on your own device — no data ever leaves your phone.

![Main screen](docs/images/main-screen.webp)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-9%2B-green.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-100%25-purple.svg)](https://kotlinlang.org)
[![Brain](https://img.shields.io/badge/Brain-llama.cpp%20%2B%20Qwen2.5-blue.svg)](https://github.com/ggml-org/llama.cpp)
[![Build](https://github.com/shekomorad991/mido-agent/actions/workflows/android.yml/badge.svg)](https://github.com/shekomorad991/mido-agent/actions)

## ⬇️ Download

Get the latest release (APK) from the **[Releases page](https://github.com/shekomorad991/mido-agent/releases)**.

**Latest: v0.2.0** — includes the agent communication channel (Tailscale/WireGuard, read/write scopes, phone-side approval). See [docs/escalation-channel.md](docs/escalation-channel.md).

> ⚠️ **Updating a debug build:** each CI build generates a new signing key, so installing over the old version fails — **uninstall the old version first, then install the new one.** (Signed release builds don't need this.)

---

## 📖 What is Mido?

**Mido** is a personal AI agent that lives on your Android phone. Not a canned task app, not a cloud assistant — a **small local brain** (an on-device language model) that understands your free-form commands in Egyptian Arabic, and turns them into real actions: opening apps, reading your messages, cleaning temp files, taking photos and sending them, and learning new routines from you — **all on-device, no cloud, no data leaving your phone.**

The project was born on a **Samsung Galaxy M30s (Android 9, 4 GB RAM)** — an old, modest phone, on purpose: if it runs here, it runs anywhere. 💪

### 🎯 The idea in one line

> **You describe what you want in words — Mido understands it, does it, and if it needs something new, it learns it from you.**

### ✨ Guiding principles

| Principle | Meaning |
|---|---|
| 🏠 **Lives on the phone** | Execution, memory and control are all on-device. No cloud. |
| 🪶 **Small and light** | Minimal battery and memory use. No heavy background work. |
| 🤫 **Quiet** | Speaks only when it has something to report. No chatter, no pointless notifications. |
| 🇪🇬 **Speaks Egyptian Arabic** | All UI text and reports are in Egyptian Arabic — that is Mido's identity. |
| ✅ **Reports briefly** | Standard completion report: «خلصت» ("Done") + one summary line — nothing more. |
| 🔒 **Nothing behind your back** | Every action is logged (time, steps, result), and the persistent notification is always visible. |
| 🛡️ **Safety first** | Any irreversible action (send, delete, pay, publish) needs your approval — always. |

---

## 🚀 Features

### ✅ Working now

- 🧠 **A real local brain** — Qwen2.5-1.5B via llama.cpp, running on-device (4.3 tok/s on 2 threads, **6.8 tok/s on 4 threads** on the M30s).
- 💬 **Free-command understanding** — not just keywords: «وريلي الرسايل اللي وصلتني», «شوفلي الايميلات», «افتح الجيميل» all open Gmail correctly.
- 📧 **Read & summarize email** — «افتح أول رسالة في الجيميل وقولي بتتكلم عن إيه» → opens the first message, reads it, and summarizes it in two Egyptian-Arabic sentences.
- 📬 **Open Gmail** — opens Gmail and verifies it is on the inbox before reporting «خلصت».
- 🧹 **Temp-file cleanup** — from a **whitelist you fill yourself**; it starts empty, so nothing is deleted without your say.
- 📊 **Built-in brain benchmark** — measures model speed, memory and temperature on your own device.
- ⚡ **Fast router before the brain** — known commands run instantly (<1s) without loading the model.

### 🔨 In progress

- 🎓 **Training mode** — record your steps once, Mido shows what it understood for correction and approval, then the routine is ready.
- 🗣️ **Describe-steps routine builder (the app's original goal)** — describe steps in Arabic, the brain turns them into a structured step list, shows them for your correction and approval, saves them as a routine, and executes supervised.
- 📸 **Camera + WhatsApp routine** — take 3 photos and send them to a friend with your words.
- 🌅 **Morning report** — your day's summary when you wake up.
- 💬 **Code help** — natural language ↔ code, explaining code, and troubleshooting sudden bugs.
- 📚 **50+ everyday routines catalog** — ready-made routines for the things people need most on their phones (coming in the release build).

### 🔮 Later

- 🔗 **Agent communication channel** — a secure channel for any agent (on the phone or on your PC) to talk to Mido: ask the brain, send commands, manage routines, offer help. See [docs/escalation-channel.md](docs/escalation-channel.md).
- 🐦 **X/Twitter replies** — drafts for review first, then automatic replies per situation type.
- 👀 **Background watch-and-learn mode** — notices new technical information and asks you before saving or applying anything.

---

## 📸 Screenshots

| Main screen | Executing a task |
|---|---|
| ![Main screen](docs/images/main-screen.webp) | ![Executing task](docs/images/executing-task.webp) |

| Training mode | Escalation |
|---|---|
| ![Training mode](docs/images/training-mode.webp) | ![Escalation](docs/images/escalation.webp) |

> These are UI design mockups — the real main screen runs on the device with the same look and dark theme.

---

## 🧠 Choosing the brain model for your phone

Mido runs any llama.cpp-compatible GGUF model. The model is **not bundled in the app** — you download it once (Downloads folder) and pick it in Settings.

| Model | Size | RAM needed | Expected speed | Good for |
|---|---|---|---|---|
| **Qwen2.5-0.5B-Instruct Q4_K_M** | ~350 MB | ~600 MB | Fastest | 📱 2–3 GB RAM devices, Android 9–10 |
| **Qwen2.5-1.5B-Instruct Q4_K_M** ⭐ | ~986 MB | ~1.2 GB | 4–7 tok/s | ✅ **Default — tested on Galaxy M30s (4 GB RAM, Android 9): 6.8 tok/s on 4 threads** |
| Qwen2.5-3B-Instruct Q4_K_M | ~1.9 GB | ~2.4 GB | Slower | 6+ GB RAM devices (untested) |

**Rule of thumb:** 4+ GB RAM → 1.5B. 2–3 GB → 0.5B. Smaller is faster but understands less — try the built-in benchmark screen before settling.

📥 **Download models:** [Hugging Face — bartowski/Qwen2.5-1.5B-Instruct-GGUF](https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF) (`Qwen2.5-1.5B-Instruct-Q4_K_M.gguf`) — put the file in your phone's Downloads folder.

> ⚠️ **Android 9 note:** scoped storage is not enforced on Android 9, so Mido reads the model file by plain path from Downloads. On Android 11+, use the in-app file picker.

---

## 🛡️ System-files protection — rooted or not

**This is a core promise of the project, not a side feature.**

Mido **never touches system files** — whether the device is rooted or not:

| Layer | Protection |
|---|---|
| 🤖 **Android itself** | `/system` and `/vendor` are read-only mounts. On stock devices `adb root` and `remount` fail outright. |
| 👤 **Limited privileges** | `adb shell` and Shizuku run as the `shell` user (uid 2000) — **not root**. Shizuku grants system-API privileges only, never raw filesystem root. |
| 🧹 **Cleanup whitelist** | The cleanup routine deletes only from folders **you specified**, and the list starts **empty**. Photos, documents, downloads and WhatsApp folders are protected by name — even inside cache dirs. |
| 📁 **Canonical paths** | Every path is resolved to its canonical form before deletion, with a guard against symlink escapes. |
| 🚫 **Protected extensions** | Photos, video, audio, documents, archives and APKs are **never deleted** — even inside cache folders. |
| 🐚 **Restricted shell** | Allowed system commands are a tiny whitelist (e.g. force-stop by package name) — no raw shell. |
| 🖥️ **From the PC** | Any PC-side listener exposes whitelisted actions only — never a raw shell on your device. |
| ✋ **Approval on every action** | Send, delete, pay, publish — all need your explicit approval, one by one. |

> **Bottom line:** Mido is an assistant, not a jailbreak tool. Even if your device is rooted, Mido **will not use root** to touch system files — these rules are baked into the code, not into settings.

---

## 🔐 Privacy

- **100% local:** model, memory (Room) and execution are all on your device. No cloud sync.
- **No data leaves:** your commands, messages and logs are never sent to any server.
- **Wi-Fi only:** mobile data is out of scope — Mido uses Wi-Fi for research and learning only, and only with your permission.
- **Escalation is opt-in:** the external-consultation channel is off by default and opens only with your explicit permission.
- **No passwords or keys in the code:** the project was audited before going public — no credentials anywhere in the code or in Git history.

---

## 🔗 Talking to Mido from outside the phone

Mido is built to be reachable — by you from your PC, and by other agents that help you — without ever opening it to the internet. Full design: **[docs/escalation-channel.md](docs/escalation-channel.md)**.

**The short version:**

| Direction | How | Why this way |
|---|---|---|
| 📱 **Phone ↔ PC** | **Tailscale** (private VPN, both devices on your tailnet) — your PC and phone get stable private IPs (e.g. `100.x.x.x`) and talk directly, encrypted, with no port forwarding. **WireGuard (DanHub)** is the fallback if Tailscale is down. | No public ports, no DDNS, no cloud relay. Only your devices can reach each other. |
| 💻 **Commands from the PC** | Your PC sends a command to the phone over the tunnel: `POST /command` with the command text → Mido executes it like a typed command and returns the result. Same approval rules apply — irreversible actions wait for your approval on the phone. | One channel, one permission model — the PC is a remote keyboard, not a backdoor. |
| 🤖 **Agent-to-agent** | Any agent (Dan, a local agent, another AI) opens a structured escalation: task + screen state + what it tried + where it is stuck + the decision needed. Mido's side replies with a decision **and a distilled lesson** it saves to local memory, so it won't need to ask again. | Escalations shrink over time as the local memory grows. |
| 🔑 **Permissions** | Two scopes: **read** (brain status, logs, routine list) and **write** (execute a command, save a routine, save a lesson). Write access needs a one-time pairing code (6 digits, 10-minute expiry) plus your approval per session — and per irreversible action. | Read is safe to grant broadly; write is always gated. |

> The channel is **off by default**. Nothing listens on the phone until you turn it on and pair a device.

---

## 📲 Installation

### From a release (easiest)

1. Download the latest APK from [Releases](https://github.com/shekomorad991/mido-agent/releases).
2. Install it (allow install from unknown sources once).
3. Download the model file (Qwen2.5-1.5B) into Downloads.
4. Open Mido → enable the **Accessibility service** (Settings → Accessibility → Mido) → approve the **battery-optimization exemption**.
5. Try it: type «افتح الجيميل».

> ⚠️ **Updating a debug build:** each CI build generates a new signing key, so installing over the old version fails — **uninstall the old version first, then install the new one.** (Signed release builds don't need this.)

### Build from source

**Requirements:** Android Studio (Ladybug 2024.2+), JDK 17, Android SDK 34, NDK r27c.

```bash
git clone https://github.com/shekomorad991/mido-agent.git
cd mido-agent/app
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Or on Windows: run `Build.bat` from the `app/` folder.

**First run:**
1. Enable the **Accessibility service**: Settings → Accessibility → «ميدو — التحكم في الشاشة» → on.
2. **Battery exemption**: approve "ignore battery optimization" so the system doesn't kill it.
3. **Shizuku** (optional, for advanced operations): open the Shizuku app → Start → «Start via ADB» (once after every reboot).
   - Note: Android 9 has no wireless debugging (Android 11+) — each reboot needs a USB cable and a PC to run Shizuku's `start.sh`.

### Automatic builds (CI)

Every push to `main` builds two variants via GitHub Actions (Ubuntu + Windows) — see [android.yml](.github/workflows/android.yml). The Windows build is the one distributed for testing.

---

## 🏗️ Architecture

```
app/
├── Build.bat                      ← build on Windows
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── docs/
│   ├── images/                    ← screenshots used in this file
│   └── escalation-channel.md      ← agent communication channel design
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── cpp/                   ← llama.cpp (fetched at build time from tag b12826) + llama_bridge.cpp
        └── java/com/sherif/localagent/
            ├── MainActivity.kt / MidoApp.kt
            ├── identity/MidoIdentity.kt   ← Mido's identity rules
            ├── service/   ← idle service + task runner + agent state
            ├── memory/    ← Room: routines + facts + lessons + logs
            ├── hands/     ← accessibility + Shizuku + Camera2 + app launcher
            ├── eyes/      ← screen-tree reader
            ├── brain/     ← local brain (LocalBrain + GBNF grammar) + command router + code_helper
            ├── escalation/← escalation stub (Phase 3)
            ├── routines/  ← open Gmail + read first email + cleanup + unknown
            └── ui/        ← main screen + benchmark screen + ViewModel + theme
```

**How Mido understands a command:**
1. **Router first** — known commands (learned routines) run instantly, without loading the model.
2. **Brain second** — free commands go to the local model, which returns structured JSON (`intent` + `slots`) through a GBNF grammar — not free prose.
3. **Execution** — the routine uses the hands (Accessibility + Intents + Shizuku) and the eyes (screen tree) to act, and verifies the result on screen before reporting «خلصت».

---

## 🗺️ Roadmap

- [x] **Phase 1** — Foundation: idle service, Room, accessibility, Shizuku, first routine (open Gmail).
- [x] **Phase 2 (a)** — Local brain: llama.cpp + Qwen2.5-1.5B, benchmark (6.8 tok/s on 4 threads), free-command understanding, read & summarize email.
- [ ] **Phase 2 (b)** — Describe-steps routine builder + training mode + 50+ routine catalog.
- [ ] **Phase 3** — Agent communication channel (Tailscale/WireGuard, read/write scopes) + escalation with lesson saving + X replies + watch mode.
- [ ] **Version 1.0** — Stable signed release + in-app guide + model chooser by device.

---

## 🤝 Contributing

Contributions are welcome!

1. Fork the project.
2. Create a branch for your feature (`git checkout -b feature/amazing-feature`).
3. Write your code + test it on a real device if you can.
4. Open a Pull Request with a clear description.

**Golden rules for contributors:**
- 🚫 **Never** add credentials, keys or passwords — in code or in commits.
- 🛡️ **Never** weaken the system-files protection rules — any change that weakens them is rejected.
- ✋ **Never** add an irreversible action without user approval — that is a principle, not a setting.
- 🇪🇬 Keep the Egyptian-Arabic UI texts — that is Mido's identity.

---

## 📜 Licenses

### Project license

**Mido is licensed under the MIT License** — use, modify and distribute it freely, commercially or not, as long as you keep the license text and copyright notice. Full text: [LICENSE](LICENSE).

```
MIT License — Copyright (c) 2026 Sherif Waheed
```

### Third-party licenses

This project stands on open-source communities — thank you all:

| Component | License | Link |
|---|---|---|
| **llama.cpp** (native engine) | MIT | https://github.com/ggml-org/llama.cpp/blob/master/LICENSE |
| **Qwen2.5-1.5B-Instruct** (model) | Apache 2.0 | https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct |
| **Qwen2.5 GGUF** (bartowski) | Apache 2.0 | https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF |
| **Shizuku API + Provider 12.1.0** | Apache 2.0 | https://github.com/RikkaApps/Shizuku |
| **AndroidX (Room, Lifecycle, Activity)** | Apache 2.0 | https://developer.android.com/jetpack/androidx |
| **Jetpack Compose + Material 3** | Apache 2.0 | https://developer.android.com/jetpack/compose |
| **Kotlin + Coroutines** | Apache 2.0 | https://kotlinlang.org |
| **Gradle + Android Gradle Plugin** | Apache 2.0 | https://gradle.org |

> All of these licenses allow commercial use and redistribution — and Mido itself is MIT, so you are free to use the whole project as you like. 🎉

---

## ⚠️ Disclaimer

Mido is an experimental open-source project. It uses an AccessibilityService to read the screen and interact with apps **only on your own commands**. It is not affiliated with Google, Samsung or Meta. Use it at your own risk, and review the code yourself before installing any build — it's all right here. 🔍

---

## 💬 Contact

- 🐛 **Report a bug:** [Issues](https://github.com/shekomorad991/mido-agent/issues)
- 💡 **Suggest a feature:** [Discussions](https://github.com/shekomorad991/mido-agent/discussions)
- ⭐ If you like the project, give it a star — that's what helps it spread!

---

<p align="center">Made with ❤️ on a Galaxy M30s</p>
<p align="center">⭐ If you like the project, give it a star!</p>
