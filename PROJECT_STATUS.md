# Project status — Vokal TTS

_Last updated: 2026-12-04_

Status words: **Completed · Tested · Partially implemented · Planned · Blocked · Deferred**

## Feature status

| Area | Status | Notes |
|---|---|---|
| Project setup, docs, cloud build (GitHub Actions) | Tested | Builds a debug APK on every code change |
| Design system (colours, own icons, cards, notes, status rows, buttons) | Completed | Follows the UI design gallery; no icon library |
| App shell: top bar (theme toggle, menu), bottom bar, tablet side bar | Completed | Side bar on screens ≥ 840 dp |
| Welcome (language + appearance, no account) | Completed | Shown on first launch only |
| Home | Completed | AI-dependent actions explain that no engine is installed |
| Text to Speech: script, counts, estimate, TXT import, autosaved draft, save to project | Completed | "Generate" is disabled until a real engine is installed |
| Pronunciation dictionary (Room) | Completed | Readings are applied once an engine supports them |
| Projects + project editor with autosave, delete, open in generator (Room) | Completed | |
| History | Completed (empty state) | Fills once generation exists |
| My Voices | Partially implemented | Empty library + package information; guided recording not yet built |
| Voice Designer | Partially implemented | Description + sample text; engine-specific controls hidden until an engine exists |
| Audio Studio | Planned | Honest empty state for now |
| Settings: language, theme, larger text, management links, about | Completed | |
| Model Manager + model details | Completed (status only) | Real phone RAM/storage; nothing installable yet |
| Storage (real measurements, clear temporary files) | Completed | |
| Privacy & data (explanations, delete all app data) | Completed | |
| Help Center (8 topics, Bangla + English) | Completed | |
| Report a problem (share sheet) | Completed | User chooses the app and recipient |
| Diagnostics (real device facts, truthful feature status) | Completed | |
| Guided recording flow (language → package → consent → mic test → reference → sessions → review → resume) | Planned | Next milestone |
| Audio quality checks (noise, clipping, speech, speaker, reading) | Planned | |
| AI feasibility (Qwen3-TTS, IndicF5 on phones / free notebooks) | Planned | Needs the owner's phone details |
| Speech generation, export WAV/MP3, Audio Studio editing | Planned | |
| Backup & restore | Planned | |

## Actual build results
- 2026-12-04 — run 47357186160: ✅ success (first project build).
- 2026-12-04 — run 47358237821: ✅ success, 0 warnings.
- 2026-12-05 — run 47392352844 (pull request #1, workspace UI): ✅ success — unit tests, debug APK (12.4 MB) and Android lint all passed. The first attempt failed on a transient KSP plugin download and passed on re-run.

## Actual test results
- Domain unit tests (recording packages, progress, script statistics, input rules): run on every cloud build.
- App unit tests (preference parsing): run on every cloud build.
- Real-device tests: the owner installed the first APK on 2026-12-04; detailed checklist results not yet reported.

## Known limitations
- No AI voice engine is installed, so no speech is generated. The app says so wherever it matters.
- System fonts are used (they render Bangla correctly on modern phones).
- Debug builds are signed with a temporary key per build, so an update may require uninstalling first.
- The Claude workspace cannot download Android dependencies; builds are verified only on GitHub Actions.

## Open questions
- Can Qwen3-TTS 0.6B run acceptably on the owner's phone?
- IndicF5 commercial-use status (personal use is fine).
- MP3 encoder choice and licence.
- Owner's phone model, Android version and RAM — not yet provided.

## Owner actions needed
1. Install the newest APK and go through the phone checklist in `docs/TESTING.md`.
2. Send the phone model, Android version and RAM (Settings → About phone).

## Free-resource usage
- Additional expenditure: **$0**. No payment card is used anywhere.
- GitHub Actions: public repository, standard runners — free and unlimited.
