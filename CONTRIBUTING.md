# Contributing to CodeEditor IDE

Thank you for helping improve **CodeEditor IDE**! We welcome bug reports, documentation improvements, and pull requests.

---

## 1. Getting Started

1. **Fork** the repository on GitHub (`raj40870-pixel/CodeEditor-IDE`) and clone your fork.
2. Open the project in **Android Studio** (or build via Gradle CLI):
   ```bash
   ./gradlew assembleRelease --offline   # or ./gradlew assembleDebug
   ```
3. Create a dedicated feature/fix branch from `main`:
   ```bash
   git checkout -b fix/your-issue-name
   ```

---

## 2. Pull Request Guidelines

- **Explain what changed and why** in your PR description.
- **Test your changes** on an `aarch64` Android device (fresh install or upgrade) and include screenshots or command output when relevant.
- **Keep secrets out of Git:** Never commit API keys, signing keystores (`*.jks`), `keystore.properties`, `local.properties`, or personal data.
- **Verify third-party licenses:** Do not paste code from unknown sources without checking license compatibility with **GPL-3.0**.

---

## 3. Licensing of Contributions

By submitting a pull request to this repository, you agree that your contributions will be licensed under the project's **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).

---

## 4. Contact

- **Project Email:** `codeeditor.mobile.ide@gmail.com`
- **Issues:** Use the [GitHub Issue Templates](.github/ISSUE_TEMPLATE/) for bug reports and feature requests.
