# Security Policy

## Supported Versions

| Version | Status | Security Support |
| :--- | :--- | :--- |
| **v1.43.2** | Available on GitHub Releases · Upcoming on Indus Appstore (`versionCode = 42`) | Supported (Current Final) |
| **v1.43.1** | Live on Indus Appstore & GitHub Releases | Supported |
| **v1.40 – v1.43** | Historical / Deprecated | Upgrade to v1.43.2 recommended |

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

- **API Keys (BYOK):** User-supplied AI API keys are encrypted locally on-device using hardware-backed `AndroidKeyStore` (`AES-256-GCM`) and are never transmitted to any CodeEditor server.
- **Package Downloads:** On-demand toolchains are downloaded over HTTPS and verified using **SHA-256** checksums before extraction.
- **Workspace & Terminal Sandboxing:** Built-in AI file/folder tools are restricted to the active project workspace (`resolveSafe`) and cannot browse external device directories. AI `run_terminal` commands are filtered by `validateTerminalCommand` (blocking `$PREFIX`, `/usr`, `/data/data`, `shared_prefs`, `keystore`, `curl|sh`, and package removal) with a 45s timeout and 200 KB output cap.
