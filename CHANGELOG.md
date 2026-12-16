# Changelog

All notable changes to **CodeEditor IDE (`app.code.editor`)** are documented in this file.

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
