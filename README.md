# CodeEditor IDE - Mobile Coding 🚀

An open-source, Linux-powered Android IDE (`arm64-v8a` / `aarch64`) with **43 programming languages live in v1.43.1**, a built-in Termux Linux terminal, on-demand SHA-256-verified compiler/toolchain installation, flat-dark Git & GitHub integration, a Pro Multi-Tab Developer Browser, and a privacy-first BYOK AI Coding Assistant.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%20(arm64--v8a)-green.svg)]()
[![Latest Release](https://img.shields.io/badge/Release-v1.43.1_Live-brightgreen.svg)](https://github.com/raj40870-pixel/CodeEditor-IDE/releases/tag/apk)
[![Indus Appstore](https://img.shields.io/badge/Indus_Appstore-Published-blue.svg)](https://www.phonepeappstore.com/apps/education/code-editor/app.code.editor/?page=details&id=app.code.editor)
[![Upcoming](https://img.shields.io/badge/Next_Release-v1.43.4_(Coming_Soon)-yellow.svg)](CHANGELOG.md)
[![Languages](https://img.shields.io/badge/Languages-43_Offline_Languages-brightgreen.svg)]()

> **📢 Release Status:** **`v1.43.1`** is currently live on the official website (QR download) and Indus Appstore. **`v1.43.2`** is available for early download on GitHub Releases (pending Indus Appstore review, not yet listed on the website). **`v1.43.4` (`versionCode = 44`)** is our next upcoming version — ready and coming very soon (not yet released).

---

## 🌐 Official Links & Contact

- **Official Website:** https://termcode-ide-website.pages.dev/
- **GitHub Releases (Official APKs):** https://github.com/raj40870-pixel/CodeEditor-IDE/releases/tag/apk
- **Indus Appstore:** https://www.phonepeappstore.com/apps/education/code-editor/app.code.editor/?page=details&id=app.code.editor
- **Maintainer Contact & Support:** `codeeditor.mobile.ide@gmail.com`

---

## 📦 Releases & Upcoming Build (`v1.43.1` Live · `v1.43.2` Early on GitHub · `v1.43.4` Coming Soon)

- **Latest Live on Website & Indus Appstore (`v1.43.1`, `versionCode = 41` — Live):** [`CodeEditor-v1.43.1.final.apk`](https://github.com/raj40870-pixel/CodeEditor-IDE/releases/download/apk/CodeEditor-v1.43.1.final.apk) (`3,557,231 bytes` / `3.39 MB`, 64-bit-only `arm64-v8a`, Target SDK 36) — **Published & Live on Indus Appstore, Official Website (QR), and GitHub Releases.**
  - **SHA-256:** `782B00DA7EE97AA3FE77963FB9CF3EF1E4255BD3D3FC434D0C0E3068465C59E2`
  - **Highlights:** 64-bit-only `arm64-v8a`, AI terminal confirmation guard, pre-flight storage checks, `stderr` visibility, and Scala/Vala/D/C#/Bun fixes.
- **Early Release on GitHub Releases (`v1.43.2`, `versionCode = 42` — Pending Indus Appstore Review):** Available for early download on [GitHub Releases](https://github.com/raj40870-pixel/CodeEditor-IDE/releases/tag/apk) (not yet listed on the main website download until Indus Appstore publishes it).
- **Previous APK (`v1.43`, `versionCode = 40`):** [`CodeEditor-v1.43.apk`](https://github.com/raj40870-pixel/CodeEditor-IDE/releases/tag/apk) (`3,676,246 bytes`, `aarch64`) — Available on GitHub Releases.
- **Upcoming Version (`v1.43.4`, `versionCode = 44` — Coming Very Soon, Not Yet Released):**
  - **Upgraded Real-Time Red-Line Error Detection (`SyntaxErrorAnalyzer`):** Instant VS Code-style red wavy underlines & red gutter line numbers across **HTML (`index.html`), CSS (`style.css`), JavaScript/TypeScript, Python, JSON, and C/C++/Java/Rust/PHP/Dart** (detects missing `;`, `,`, `:`, unclosed/mismatched HTML tags, and bracket/string mismatches), plus immediate analysis when switching files/tabs.
  - **Natural AI Agent Write-First Workflow:** AI writes code files first (`write_file`) and calls `run_project_file`, which automatically detects & installs the Linux environment and missing language toolchains, compiles/runs in the dedicated AI Terminal, and verifies output. Deleting a file via AI (`delete_file`) also automatically closes its top Editor Tab.
  - **Built-in Offline Web Sandbox & `1280px` Desktop Preview:** `LocalWebServer` (`127.0.0.1:8080`) with full-screen preview, `displayCutout` insets, **Pro DevTools API/Network (`fetch` & `XHR`) + JS Error Inspector**, HTML Source viewer, and a genuine **Mobile vs Desktop `1280px`** viewport toggle.
  - **Git Visual Diff Viewer:** Tap modified files in the GitHub Working Tree to inspect color-coded `+`/`-` diffs directly in the IDE.
  - **Native Python OpenCode CLI (`v1.3.1`):** Lightweight Python 3 OpenCode CLI with Android download progress dialog, Python-free version check, and streamlined `🐞 Fix Bugs & Verify Run` agent action.
  - **Dual-Match Smart App Updater:** Syncs website version checks with Indus Appstore availability before prompting users to update.
  - **Lean Build & Fixes:** Removed unused Full-Stack starter bloat to keep the app lightweight (~3.44 MB), fixed empty file creation from the 43-language picker, and synced theme accents across all open tabs.
  - **Security Hardening & Language Runner Fixes:** Scoped `BinaryCacheManager` cleanup strictly to `$HOME/.bin_cache`; restricted GitHub `askpass` PAT strictly to `github.com` with `core.hooksPath=/dev/null`; added user confirmation for AI `run_project_file` and code-execution commands; pinned & SHA-256-verified `install.sh` and `bootstrap-aarch64.zip` (with Zip-Slip protection and completion marker); fixed AI terminal 45s timeout reader thread; hardened `LocalWebServer` (removed wildcard CORS, blocked dotfiles, enforced `File.separator` boundary) and `SecureTokenVault` (removed plain-text fallback + sanitized pasted tokens/API keys against invisible Unicode chars like `U+202F` to prevent OkHttp `Authorization` crashes); locked down `ProBrowserController` WebView settings; and fixed `RunManager` POSIX `shellQuotePath` quoting, Erlang `-module(...)` resolution, NASM `arm64` handling, and unknown-extension errors.

---

## ✨ Key Features (`v1.43.1`)

- **43 Live Programming Languages** — Write, compile, and run code natively on Android (`arm64-v8a` / `aarch64`) with zero root required and one-tap auto-toolchain setup.
- **Built-in BYOK AI Coding Assistant** — ChatGPT-style interface using your own API key (Gemini, OpenAI, Groq, OpenRouter, or Custom) encrypted locally via `AndroidKeyStore` (`AES-256-GCM`), with live working-model verification, persisted model selector, smart quota detection, voice-to-text mic, **Image (`JPG`/`PNG`/`WebP`), PDF, PPTX & text/code attachments**, saved chat history, and workspace-scoped coding/terminal tools with terminal confirmation guard.
- **Pro Multi-Tab Developer Browser** — Chrome-style tab switcher, `:8080` Live Dev Server (**HTML, CSS & JavaScript — Python Server**), Mobile/Desktop viewport toggle, and built-in **Developer Console** (live JS execution + HTML Source viewer).
- **Built-in Termux Linux Terminal** — Real `aarch64` Linux shell environment with `bash`, environment variables, interactive `stdin`/`stdout`, and clear `stderr` visibility.
- **On-Demand Toolchain Manager** — Downloads only the compilers/runtimes you need over HTTPS with pre-flight storage checks and **SHA-256** verification.
- **Smart Code Editor & Git UI** — Syntax highlighting, multi-tab editing, auto-completion, quick-insert symbol bar, and flat-dark GitHub integration (PAT, Clone, Pull, Status, Commit, Push).

---

## 🛠️ 43 Supported Languages (`v1.43.1`)

| Category | Languages |
| :--- | :--- |
| **Core & Systems** | C, C++, Rust, Go, C# (Mono), Bash / Shell, NASM Assembly, Zig |
| **JVM, Web & Scripting** | Java (OpenJDK 21), Kotlin, Scala 3, Groovy, Python 3, Node.js, TypeScript (Deno), Bun, PHP, Ruby, Lua, Perl, HTML / CSS / JS |
| **Modern, Mobile & Functional** | Dart, Swift, D (LDC), Nim, Crystal, Vala, Gleam, Elixir, Erlang, Racket, Prolog, Scheme (Guile), Common Lisp (SBCL) |
| **Classic, Scientific & Shells** | Fortran (LFortran), GNU Octave, GnuCOBOL, GNU Forth (Gforth), Tcl, GNU AWK, PowerShell (`pwsh`), Zsh, Fish |

---

## 📚 Project Documentation & Policies

- [CHANGELOG.md](CHANGELOG.md) — Release history & APK checksums
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) — Dependencies, Termux-derived toolchains & licenses
- [CONTRIBUTING.md](CONTRIBUTING.md) — How to build, test, and submit pull requests
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — Community standards
- [SECURITY.md](SECURITY.md) — Private vulnerability reporting (`codeeditor.mobile.ide@gmail.com`)
- [SUPPORT.md](SUPPORT.md) — Troubleshooting & support scope

---

## 🙏 Credits & Disclaimer

- **[Termux](https://termux.dev/)** — CodeEditor IDE uses an embedded Linux environment and prebuilt open-source compiler packages from the Termux ecosystem (`aarch64`). Huge thanks to the Termux team and contributors.
- CodeEditor IDE is an independent open-source project and is **not** officially affiliated with or endorsed by Termux or any university.

---

## 📄 License, Permissions & Conditions

This project is licensed under the **GNU General Public License v3.0 (GPLv3)** — see the [LICENSE](LICENSE) file for the complete legal text.

### ✅ What You Are Permitted To Do (Rights Granted)
- **Use:** Use this application and source code for personal, educational, or commercial purposes.
- **Study:** Read and inspect how the editor, terminal environment, and toolchain integrations work.
- **Modify:** Fork the repository, fix bugs, and build new features or improvements.
- **Share / Redistribute:** Share original or modified copies of the source code or builds under the same GPL-3.0 terms.

### 📌 Conditions You Must Follow
1. **Same License (Copyleft) & Source Disclosure:** If you distribute a modified version or derivative app, you **must** release its corresponding source code under **GPL-3.0** (you cannot convert it into a closed-source/proprietary product).
2. **Preserve Notices & Document Changes:** Keep all original copyright notices and the unmodified `LICENSE` file intact, and clearly state any changes you made.
3. **Respect Third-Party Licenses:** Prebuilt compilers, libraries, and Termux-derived archives are governed by their own upstream licenses — see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
4. **No Warranty / No Liability:** This software is provided **"AS IS"**, without warranty of any kind. The maintainer is not liable for damages, data loss, or third-party API costs.
5. **No Official Endorsement:** Using or forking this project does not grant permission to use the project name/branding to imply official endorsement by **CodeEditor IDE**, **Termux**, or any institution.
