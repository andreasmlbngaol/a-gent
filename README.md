<div align="center">

<img src="./shared/composeResources/drawable/agent_app_icon.png" width="96" alt="AGent logo" />

# AGent

**A native Kotlin Multiplatform client for your self-hosted Antigravity agent.**

[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Desktop](https://img.shields.io/badge/Desktop-JVM-415F91?style=for-the-badge&logo=openjdk&logoColor=white)](https://kotlinlang.org/compose-multiplatform/)
[![Web](https://img.shields.io/badge/Web-Wasm-654FF0?style=for-the-badge&logo=webassembly&logoColor=white)](https://andreasmlbngaol.github.io/a-gent/)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-3DA639?style=for-the-badge)](./LICENSE)
[![Release](https://img.shields.io/github/v/release/andreasmlbngaol/a-gent?style=for-the-badge&color=blue)](../../releases)

</div>

---

## About

AGent is a native Android, Desktop, and Web (Kotlin/Wasm) client for connecting to a
self-hosted `agent-api` server running Google Antigravity CLI (`agy`). It gives you
real-time streaming chat, file/image/camera attachments, tool inspection, model and
reasoning effort controls, and usage monitoring without running a heavy web UI on
your server.

- **Lightweight and multiplatform.** Built with Kotlin Multiplatform and Compose Multiplatform for Android, Desktop (JVM), and Web (WasmJs) from a single shared codebase.
- **Self-hosted and private.** Connects directly to your own HTTPS/WSS endpoint with one-time pairing codes, rotating refresh tokens, and optional TOTP 2FA.
- **No hardcoded credentials.** Tokens are stored with Android Keystore AES-256-GCM on Android, a `0600` credentials file on Desktop, and browser `localStorage` on Web.
- **Expressive and focused.** Material 3 Expressive design with Light, Dark, and System themes, dynamic themed Android vector icons, persistent font scaling, and quiet tool call disclosures that keep answers front and center.

---

## Features

- **Real-time streaming chat:** Streams assistant responses and tool events live over WebSocket with instant stop/cancel support.
- **Attachments and camera across platforms:** Send files, images, or live camera photos from Android, Desktop (native V4L2/Media Foundation webcam capture), and Web (`getUserMedia` camera overlay).
- **Single `+` composer menu:** Clean one-row composer combining attachment actions, an inline expandable grouped model selector (Gemini, Orchestrator, Claude, Other), and a stepped Reasoning Effort slider with a color ramp toward higher effort levels.
- **Rich Markdown rendering:** Renders headings, bold text, tables, code blocks, and clickable links directly on a clean canvas.
- **Quiet tool call cards:** Separates single tool calls from grouped tool calls with low-contrast styling, nested detail expansion for parameters/output/error, compact spacing for tool-only turns, and full-width tap targets for mobile reachability.
- **Usage monitoring:** Compact two-row top-bar summary (`5h` and `W`), slim stacked drawer/rail cards showing reset countdowns with consumed usage percentage (`0%` to `100%`) next to wavy progress bars, and a full `Usage` section in Settings.
- **Adaptive navigation and browser integration:** Collapsible Desktop navigation rail, thumb-friendly mobile drawer with distinct rounded section cards, and full URL hash history routing (`#/chat/<id>`, `#/settings`, `#/settings/quota`) with Back/Forward support on Web.
- **Comfort controls:** Smooth pixel-based mobile and web scrollbars, themed Desktop scrollbar, scroll-to-bottom floating button, user-scroll keyboard focus clearing, `Enter` to send / `Shift+Enter` for newline, and persistent font scaling (`Small`, `Normal`, `Large`, `XL`).
- **Server defaults and device management:** Edit default model, effort, and read-only system instructions (with Edit/Cancel/Save), inspect usage reset countdowns, and revoke paired devices from Settings.

---

## Install

Download prebuilt packages from the **[Releases page](../../releases/latest)** or open the hosted Web app directly:

### Web (GitHub Pages)

- Open **[andreasmlbngaol.github.io/a-gent](https://andreasmlbngaol.github.io/a-gent/)** in a modern WasmGC-capable browser (Chrome, Edge, Firefox, Safari).
- Ensure your `agent-api` server enables CORS (`AGENT_CORS_ORIGINS="*"` or includes `https://andreasmlbngaol.github.io`).
- Because web credentials are stored in `localStorage`, only use the web client on trusted browsers and HTTPS origins.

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

This is a Kotlin Multiplatform project targeting Android, Desktop (JVM), and Web (WasmJs),
built with the [Kotlin Toolchain](https://kotlin-toolchain.org/dev/).

### Project structure

- [`/androidApp`](./androidApp): Android application module (`id.andreasmlbngaol.agent`, `v0.3.0`).
- [`/desktopApp`](./desktopApp): Desktop (JVM) application module.
- [`/webApp`](./webApp): Web (WasmJs) application module deployed to GitHub Pages.
- [`/shared`](./shared): Shared Compose UI, networking, storage, browser routing, and models. Common code lives in [`shared/src`](./shared/src); platform-specific code lives in `shared/src@android`, `shared/src@jvm`, and `shared/src@wasmJs`.

### Common commands

The `kotlin` (macOS/Linux) and `kotlin.bat` (Windows) wrapper scripts automatically download the pinned Kotlin Toolchain version on first use.

- Build all modules: `./kotlin build`
- Run Desktop app: `./kotlin run -m desktopApp`
- Run Web app (WasmJs): `./kotlin run -m webApp`
- Build optimized Web release: `./kotlin build -m webApp -v release`
- Run Android app: `./kotlin run -m androidApp -d <device-id>`
- Run all tests: `./kotlin test`
- Run shared module tests only: `./kotlin test -m shared`

### Tech stack

- [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html) and [Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/)
- Material 3 Expressive (`material3`)
- [Ktor Client](https://ktor.io/) (OkHttp on Android/JVM, JS engine on WasmJs, Content Negotiation, WebSockets, `kotlinx.serialization`)
- [multiplatform-markdown-renderer](https://github.com/mikepenz/multiplatform-markdown-renderer)
- [webcam-capture-driver-native](https://github.com/eduramiba/webcam-capture-driver-native) (Desktop webcam capture)
- Google Sans Flex font family
