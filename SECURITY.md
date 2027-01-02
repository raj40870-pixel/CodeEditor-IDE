# Security Policy

## Supported Versions

| Version | Status | Security Support |
| :--- | :--- | :--- |
| **v1.43.4** | Upcoming (Not Yet Released) | Security-hardened build in preparation |
| **v1.43.2** | Early Download (GitHub Releases) | Supported (pending Indus Appstore review) |
| **v1.43.1** | Live Release (Website & Indus Appstore) | Supported |
| **v1.43** | Previous Release | Critical fixes only |
| **v1.40 – v1.42** | Historical | Upgrade recommended |

---

## Reporting a Vulnerability

Please **do not** disclose exploitable security vulnerabilities in public GitHub issues.

Instead, report them privately by email:
- **Security Contact:** `codeeditor.mobile.ide@gmail.com`
- **Subject:** `[SECURITY] Brief description`

Please include:
- Steps to reproduce the issue
- Affected version (`versionName` / `versionCode`)
- Potential impact and any suggested fix

We aim to acknowledge reports within **3–5 days** and coordinate a fix before public disclosure.

---

## Security Architecture Notes

- **API Keys & GitHub Tokens (BYOK):** User-supplied AI API keys and GitHub PATs are encrypted locally on-device using hardware-backed `AndroidKeyStore` (`AES-256-GCM`) via `SecureTokenVault` (no plain-text fallback on encryption failure) and are never transmitted to any CodeEditor server. GitHub `askpass` credentials are scoped strictly to `github.com` with `core.hooksPath=/dev/null` during authenticated Git operations.
- **Package & Bootstrap Downloads:** On-demand toolchains, the Termux bootstrap archive (`bootstrap-aarch64.zip`), and the pinned `install.sh` script are downloaded over HTTPS and verified using **SHA-256** checksums (with Zip-Slip canonical path checks) before extraction or execution.
- **Workspace, Local Server & Terminal Sandboxing:** Built-in AI file/folder tools are restricted to the active project workspace (`resolveSafe`), and AI `run_project_file` / code-execution commands require explicit user confirmation. `LocalWebServer` enforces `File.separator` canonical path boundaries, blocks dotfiles (`.env`, `.git`), and omits wildcard CORS (`*`). Binary cache cleanup (`BinaryCacheManager`) is restricted strictly to `$HOME/.bin_cache`.
