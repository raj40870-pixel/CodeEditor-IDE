# Changelog

All notable changes to **CodeEditor IDE (`app.code.editor`)** are documented in this file.

---

## CodeEditor v1.43.4 — Upcoming (Coming Very Soon — Not Yet Released)
**Status:** Ready for Upcoming Release (`versionCode = 44`, APK not yet publicly released; awaiting upcoming Indus Appstore release)

- **Upgraded Real-Time Red-Line Error Detection (`SyntaxErrorAnalyzer.java`, `LineNumberEditText.java`):**
  - Added fine-grained on-device error detection across **HTML (`index.html`), CSS (`style.css`), JavaScript/TypeScript, Python, JSON, and C/C++/Java/Rust/PHP/Dart** (missing `;`, `,`, `:`, unclosed/mismatched HTML tags, bracket/string mismatches), plus immediate analysis on `setCurrentLanguage()`.
- **Natural AI Agent Write-First Workflow (`AiAgentController.java`, `MainActivity.java`):**
  - Polished AI workflow to write files first (`write_file`) and run via `run_project_file`, which automatically detects and installs the Linux environment and any missing language toolchain before executing and verifying output.
  - Wired `delete_file` -> `closeFileInEditor()` so AI-deleted files are automatically closed from the top Editor Tabs bar as well as File Explorer.
- **Web Sandbox Desktop `1280px` Toggle (`MainActivity.java`):**
  - Fixed `showWebPreviewDialog` Desktop mode to inject `<meta name="viewport" content="width=1280">` + `minWidth='1280px'` and display `Desktop 1280px` vs `Mobile`.
- **Git Visual Diff Viewer (`GitHubController.java`):**
  - Added interactive Git Visual Diff picker and color-coded `+`/`-` diff dialog for modified files in the Working Tree.
- **Native Python OpenCode CLI & Smart Updater (`OpenCodeCliHelper.java`, `AppUpdateManager.java`):**
  - Added native Python 3 OpenCode CLI (`v1.3.1`) with Android download progress dialog, Python-free version check, and single `🐞 Fix Bugs & Verify Run` action.
  - Added dual-match App Updater syncing website version metadata with Indus Appstore availability.
- **Lean Build & Fixes:**
  - Removed unused Full-Stack starter bloat (`assets/fullstack-starter`, `openNovaFullStackStarter`, `runFullStackProject`) to keep the app lightweight, and fixed empty file creation from the 43-language picker (`createStarterFileFromPicker`).

---

## CodeEditor v1.43.2 — Upcoming (Full-Stack React + Express & Offline Web Sandbox)
**Status:** In Active Testing (APK not yet publicly published · `versionCode = 42`)

- **Full-Stack Runner (`npm install` + `npm run dev`):**
  - Added full **React + Vite + Express** Full-Stack runner with automatic `nodejs.zip` check, `node_modules` completeness check, live `[Backend]` / `[Frontend]` Terminal logs, and 1-shot Vite port detection (`MainActivity.java`).
  - Added **Dual-Folder (`frontend/` + `backend/`)** auto-detection for monorepo projects and **PRoot internal `node_modules` bind-mounting** (`$HOME/.bin_cache/nm_<hash>/node_modules`) so projects on `/storage/emulated/0` run cleanly without `EACCES: symlink` or `noexec` permission errors (`TermuxEnvironment.java`).
  - Fixed `EADDRINUSE` (`:5000` / `:3000`) on restarts via synchronous process cleanup (`DevServerForegroundService.java`), and added `usr/etc/resolv.conf` (`8.8.8.8`, `1.1.1.1`) for reliable npm/MongoDB/Supabase DNS inside PRoot.
  - Bundled `NovaStudio` (`React 18 + Vite + Express`) starter in `assets/fullstack-starter/` and added `React (JSX)` + `Full-Stack (React + Express)` with `ic_logo_react.xml` to `ProGuidesDialogHelper` & `LanguageBadgeHelper`.
- **Offline Web Sandbox & Pro DevTools Console:**
  - Replaced external browser dependency with built-in `:8080` `LocalWebServer` + `showWebPreviewDialog` (`Theme_Black_NoTitleBar` with `displayCutout` & `navigationBars` insets, Console `✕` close button, main-frame error fallback, scrollable Source viewer, and safe `WebView` cleanup).
  - Upgraded Web Preview DevTools Console with color-coded `fetch`/`XHR` API inspector, `window.onerror`, and `unhandledrejection` tracking.
