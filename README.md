<div align="center">

<img src="./shared/composeResources/drawable/agent_app_icon.png" width="96" alt="AGent logo" />

# AGent

**A native Kotlin Multiplatform client for your self-hosted Antigravity agent.**

[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Desktop](https://img.shields.io/badge/Desktop-JVM-415F91?style=for-the-badge&logo=openjdk&logoColor=white)](https://kotlinlang.org/compose-multiplatform/)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-3DA639?style=for-the-badge)](./LICENSE)
[![Release](https://img.shields.io/github/v/release/andreasmlbngaol/a-agent?style=for-the-badge&color=blue)](../../releases)

</div>

---

## About

AGent is a native Android and Desktop client for connecting to a self-hosted
`agent-api` server running Google Antigravity CLI (`agy`). It gives you real-time
streaming chat, tool inspection, model and reasoning effort controls, and quota
monitoring without running a heavy web UI on your server.

- **Lightweight and native.** Built with Kotlin Multiplatform and Compose Multiplatform for Android and Desktop (JVM) from a single shared codebase.
- **Self-hosted and private.** Connects directly to your own HTTPS/WSS endpoint with one-time pairing codes, rotating refresh tokens, and optional TOTP 2FA.
- **No hardcoded credentials.** Tokens are stored with Android Keystore AES-256-GCM on Android and a `0600` credentials file on Desktop.
- **Expressive and focused.** Material 3 Expressive design with Light, Dark, and System themes, persistent font scaling, and low-contrast tool call disclosures that keep answers front and center.

---

## Features

- **Real-time streaming chat:** Streams assistant responses and tool events live over WebSocket with instant stop/cancel support.
- **Rich Markdown rendering:** Renders headings, bold text, tables, code blocks, and clickable links directly on a clean canvas.
- **Quiet tool call cards:** Separates single tool calls from grouped tool calls with low-contrast styling, nested detail expansion for parameters/output/error, compact spacing for tool-only turns, and full-width tap targets for mobile reachability.
- **Model and reasoning effort controls:** Custom grouped model dropdown (Gemini, Orchestrator, Claude, Other) paired with a stepped Reasoning Effort slider featuring a color ramp toward higher effort levels.
- **Usage monitoring:** Compact two-row top-bar summary (`5h` and `W`), slim stacked drawer/rail cards showing reset countdowns with consumed usage percentage (`0%` to `100%`) next to wavy progress bars, and a full `Usage` section in Settings.
- **Adaptive navigation:** Collapsible Desktop navigation rail (expanded and collapsed modes) and a thumb-friendly mobile drawer with distinct rounded section cards. `New Session`, `Settings`, and the theme toggle sit in the bottom thumb zone on mobile.
- **Comfort controls:** Smooth pixel-based mobile scrollbar, themed Desktop scrollbar, scroll-to-bottom floating button, user-scroll keyboard focus clearing, `Enter` to send / `Shift+Enter` for newline, and persistent font scaling (`Small`, `Normal`, `Large`, `XL`).
- **Server defaults and device management:** Edit default model, effort, and read-only system instructions (with Edit/Cancel/Save), inspect usage reset countdowns, and revoke paired devices from Settings.

---

## Install

Download prebuilt packages from the **[Releases page](../../releases/latest)**:

### Android

- **`AGent-*-arm.apk`**: Android phones and tablets (ARM64 + ARMv7, signed, R8 minified, resource-shrunk, with baseline profile). Recommended for most devices.
- **`AGent-*-x86.apk`**: Android emulators, Intel x86 devices, and some ChromeOS setups (x86_64 + x86).

1. Open the downloaded `.apk` on your phone, allowing installation from your browser or files app if prompted.
2. Launch **AGent**, enter your server URL (for example `https://your-server.example.com`), your one-time pairing code, device name, and optional 2FA TOTP code.

**Requirements:** Android 7.0 (API 24) or newer, plus a running `agent-api` backend.

### Desktop (Linux & Windows)

- **Linux (Debian/Ubuntu x86_64):** install `AGent-*-linux-amd64.deb` (`sudo apt install ./AGent-*-linux-amd64.deb`).
- **Windows (x86_64):** run `AGent-*-windows-x64.msi`.

Both desktop installers bundle their own minimal JVM runtime (no separate Java installation required).

---

## License

AGent is released under the **Apache License 2.0**. You are free to use, modify,
and distribute this software under the terms of the license, provided the
copyright and license notices are preserved. See the [LICENSE](./LICENSE) file
for the full terms.

© 2026 andreasmlbngaol

---

## For developers

This is a Kotlin Multiplatform project targeting Android and Desktop (JVM),
built with the [Kotlin Toolchain](https://kotlin-toolchain.org/dev/).

### Project structure

- [`/androidApp`](./androidApp): Android application module (`id.andreasmlbngaol.agent`, `v0.1.1`).
- [`/desktopApp`](./desktopApp): Desktop (JVM) application module.
- [`/shared`](./shared): Shared Compose UI, networking, storage, and models. Common code lives in [`shared/src`](./shared/src); platform-specific code lives in `shared/src@android` and `shared/src@jvm`.

### Common commands

The `kotlin` (macOS/Linux) and `kotlin.bat` (Windows) wrapper scripts automatically download the pinned Kotlin Toolchain version on first use.

- Build all modules: `./kotlin build`
- Run Desktop app: `./kotlin run -m desktopApp`
- Run Android app: `./kotlin run -m androidApp -d <device-id>`
- Run all tests: `./kotlin test`
- Run shared module tests only: `./kotlin test -m shared`

### Tech stack

- [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html) and [Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/)
- Material 3 Expressive (`material3`)
- [Ktor Client](https://ktor.io/) (OkHttp, Content Negotiation, WebSockets, `kotlinx.serialization`)
- [multiplatform-markdown-renderer](https://github.com/mikepenz/multiplatform-markdown-renderer)
- Google Sans Flex font family
