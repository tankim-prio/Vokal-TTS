# PROJECT_STATUS.md — Vokal TTS

_Last updated: 2026-12-04 (session 1)_

Status words: **Completed · Tested · Partially implemented · Planned · Blocked · Deferred**

## Current phase: Phase 1 — Project setup

| Item | Status | Notes |
|---|---|---|
| CLAUDE.md, PROJECT_STATUS.md, README and docs | Completed | |
| Android project (Kotlin, Compose, Material 3) | Completed | Compiles on GitHub Actions |
| `:core:domain` recording-package rules + unit tests | Tested | 11/11 passed locally; `:core:domain:test` + `testDebugUnitTest` passed on GitHub Actions run 47357186160 |
| App shell: splash, 5-tab bottom navigation, Home, Settings | Completed (not yet phone-tested) | Theme + language settings are real and persisted; other screens show honest "planned" states |
| GitHub Actions debug build workflow | Tested | Run 47357186160 succeeded in 4 min 35 s; actions updated to Node 24 versions afterwards |
| First installable APK | Completed | `vokal-tts-debug-apk` artifact, 11.8 MB zip, kept 7 days |
| Owner phone install test | Planned | Waiting for owner (checklist in docs/TESTING.md) |

## Actual build results
- 2026-12-04 — GitHub Actions run 47357186160 (commit e9db350): ✅ success, 4 min 35 s. Unit tests ✅, assembleDebug ✅, lintDebug ✅ (no errors). Warnings: Node 20 action deprecation (fixed by moving to checkout@v6, setup-java@v5, gradle/actions@v5, upload-artifact@v6) and 3 Kotlin annotation-target warnings (fixed with `@param:`).
- 2026-12-04 — GitHub Actions run 47358237821 (commit 9633ba9): ✅ success, 0 warnings. **Latest APK to install.**

## Actual test results
- Domain unit tests: 11/11 passed (local run and cloud run).
- App unit tests (`PreferencesParsingTest`): passed on cloud run.
- Real-device tests: not yet done.

## Upcoming phases
2. AI feasibility testing (free notebooks) · 3. Interface foundation · 4. Guided recording ·
5. Audio intelligence · 6. Personal voice creation · 7. Voice Designer · 8. TTS engine ·
9. Voice library & upgrades · 10. Audio Studio · 11. Projects & storage · 12. Privacy & safety ·
13. Complete testing · 14. Personal-use APK · 15. Play Store preparation (owner approval required)

## Known limitations
- Fonts: the app currently uses the phone's system fonts (Roboto + the system Bangla font). Bundling Inter and Noto Sans Bengali is planned for Phase 3 (both are SIL OFL licensed — to be verified when added).
- No AI engine is integrated yet. Nothing in the app generates speech yet, and the app says so.
- The Claude workspace cannot download Android dependencies, so all compilation is verified only on GitHub Actions.

## Unresolved technical questions / blockers
- Can Qwen3-TTS 0.6B run acceptably on the owner's phone? (Phase 2)
- IndicF5 commercial-use status (personal use is fine). (Phase 2)
- MP3 encoder choice and licence. (Phase 10)
- Owner's phone model / Android version / RAM — not yet provided.

## Owner actions needed
1. ~~Create GitHub repository~~ Done: `tankim-prio/Vokal-TTS` (public).
2. After the first build: download and install the APK (see `docs/BUILD.md`).

## Free-resource usage
- Additional expenditure so far: **$0**.
- GitHub Actions: repository is public, so standard-runner builds are free and unlimited. Build duration will be measured on the first run.
- If the repo is ever made private: 2,000 free minutes/month; keep the Actions budget at $0.
