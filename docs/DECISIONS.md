# Technical decision record

| # | Date | Decision | Reason |
|---|---|---|---|
| 1 | 2026-12-04 | App name **Vokal TTS** (owner's choice). Stored only in `app_name` string resources. | Owner decision. Note: "Vokal" is also used by other products (incl. an AI voice tool); re-check before Play release. |
| 2 | 2026-12-04 | Application ID `io.github.tankimprio.voicestudio` | Neutral, tied to the owner's GitHub namespace; survives any future rename. |
| 3 | 2026-12-04 | **Public** GitHub repo (owner's choice; spec suggested private) + GitHub Actions on `ubuntu-latest` | Standard runners are free and unlimited for public repos — strongest $0 guarantee. Code is visible; personal data is never committed (.gitignore + rules). Can be switched to private later. |
| 4 | 2026-12-04 | Modules: `:app` + `:core:domain` only (for now) | Keeps free CI builds fast; spec allows adjusting structure. More modules when real code needs them. |
| 5 | 2026-12-04 | Manual dependency injection (`AppContainer`) | Small graph; avoids annotation processing cost. Revisit Hilt later. |
| 6 | 2026-12-04 | minSdk 26 (Android 8.0), compile/target SDK 36 | Wide device coverage; adaptive icons without PNGs; modern target for future Play rules (re-verify at release). |
| 7 | 2026-12-04 | Language switching via AppCompat per-app locales | Works on Android 8+ and uses the Android 13+ system per-app language setting. |
| 8 | 2026-12-04 | System fonts in Phase 1; bundle Inter + Noto Sans Bengali in Phase 3 | Claude workspace cannot download font files; system fonts already render Bangla on most phones. |
| 9 | 2026-12-04 | Lint runs after the APK is built and uploaded | A lint warning must not block the owner from testing; lint failures are still reported as a failed run. |
| 10 | 2026-12-04 | `android:allowBackup="false"` | Voice data must never go to cloud backups without consent. |
