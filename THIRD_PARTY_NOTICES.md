# Third-Party Notices & Package Inventory

CodeEditor IDE (`app.code.editor`) separates its own application source code (licensed under **GPL-3.0**) from third-party libraries and downloadable runtime/compiler archives.

> **Disclaimer:** CodeEditor IDE is an independent open-source project. It is **not** officially affiliated with, sponsored by, or endorsed by Termux or any university.

---

## 1. Android / Gradle Dependencies

| Component | Purpose | License |
| :--- | :--- | :--- |
| AndroidX (`appcompat`, `constraintlayout`, `core-ktx`, `documentfile`, `room`) | UI, storage & local persistence | Apache-2.0 |
| Material Components for Android | Material UI widgets | Apache-2.0 |
| Kotlin & `kotlinx.coroutines` | Language runtime & async execution | Apache-2.0 |
| OkHttp, Retrofit, Moshi | Networking & JSON parsing | Apache-2.0 |
| Firebase BoM (`firebase-ai`, `firebase-appcheck`) | Optional Firebase / App Check SDK | Apache-2.0 |
| JUnit / Robolectric / Espresso / Roborazzi | Testing utilities | EPL-1.0 / MIT / Apache-2.0 |

---

## 2. Embedded Linux Userland & On-Demand Toolchains (`aarch64`)

On-demand language toolchains are downloaded over HTTPS from the companion package archive repository:
- **Archive Source:** `https://github.com/raj40870-pixel/library/releases/tag/v1.3.1`
- **Verification:** Each archive is checked against its expected **SHA-256** checksum in [`ToolchainInstaller.java`](app/src/main/java/com/rajkumar/codereditor/terminal/ToolchainInstaller.java) before extraction.
- **Origin & Modification Status:** Prebuilt `aarch64` packages sourced from the [Termux](https://termux.dev/) ecosystem and upstream open-source compiler projects, packaged as standalone ZIP archives for on-demand extraction into the app's private `files/usr` directory.

| Target | Display Name | Upstream / Ecosystem | License (Typical) |
| :--- | :--- | :--- | :--- |
| `c_cpp` | Clang / LLVM C & C++ | LLVM / Termux | Apache-2.0 WITH LLVM-exception |
| `python` | Python 3 | Python Software Foundation / Termux | PSF-2.0 |
| `java` | OpenJDK 21 | OpenJDK / Termux | GPL-2.0-with-classpath-exception |
| `nodejs` | Node.js | OpenJS Foundation / Termux | MIT |
| `deno` | Deno | Deno Land / Termux | MIT |
| `bun` | Bun | Oven / Termux | MIT |
| `go` | Go (Golang) | The Go Authors / Termux | BSD-3-Clause |
| `rust` | Rust (`rustc` / `cargo`) | The Rust Project / Termux | MIT OR Apache-2.0 |
| `kotlin` | Kotlin Compiler | JetBrains | Apache-2.0 |
| `csharp` | Mono (C#) | Mono Project / Termux | MIT |
| `php` | PHP Interpreter | The PHP Group / Termux | PHP-3.01 |
| `ruby` | Ruby Interpreter | Ruby / Termux | BSD-2-Clause OR Ruby |
| `lua` | Lua 5.4 | PUC-Rio / Termux | MIT |
| `perl` | Perl 5 | Perl Foundation / Termux | Artistic-1.0-Perl OR GPL-1.0-or-later |
| `dart` | Google Dart SDK | Dart / Google | BSD-3-Clause |
| `zig` | Zig | Zig Software Foundation | MIT |
| `prolog` | SWI-Prolog | SWI-Prolog | BSD-2-Clause |
| `nasm` | NASM | The NASM Authors | BSD-2-Clause |
| `tcl` | Tcl (`tclsh`) | Tcl Core Team | TCL |
| `elixir` / `erlang` | Elixir & Erlang/OTP | Elixir / Ericsson | Apache-2.0 |
| `groovy` | Apache Groovy | Apache Software Foundation | Apache-2.0 |
| `racket` | Racket | Racket | MIT OR Apache-2.0 |
| `nim` | Nim | Nim | MIT |
| `crystal` | Crystal | Crystal | Apache-2.0 |
| `fortran` | LFortran | LFortran | BSD-3-Clause |
| `gawk` | GNU AWK | GNU Project | GPL-3.0-or-later |
| `swift` | Swift | Swift.org / Termux Android | Apache-2.0 |
| `ldc` | D (`ldc2`) | LDC / D Language | BSD-3-Clause |
| `scala` | Scala 3 (Dotty) | EPFL / Lightbend | Apache-2.0 |
| `gleam` | Gleam | Gleam | Apache-2.0 |
| `valac` | Vala | GNOME | LGPL-2.1-or-later |
| `gnucobol` | GnuCOBOL | GNU Project | GPL-3.0-or-later |
| `guile` | GNU Guile | GNU Project | LGPL-3.0-or-later |
| `sbcl` | Steel Bank Common Lisp | SBCL | Public Domain / BSD |
| `gforth` | GNU Forth | GNU Project | GPL-3.0-or-later |
| `powershell` | PowerShell (`pwsh`) | Microsoft | MIT |
| `zsh` / `fish` | Zsh & Fish Shells | Zsh / Fish | MIT-like / GPL-2.0 |
| `octave` | GNU Octave | GNU Project | GPL-3.0-or-later |
| `proot` | PRoot | PRoot / Termux | GPL-2.0-or-later |

For full license texts of individual packages, refer to their respective upstream repositories and the `LICENSE` / `COPYING` notices included in each package archive.