- **UI, Syntax & Bug Fixes:**
  - Added JSX/TSX tag & React hook highlighting in `SyntaxHighlighter.java`.
  - Fixed `.scm` Guile starter template routing in `TemplateManager.java`, mapped all 43+ language logos in `LanguageBadgeHelper.java`, restored green AI Send button, synced theme accent across all open tabs, and updated About dialog (`v1.43.2`) + `FULL-STACK • 43+` badge.

---

## CodeEditor v1.43.1 — Hardening & 43-Language QA Pass
**Status:** Upcoming Release (In Final Testing — `v1.43` development is closed; `v1.43.1` APK will be published after final verification)

- **Security, Play Store & Architecture Fixes:**
  - Restricted native libraries to **64-bit ARM (`arm64-v8a`) only** in `app/build.gradle.kts` and removed 32-bit `armeabi-v7a` binaries (`D-19`).
  - Added interactive **`Allow once` / `Deny`** user confirmation dialog before AI `run_terminal` command execution (`AiAgentController.java`, `D-06`).
  - Updated `AppSecurity.java` to support Google Play App Signing & debug builds with a dismissible warning on unofficial builds (`D-02`).
  - Set `android:allowBackup="false"` (`AndroidManifest.xml`, `D-10`), added error reporting in `AiKeyStore.saveConfig` (`D-11`), and masked/cleared the GitHub PAT input field (`GitHubController.java`, `D-12`).
  - Bound `LocalWebServer` and Python `:8080` dev server strictly to `127.0.0.1` (`D-08`), and disabled `setAllowFileAccessFromFileURLs` / `setAllowUniversalAccessFromFileURLs` in WebViews (`D-09`).
- **Runner, Dependency & Storage Fixes:**
  - Added missing auto-dependency checks for **Scala (`java`)**, **Vala (`c_cpp`)**, and **D / LDC (`c_cpp`)** (`MainActivity.java`, `D-03`).
  - Added `2.5x` free storage check before toolchain downloads in `ToolchainInstaller.java` (`D-04`), fixed `bun.zip` SHA-256 mismatch (`D-01`, 40/40 live CDN hashes verified), and removed 3 dead hash entries (`sqlite`, `postgresql`, `mariadb`, `D-14`).
  - Removed `2>/dev/null` from `CRunner`, `CppRunner`, and `RustRunner` so runtime `stderr`/`panic!` output is visible (`D-05`).
  - Removed `< /dev/null` from `racketRunner` for `stdin` support (`D-15`), added `curl -fsSL` + `sha256sum` verification for Swift runtime libs (`D-07`), and added full-path hashing for `.bin_cache` outputs (`D-21`).
  - **QA Round (18 Dec 2026) — 37/43 Initial Pass & Follow-up Fixes:**
    - Fixed infinite auto-dependency install loop in `MainActivity.executeInTermux` (now installs `missingPkg` instead of re-prompting `libKey` for `D`, `Scala`, `Vala`, `Kotlin`, `Groovy`, `Crystal`, `Nim`).
    - Fixed `D (ldc2)` Android `druntime` TLS/segment aborts (`sections_android.d`) using `d_tls.ld` (`INSERT AFTER .tdata`) + `-Xcc=-Wl,-z,norelro` in `RunManager.java`.
    - Fixed `Gleam` first-run `/tmp` read-only error by exporting `TMPDIR="$HOME/.bin_cache/tmp"`.
    - Fixed `GnuCOBOL` (`libgmp.so` via `gawk`), `GNU Guile` (`libandroid-support.so` via `python`), and `GNU Octave` (`libpcre2-8.so` via `prolog`) missing shared library dependencies in `MainActivity.java`.
    - Patched `powershell.zip` on CDN (`v1.3.1`) with Termux's `libandroid-posix-semaphore.so` and updated `ToolchainInstaller.java` SHA-256 (`40/40` verified) to resolve `.NET CoreCLR` `0x80008088` load failure.
    - Updated `ProGuidesDialogHelper.java` (`index.bun`, `NASM assemble-only`) and `README.md` language list (`D-18`, `D-23`).
  - **QA Test-Fix 1 (18 Dec 2026 — follow-up for the 6 failed languages):**
    - Fixed Scheme (`.scm`) routing — now runs on GNU Guile instead of Racket (`RunManager.java`); language guide sample is `main.scm`.
    - Made `.bun` files run through Bun's TS loader by copying to `$HOME/.bin_cache/bun_main.ts`, with `TMPDIR` set for Bun.
    - Hardened Tcl (`TCL_LIBRARY` auto-detect, `tclsh` / `tclsh9.1` fallback), Groovy (`JAVA_HOME` + PATH lookup, `$PREFIX/opt/groovy/bin` fallback), Octave (`TMPDIR`, `--no-init-file`, `octave-cli` fallback) and PHP (`PHPRC`, missing-binary message).
    - Removed dead SQL targets (`sqlite`, `postgresql`, `mariadb`) from `ToolchainInstaller` (SQL stays disabled) and mapped `ts` / `typescript` aliases to `deno`.
    - Updated stale unit tests and added `LanguageRoutingFixTest` (8 tests); unit suite 20/20 passing, `assembleRelease` BUILD SUCCESSFUL.

