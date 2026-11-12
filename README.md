# CodeEditor IDE 🚀
### *A Powerful, Standalone Multi-Language Mobile IDE & Compiler for Android*

[![Official Website](https://img.shields.io/badge/Official_Website-Live_on_Vercel-000000?style=for-the-badge&logo=vercel&logoColor=white)](https://code-eidter-apk-website.vercel.app/)
[![Indus Appstore](https://img.shields.io/badge/Indus_Appstore-Live_on_Store-00C853?style=for-the-badge&logo=googleplay&logoColor=white)](https://www.phonepeappstore.com/apps/education/code-editor/app.code.editor/?page=details&id=app.code.editor)
[![Latest Release](https://img.shields.io/badge/Latest_Release-v1.40_Live-success?style=for-the-badge&logo=android&logoColor=white)](https://code-eidter-apk-website.vercel.app/)
[![Platform](https://img.shields.io/badge/Platform-Android_7.0_to_16-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://android.com)
[![Languages](https://img.shields.io/badge/Languages-14+-blue?style=for-the-badge&logo=codeforces&logoColor=white)](#-supported-languages--starter-files)
[![Compiler CDN](https://img.shields.io/badge/Compiler_Library-Official_CDN-purple?style=for-the-badge&logo=gnubash&logoColor=white)](https://github.com/raj40870-pixel/library)
[![License](https://img.shields.io/badge/License-MIT-orange?style=for-the-badge)](LICENSE)
[![Source Backup](https://img.shields.io/badge/Source_Backup-Latest_ZIP-blueviolet?style=for-the-badge&logo=archive&logoColor=white)](TermCode-IDE-Latest-Source.zip)

---

## 🌐 Official Website Portal

Download the APK, view visual setup tutorials, and explore compiler documentation exclusively on our official web portal:

- 🔗 **Official Website Portal**: [https://code-eidter-apk-website.vercel.app/](https://code-eidter-apk-website.vercel.app/)
- 🏪 **Official Store Listing (Indus Appstore)**: [CodeEditor IDE on Indus Appstore](https://www.phonepeappstore.com/apps/education/code-editor/app.code.editor/?page=details&id=app.code.editor)
- 📱 **Live on Store**: Version 1.40 (versionCode 37, Target SDK 36 Compatibility Mode, package `app.code.editor`) — Officially Published & Live on Indus Appstore.
- 🗃️ **Direct APK Download**: [CodeEditor-v1.40.apk](https://code-eidter-apk-website.vercel.app/apk/CodeEditor-v1.40.apk) | [Latest APK](https://code-eidter-apk-website.vercel.app/apk/CodeEditor-latest.apk)
- 🗃️ **Compiler Toolchains CDN**: [Library Toolchain Packages](https://github.com/raj40870-pixel/library)

---

## 🚀 What's New in Version 1.40 (versionCode 37) - Officially Published & Live!

- 🌐 **Built-in Linux Environment CDN Integration**:
  - **Direct Official CDN Download**: Full official Linux bootstrap environment (`bootstrap-aarch64.zip`, 32.8 MB) is now hosted directly on the official `library` CDN (`v1.3.1`), eliminating external Termux server 504 Gateway Time-out errors.
  - **Multi-Hop Network Redirect Engine**: Upgraded `TermuxBootstrapInstaller.java` with automatic multi-hop redirect resolution (up to 6 hops) and 45s/60s network timeouts for fast, resilient installation.
- ⚡ **Multi-Hop CDN Redirect Handling for Compiler Toolchains**:
  - Upgraded `ToolchainInstaller.java` to support multi-hop redirect chains across GitHub CDN and Azure cloud storage blobs.
  - Generous timeouts (45s connect, 120s read) and real SHA-256 integrity verification ensuring zero corrupted toolchain downloads.
- 🏪 **Indus Appstore Version Code 37 Compliance**:
  - Incremented `versionCode` to 37 and `versionName` to `1.40` for seamless in-progress app update submission on Indus Appstore (PhonePe) without draft conflicts.
- 🛠️ **Smart Java Class Sync to Build Cache (`$HOME/.bin_cache`)**:
  - Zero duplicate files in user workspaces by routing class compilation and symbol artifacts to an isolated cache.
  - Automated 24-hour cache lifecycle and exact filename preservation.
- 🛠️ **Official Terminal `install.sh` Integration**:
  - Deployed official `install.sh` on `main` branch of library repository for terminal-based toolchain installations supporting both `app.code.editor` and custom `$PREFIX` paths.

---



## 🚀 What's New in Version 1.4.9 (versionCode 36)

- 🛠️ **Smart Java Class Sync to Build Cache (`$HOME/.bin_cache`)**:
  - **Zero Duplicate Files in User Workspace**: Completely resolved the duplicate Java file creation bug where running files like `class.java` or `main.java` previously generated extra `.java` source files in the project directory.
  - **Isolated Build Cache Execution**: All class synchronization and compilation artifacts are strictly routed to the isolated `$HOME/.bin_cache` sandbox, keeping user workspace pristine.
  - **Exact Filename Retention**: File creation preserves exact user-typed names without forced casing modifications.
  - **Automated 24-Hour Cache Lifecycle**: Temporary compilation artifacts in `$HOME/.bin_cache` are managed and automatically purged after 24 hours.

---

## 🚀 What's New in Version 1.4.8 (versionCode 35)

- ⚡ **Target SDK 36 (Android 16 Developer / Next-Gen Preview Support & Store Compliance)**:
  - **Upgraded `targetSdkVersion` to 36 (versionCode 35)**: Full forward-compatibility with Android 16 (API 36) runtime environments and modern app store compliance standards.
  - **Enhanced PRoot & Sandboxed Execution Pipeline**: Optimized runtime execution layer and PRoot virtualization for strict W^X enforcement on Android 14–16 devices.
  - **App Store Draft & Re-upload Fix**: Clean release build allowing seamless publishing and updating across global and regional Android app marketplaces without draft conflicts.
  - **Rock-Solid Multi-Language Runtime**: Unbroken standalone offline compiler support across all 15+ supported programming languages (C, C++, Java, Kotlin, Python, Node.js, Go, Rust, C#, PHP, Ruby, Lua, Shell, HTML/JS).

---

## 🚀 What's New in Version 1.4.7 (versionCode 34)

- 🛡️ **Indus Appstore & Android Store Compliance Build**:
  - **Removed `REQUEST_INSTALL_PACKAGES`**: Fully removed sensitive package installation permission from `AndroidManifest.xml` to comply with app store developer policies.
  - **Self-Contained Sandboxed Toolchains**: All 15+ compiler toolchains, interpreters, runtimes, and user packages continue to install cleanly inside sandboxed internal storage (`files/usr/`) with zero system permission requirements.
  - **Clean Web-Directed Update Flow**: Refactored `AppUpdateManager` to seamlessly direct users to the official web portal for app updates without prompting for invasive package install permissions.
  - **Privacy & Security Audit**: Fully sanitized metadata, endpoints, and external contacts.

---

## 🚀 What's New in Version 1.4.6 (versionCode 33)

- 📦 **Standardized Modern Package Name (`app.code.editor`)**:
  - Transitioned package namespace to `app.code.editor` for clean, professional store listings (Indus Appstore & Google Play compliance).
  - Fully detached from legacy developer handles with zero dots/formatting conflicts.
  - Retained full cryptographic signing keystore compatibility and FileProvider authorities.

---

## 🚀 What's New in Version 1.4.5 (versionCode 32)

- ⚡ **Pure Java Kotlin Compilation Engine (Zero-Bash Dependency)**:
  - **Eliminated `bash: inaccessible or not found`**: Compiles Kotlin source files directly using OpenJDK 21 runtime and the standalone `kotlin-compiler.jar` (`org.jetbrains.kotlin.cli.jvm.K2JVMCompiler`), entirely bypassing external bash shell script dependencies and packaging into `$HOME/.bin_cache/app.jar` with native `java -jar` execution.
- ⚡ **Direct Mono C# (`mcs.exe`) Compilation Engine**:
  - **Eliminated Exit Code 126 (`/data/data/com.termux/files/usr/bin/mcs: No such file or directory`)**: Bypasses the broken Termux shell shebang by executing `mono` directly with `mcs.exe` (`mono "$MONO_PATH/mcs.exe" "$sourcePath" -out:"$exe"`), providing flawless C# compilation and execution across all Android devices.
- ⚡ **Universal Shell Script (`.sh`) Execution**:
  - Updated `ShellRunner` with transparent fallback to Android's native `/system/bin/sh` whenever Termux `bash` is not installed, allowing `.sh` scripts to run out of the box.
- 🛡️ **Self-Healing Environment Wrappers & PRoot Sysroot Enhancements**:
  - Automatically provisions self-healing `/bin/sh` and `/bin/bash` wrapper scripts in `$PREFIX/bin` during initialization.
  - Added `-b /system/bin/sh:/bin/sh` and `-b usr/etc:/etc` mounts into PRoot execution sandbox with automatic `MONO_PATH` configuration.

---

## 🚀 What's New in Version 1.4.4 (versionCode 31)

- ⚡ **Kotlin (`kotlinc`) Execution via Bash Engine**:
  - **Eliminated Syntax Error on Line 29**: Fixed `/usr/opt/kotlin/bin/kotlinc[29]: syntax error: unexpected operator/operand '=~'` by routing `kotlinc` execution directly through `bash`, ensuring regex matching and argument arrays run seamlessly under OpenJDK 21 without Android `/system/bin/sh` shell interpreter conflicts.
  - **Full Java Dependency Preservation**: Compiles Kotlin source cleanly using the official Kotlin compiler toolchain (`-include-runtime -d $HOME/.bin_cache/app.jar`) and executes natively with `java -jar`.
- 🌐 **Manual Website-Driven Update Portal & Zero Auto-Update Intrusions**:
  - **Auto-Update on App Launch Disabled**: Removed automatic update popups on app startup for store compliance and uninterrupted developer workflow.
  - **Manual Version Verification ("🔎 Check Latest Version")**: Fetches live version metadata from the official portal and provides a direct, policy-compliant link to the website download portal.
- 🎨 **Adaptive Toolbar Auto-Sizing**:
  - Added uniform auto-sizing to toolbar project title to prevent title truncation across different screen widths.

- ⚡ **Zero-ELOOP Toolchain Extraction & Bulletproof Symlink Handling**:
  - **Bionic `realpath()` ELOOP Elimination**: Fixed `Too many symbolic links encountered` by removing canonical path evaluations in `ToolchainInstaller.resolveArchiveEntry()`, allowing Clang, GCC, and Rust packages to unpack 100% cleanly without crashing halfway.
  - **Non-Fatal Symlink & Directory Collision Tolerance**: Implemented recursive directory unlinking (`deleteRecursively`) and safe preservation for preexisting directories (such as `lib/clang/latest` vs `21`), ensuring no package installation fails due to filesystem edge-cases.
  - **Standalone Dynamic Linker Materialization**: Converts all critical shared libraries (`.so`) into standalone physical ELF binaries, eliminating runtime linker namespace lookup failures across Android 10-15.
  - **Expanded Storage Bindings**: Automatically mounts `/storage` and `/sdcard` into PRoot sandbox for seamless file access across internal and external mobile storage.
  - **Rock-Solid Target SDK 34 W^X Bypass**: Full native execution of compiled C, C++, Rust, Go, Python, and Java programs under Target SDK 34 without SELinux process blocking.

---

## 🚀 What's New in Version 1.4.2 (versionCode 29)

- ⚡ **Physical Shared Library Materialization Engine (Zero-Symlink Failures)**:
  - **100% Robust Library Resolution**: Resolves Android Bionic Linker namespace failures (`CANNOT LINK EXECUTABLE "clang++": library "libz.so.1" not found in namespace (default)`) across all compilers by converting every `.so` symlink into a standalone physical ELF binary.
  - **Comprehensive Multi-Path Fallback**: Automatically restores missing critical DT_NEEDED libraries (`libz.so.1`, `libzstd.so.1`, `liblzma.so.5`, `libxml2.so.16`, `libLLVM.so`, `libncursesw.so.6`) from versioned toolchain binaries, package sysroots, and platform system fallbacks (`/system/lib64/libz.so`).
  - **Clang Builtin Header Autolink**: Preserves Clang 21 compiler header resolution (`stddef.h`, `stdarg.h`) under `usr/lib/clang/latest` for zero-configuration C and C++ compilation.
  - **Universal 14+ Multi-Language Execution**: Full offline execution stability for C, C++, Java, Python, Rust, Go, Node.js, Kotlin, C# Mono, PHP, Ruby, Lua, and Shell.

---

## 🚀 What's New in Version 1.4.1 (versionCode 28)

- ⚡ **Universal Multi-Language Execution Stability Across All 14+ Languages**:
  - **Clean PRoot Sysroot & Linker Warning Fix**: Eliminated `proot warning: can't sanitize binding "/linkerconfig": Permission denied` by removing restricted root filesystem bindings on Android 10+.
  - **Python Quoted Path Support**: Added complete shell quotation for filenames with spaces and special characters in Python execution commands.
  - **Rust Real-Time Output Streaming**: Added automatic `stdbuf -o0 -e0` streaming support to Rust compilation runner for live terminal output without buffering lags.
  - **Rock-Solid Target SDK 34 Compatibility Mode**: Seamless Linux compiler execution on Android 10-15 without namespace conflicts.

---

## 🚀 What's New in Version 1.4.0 (versionCode 27)

- ⚡ **Seamless Linux Compilers & PRoot (Target SDK 34 Compatibility Mode)**:
  - Configured `targetSdk = 34` with `compileSdk = 36` to activate Android OS Linker Compatibility Mode.
  - Resolved libc++ header lookup and Clang builtin includes (`stddef.h`, `stdarg.h`) inside PRoot environment by mounting complete compiler `/lib` and `/include` sysroots alongside `/data/data/com.termux/files/usr` compatibility aliases.
  - Completely resolves Android dynamic linker crashes (`empty/missing DT_HASH/DT_GNU_HASH in libproot.so`) so C, C++, and Python offline compilers execute cleanly without errors.
- 🔄 **Direct In-App Automatic Updates from Official Website**:
  - Automatically checks `version.json` on the official website.
  - One-tap direct APK download with progress dialog and automated package installer launch right inside the app.
- 📱 **Full Edge-to-Edge & System WindowInsets Fix**:
  - **Status Bar Collision Fixed**: Resolved status bar overlap on modern Android devices. Top IDE toolbar and Explorer drawer header properly pad below the system clock, battery, and camera punch-holes.
  - **Navigation Bar Collision Fixed**: Bottom accessory bar (symbols & keywords) and terminal command input sit safely above the system navigation bar and gesture pill.
  - **IME / Keyboard Insets**: Dynamically adjusts content when the soft keyboard appears.
- 🎨 **Refined Toolbar Sizing**: Optimized spacing for PASTE, TERM, RUN, and Save buttons; title scales gracefully without truncation.
- 🛠️ **Clean Package Identity**: Strictly built under `com.rajkumar.codereditor`.

---

## 🚀 What's New in Version 1.3.5

- ⌨️ **Comprehensive 39-Key Accessory Symbol Bar**:
  Never toggle Android soft-keyboard symbol layouts again! Directly accessible above the keyboard with smooth horizontal scrolling:
  `Tab`, `.`, `:`, `;`, `,`, `=`, `{}`, `()`, `[]`, `{`, `}`, `(`, `)`, `[`, `]`, `"`, `'`, `/`, `\`, `+`, `-`, `*`, `%`, `!`, `&`, `|`, `<`, `>`, `?`, `@`, `#`, `$`, `_`, `^`, `~`, `` ` ``, `->`, `=>`, `::`.
  Includes individual brackets and quote insertion without accidental auto-closing conflicts.
- ☕ **Smart Java Case Auto-Correction Engine**:
  Solves mobile soft-keyboard auto-capitalization and case-sensitivity typing friction:
  - **Keyword Auto-Lowercase**: Automatically converts mobile-capitalized keywords (`Public` ➔ `public`, `Class` ➔ `class`, `Static` ➔ `static`, `Void` ➔ `void`, `Int` ➔ `int`, `If` ➔ `if`, `For` ➔ `for`, `Return` ➔ `return`).
  - **Standard Class Auto-PascalCase**: Corrects frequently typed lowercase Java standard library classes (`system.` ➔ `System.`, `string` ➔ `String`, `scanner` ➔ `Scanner`, `math.` ➔ `Math.`, `arraylist` ➔ `ArrayList`, `hashmap` ➔ `HashMap`, `@override` ➔ `@Override`).
  - **Context-Aware Safety**: Automatically ignores text inside string literals (`"..."`) and comments (`//`, `/* */`).
  - **Full-Document Save Fix**: Automatically verifies and cleans Java casing upon saving or running code.
- ⚙️ **Java Smart Case Toggle in Settings**:
  Easily turn Java Smart Case Auto-Fix ON or OFF anytime in **Editor Settings & Themes**.

---

## 🚀 What's New in Version 1.3.4

- ⏱️ **Code Execution Timer & Exit Code Benchmark**:
  Real-time execution duration benchmark (with millisecond precision) and process exit code are automatically printed in the terminal upon program completion (`[⚡ Finished in 0.18s | Exit code 0]`).
- 🎨 **5 Professional Dark Code Editor Themes**:
  Personalize your editor from **Settings -> Themes**:
  - **VS Code Dark**: The classic, beloved developer dark theme.
  - **Dracula**: High-contrast dark theme with vibrant purples, pinks, and cyans.
  - **Monokai Pro**: Warm, focused aesthetic with crisp syntax contrast.
  - **One Dark Pro**: Atom-inspired balanced pastel color palette.
  - **Matrix Neon**: Cyberpunk terminal style with electric-green glow.
- ⚡ **Smart Auto-Closing Brackets & Quotes**:
  Automatic pair completion for `()`, `{}`, `[]`, `""`, and `''`. Pressing **Enter** inside `{}` automatically produces a standard 4-space indented block with the closing bracket placed neatly on the next line.
- 🧹 **Clean & Distraction-Free Mobile Toolbar**:
  Streamlined toolbar layout designed specifically for fast mobile coding without cluttered floating buttons.
- 🔄 **In-App Direct Auto-Update Engine (`versionCode: 9`)**:
  Check for the latest updates directly from the app's three-dots (⋮) menu. Seamlessly downloads APK updates with a live 0%–100% progress dialog and launches the package installer.
- ⚡ **SELinux W^X Permission Compatibility (SDK 28)**:
  Corrected execution policy targeting Android SDK 28, completely resolving SELinux `Permission denied (error 13)` when running offline compilers (Clang, GCC, OpenJDK, Python, Rust, Go, Node.js).
- 📁 **Smart Binary Isolation (`.bin_cache`)**:
  Compiled artifacts (`main.out`, `.class` binaries) automatically route to a hidden cache directory (`$HOME/.bin_cache`). Your project workspace remains 100% clean.
- ⏳ **24-Hour Binary Auto-Purge Policy**:
  Compiled artifacts older than 24 hours in `.bin_cache` are automatically cleaned up on launch, saving device storage.
- ↔️ **Smooth Horizontal Code Scrolling & Multi-Touch Scaling**:
  Two-dimensional panning with pinned line numbers and fluid pinch-to-zoom editor font scaling.

---

**CodeEditor IDE** is an all-in-one, standalone development environment designed specifically for Android smartphones and tablets. It combines a feature-rich multi-tab code editor, a full-featured Linux terminal subsystem, and an automated cloud compiler package manager.

Unlike ordinary mobile editors that rely on remote cloud compile servers or require third-party terminal apps, **CodeEditor IDE executes code directly on your device** inside a secure sandboxed Linux userland environment.

---

## 🛠️ Supported Languages & Starter Files

CodeEditor IDE comes pre-configured with templates, syntax highlighting, and automated execution runners for all major programming languages:

| Language | Default Filename | Compiler / Runtime | Execution Mode | Description |
| :--- | :--- | :--- | :--- | :--- |
| **C** | `main.c` | Clang (LLVM) | Native ARM64 / x86 Binary | Real-time unbuffered interactive I/O (`printf`, `scanf`) |
| **C++** | `main.cpp` | Clang++ (C++17/20) | Native ARM64 / x86 Binary | Interactive I/O (`std::cout`, `std::cin`) |
| **C#** | `Program.cs` | Mono Compiler (`mcs`) | Mono CLI (`mono`) | .NET C# runtime execution |
| **Python** | `main.py` | Python 3.12+ | Direct Interpreter | Scientific & general scripting with unbuffered output (`-u`) |
| **Java** | `Main.java` | OpenJDK 21 (`javac`) | Java Virtual Machine (`java`) | Auto-matches `public class <Name>` file naming |
| **JavaScript** | `main.js` | Node.js (V8) | Node.js Runtime | Modern ES6+ JavaScript execution |
| **TypeScript** | `main.ts` | TypeScript (`ts-node`) | Node.js Runtime | Typed JavaScript execution |
| **Go** | `main.go` | Go Toolchain | `go run` | High-performance Go compiled execution |
| **Rust** | `main.rs` | Rustc (LLVM backend) | Native Binary | Direct Rust compilation and execution |
| **Kotlin** | `Main.kt` | Kotlin Compiler (`kotlinc`) | JVM Archive Runner | Native Kotlin on OpenJDK JVM |
| **PHP** | `index.php` | PHP 8+ | PHP CLI Interpreter | Server-side scripting |
| **Ruby** | `main.rb` | Ruby 3+ | Ruby MRI Interpreter | Script execution |
| **Lua** | `main.lua` | Lua 5.4 | Lua Standalone | Lightweight scripting |
| **HTML / Web** | `index.html` | Background Web Server | Live In-App Browser Preview | **HTML, CSS (`style.css`), & JavaScript** integrated with live localhost web preview |
| **Full-Stack Node.js** | `package.json` | Node.js + NPM | `npm install && npm start` | Runs full-stack backend servers & web apps |

> [!NOTE]
> For **HTML / Web projects**, a single project seamlessly runs **HTML, CSS (`style.css`), and JavaScript (`main.js` / `script.js`)** together. The IDE automatically boots an in-app background web server and opens a live interactive browser preview dialog.

---

## ✨ Key Features

- **⚡ Zero-Config Toolchain Installer**:
  When you tap **Run**, the IDE checks whether the required compiler or interpreter is installed. If missing, a clean **0%–100% progress dialog** automatically downloads and configures the optimized toolchain directly from the CDN and runs your code instantly upon completion.
- **💻 Embedded Terminal & Linux Userland**:
  Full ANSI/VT100 terminal emulation powered by a native pseudo-terminal (PTY) and Linux userland. Supports standard shell commands, file operations, and package management.
- **📁 Smart File Explorer & Multi-Tab Editor**:
  - Open, create, rename, and delete files and folders.
  - Multi-tab file switching with automatic unsaved-change protection.
  - Device storage integration: open folders and files directly from your phone's storage.
  - Class & binary synchronization: compiled `.class` and `.out` files appear live in the file tree.
- **🌐 In-App Web Preview**:
  Instant live preview for HTML/CSS/JS web pages with refresh, back, and address bar controls.
- **🚀 Full-Stack Node.js Support**:
  Detects `package.json`, automatically runs `npm install` (if `node_modules` is missing), and starts your server via `npm start`.

---

## 🏗️ Architecture & How It Works

```mermaid
flowchart TD
    User([User taps 'Run' button]) --> Detect[Language & File Extension Detection]
    Detect --> CheckToolchain{Compiler/Runtime Installed?}
    CheckToolchain -- No --> CDN[Download from CDN with 0-100% Progress Bar]
    CDN --> Install[Extract toolchain into private app storage /usr]
    Install --> Exec
    CheckToolchain -- Yes --> Exec[Compile & Execute in Termux PTY]
    Exec --> Terminal[Interactive Output & User Stdin in Terminal]
    Exec --> WebCheck{Is HTML or Web Project?}
    WebCheck -- Yes --> WebServer[Start Background HTTP Server on Port 8080]
    WebServer --> Preview[Open In-App Web Preview Dialog]
```

---

## 📦 How to Build APK from Source

Follow these simple steps to clone the repository and build your own APK:

### 1. Prerequisites
- **Git**: Installed on your system ([Download Git](https://git-scm.com/))
- **Java Development Kit (JDK)**: JDK 17 or higher ([Download JDK](https://adoptium.net/))
- **Android Studio** (Recommended): Hedgehog / Iguana / Ladybug or newer ([Download Android Studio](https://developer.android.com/studio))
  - Android SDK Platform 34 (Android 14)
  - Android SDK Build-Tools 34.0.0
  - NDK (Side by side)

---

### 2. Clone the Repository

Open your terminal or command prompt and run:

```bash
git clone https://github.com/raj40870-pixel/code-eidter-app.git
cd code-eidter-app
```

---

### 3. Build the Debug APK

#### Option A: Using the Command Line (Fastest)

**On Windows (PowerShell or Command Prompt):**
```powershell
.\gradlew assembleDebug
```

**On Linux or macOS:**
```bash
chmod +x gradlew
./gradlew assembleDebug
```

#### Option B: Using Android Studio
1. Open Android Studio.
2. Click **File -> Open...** and select the cloned `code-eidter-app` folder.
3. Wait for Gradle sync to complete.
4. From the top menu, select **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.

---

### 4. Locate Your Generated APK

Once the build finishes successfully, your APK will be ready at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

You can now transfer `app-debug.apk` to any Android device running Android 8.0 (Oreo) or higher and install it!

---

## 📂 Project Structure

```text
code-eidter-app/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/rajkumar/codereditor/
│   │   │   │   ├── MainActivity.java               # Main IDE controller, tabs & lifecycle
│   │   │   │   ├── editor/                         # Code editor component & highlighter
│   │   │   │   ├── runner/                         # Language runners (C, C++, Java, Rust, Go, Python, etc.)
│   │   │   │   │   ├── TemplateManager.java        # Starter code templates for all languages
│   │   │   │   │   ├── GoRunner.java               # Go compilation & execution runner
│   │   │   │   │   └── RunManager.java             # Extension-to-runner dispatcher
│   │   │   │   ├── terminal/                       # Termux terminal session, PTY & environment
│   │   │   │   │   ├── TermuxEnvironment.java      # Environment paths & variables
│   │   │   │   │   ├── TermuxBootstrapInstaller.java # Rootfs setup & initialization
│   │   │   │   │   └── ToolchainInstaller.java     # Automated toolchain package manager
│   │   │   │   └── ui/                             # File explorer tree & editor tab adapters
│   │   │   ├── res/                                # Layouts, icons, themes, and UI resources
│   │   │   └── AndroidManifest.xml                 # App permissions, activities & orientation config
│   │   └── build.gradle.kts                        # Module build configuration & dependencies
├── gradle/                                         # Gradle wrapper files
├── build.gradle.kts                                # Root build configuration
├── settings.gradle.kts                             # Project settings
└── README.md                                       # Complete documentation
```

---

## 📄 License

This project is open-source and available under the [MIT License](LICENSE).
Built with ❤️ for programmers, students, and mobile developers worldwide! 💻📱
