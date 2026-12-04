# PROJECT_STATUS.md — Vokal TTS

_Last updated: 2026-12-04 (session 1)_

Status words: **Completed · Tested · Partially implemented · Planned · Blocked · Deferred**

## Current phase: Phase 1 — Project setup

| Item | Status | Notes |
|---|---|---|
| CLAUDE.md, PROJECT_STATUS.md, README and docs | Completed | |
| Android project (Kotlin, Compose, Material 3) | Partially implemented | Code written; waiting for first cloud build |
| `:core:domain` recording-package rules + unit tests | Tested (locally) | 11/11 passed with a local Kotlin 2.0.21 compiler + JUnit 4.13.2 on 2026-12-04; cloud run pending |
| App shell: splash, 5-tab bottom navigation, Home, Settings | Partially implemented | Theme + language settings are real and persisted; other screens show honest "planned" states |
| GitHub Actions debug build workflow | Partially implemented | Written; first run pending |
| First installable APK | Planned | Needs repository + first successful run |
| Owner phone install test | Planned | Needs APK |

## Actual build results
- None yet. (No build has been run. Do not assume success.)

## Actual test results
- None yet.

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