---

## CodeEditor v1.43 — 2026-12-16
**Status:** Preview / Active Testing on GitHub Releases (`apk` tag) — Final 43-language manual verification in progress

- **43 Offline Languages Live:** Added Swift, D (`ldc2`), Scala 3 (Dotty), Gleam, Vala, GnuCOBOL, Scheme (`guile`), Common Lisp (`sbcl`), Forth (`gforth`), PowerShell (`pwsh`), Zsh, Fish, and GNU Octave (`octave-cli`).
- **Built-in BYOK AI Coding Assistant:** ChatGPT-style interface with `AndroidKeyStore` AES-256-GCM encrypted API key storage, multi-provider support (Gemini, OpenAI, Groq, OpenRouter, Custom), live working-model verification, persisted model selector, smart quota/rate-limit detection, saved chat history, voice-to-text mic input, **Image (`JPG`/`PNG`/`WebP`), PDF, PPTX & text/code file attachments**, and workspace-scoped coding/terminal tools.
- **Fixes & Improvements:**
  - Fixed Go execution in PRoot (`GOCACHE`/`GOTMPDIR` + `$HOME/.bin_cache/go_out` + `chmod -R 755 "$PREFIX/lib/go"`).
  - Updated global PRoot `PATH` & `LD_LIBRARY_PATH` for Dart SDK, PHP, and Swift NDK/runtime libraries.
  - Fixed `ConcurrentModificationException` in AI chat message rendering.
  - Streamlined Browser Live Dev Server to `:8080` (`HTML, CSS & JavaScript (Python Server)`).
  - Made `Languages & File Names` (1-tap filename copy), `Compiler & Setup Guide`, `Licenses`, and `About` dialogs selectable & copyable.
  - Fixed `mkdir: '/home': Read-only file system` error on Go, Scala, and Gleam runners (`GoRunner.java`, `RunManager.java`, `TermuxEnvironment.java`) by pre-creating `$HOME/.bin_cache` subdirectories and running cache setup via `(cd "$HOME" && mkdir -p ...)`, plus added `-Xmx256m` heap cap for Scala.
  - Updated Terminal toolbar badge (`activity_main.xml`) from `30 LANGS` to `43 LANGS`.
  - **Security & Stability Fix (AI Terminal Sandbox):** Added `validateTerminalCommand` guard in `AiAgentController.java` blocking destructive/system writes (`$PREFIX`, `/usr`, `/data/data`, `shared_prefs`, `keystore`, `curl|sh`, `pkg remove`), plus a 45s execution timeout and 200 KB output cap to prevent hangs/OOM crashes.
- **APK (`aarch64`):** `CodeEditor-v1.43.apk` (`3,676,246 bytes`)
  - **SHA-256:** `79BA15E5E54562651303D61D297A00764160FE5ED5A89706E0A4CEEF08429280`
  - **Application ID / Version:** `app.code.editor` · `versionName = "1.43"` · `versionCode = 40`

---

## CodeEditor v1.42 — 2026-12-13
**Status:** GitHub Releases (`apk` tag) / Indus Appstore (Under Review)

- Added Pro Multi-Tab Developer Browser with Developer Console (JS execution + HTML source viewer) and Mobile/Desktop viewport toggle.
- Added Flat-Dark Git & GitHub UI (PAT auth, Clone, Pull, Status, Commit, Push).
- Expanded offline language support to 30+ languages (Dart, Zig, Nim, Crystal, Groovy, Fortran, NASM, Deno, Bun, Elixir, Erlang, Racket, Prolog, Perl, Tcl, AWK).
- **APK:** `CodeEditor-v1.42.apk` (`3,650,310 bytes`)

---

## CodeEditor v1.41
- Expanded runtime & compiler support, improved toolchain installer stability and SHA-256 verification.
- **APK:** `CodeEditor-v1.41.apk` (`3,642,662 bytes`)

---

## CodeEditor v1.40
- Initial stable release with 15+ offline languages (C, C++, Python, Java, Rust, Node.js, Go, PHP, Ruby, Lua, Kotlin, C#, Bash), built-in Termux `aarch64` terminal, and syntax-highlighting editor.
- **APK:** `CodeEditor-v1.40.apk` (`3,594,560 bytes`)
