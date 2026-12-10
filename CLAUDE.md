# CLAUDE.md — Permanent project requirements for Vokal TTS

Read this file, `PROJECT_STATUS.md` and `docs/MASTER_SPEC.md` at the start of every session.
`docs/MASTER_SPEC.md` is the owner's complete specification (83 sections). This file is the
condensed, binding summary. If the two disagree, the master spec wins.

## 1. What we are building
- **App name:** Vokal TTS (working name was "AI Voice Studio"). Tagline: "Your Voice. Your Creativity."
- The display name lives ONLY in `app/src/main/res/values*/strings.xml` (`app_name`) so it can be renamed in minutes.
- **Application ID:** `io.github.tankimprio.voicestudio` — neutral on purpose; never change it after a Play Store release.
- Native Android app: AI text-to-speech (American English), original voice design, personal voice
  cloning (Bangla + English) through guided recordings, audio cleaning, reusable voice profiles,
  Audio Studio editing, MP3/WAV export, projects, history, backups.
- Interface languages: **Bangla and English** (independent from the recording language).

## 2. Owner and environment
- Owner: beginner Android developer. Every instruction to the owner must be simple, specific, click-by-click.
- Owner PC: Windows 10, Intel i3 8th gen, 8 GB RAM, no GPU.
  - Never require Android Studio, a local emulator, local GPU training or a complicated local setup.
- All compilation happens on **GitHub Actions** (repo `tankim-prio/Vokal-TTS`, **public** — owner's choice, so standard builds are free and unlimited; never commit personal data). The owner downloads the APK and tests on their phone.
- The Claude workspace cannot reach Maven/Google repositories, so Android builds can ONLY be verified on GitHub Actions. Never claim a build passed without a real Actions run.

## 3. Budget — $0 additional spending (hard constraint)
Prohibited without the owner's explicit written permission: paid TTS / voice-cloning APIs (incl. ElevenLabs,
paid OpenAI), paid inference or GPU services, paid hosting/DB/storage, paid domains, paid tools, paid UI
templates, paid audio libraries, paid datasets, mandatory subscriptions, larger (paid) GitHub runners,
billable overages. Use Colab/Kaggle only within their terms; never evade quotas or create extra accounts.
If a free limit runs out: save progress and explain. Google Play registration (US$25) is a separate,
future, owner-approved expense — never part of development.

## 4. Recording packages (Greek names only — never V1/V2/V3/V4 in the UI)
Owner decision 2026-12-05 (overrides MASTER_SPEC sections 18, 19 and 41): five packages, the 60-minute one removed.
| Package | Symbol | Accepted duration | Description |
|---|---|---|---|
| Alpha | α | 5 min | Quick start |
| Beta | β | 10 min | Basic speech coverage |
| Gamma | γ | 20 min | Essential speech coverage (recommended minimum for a natural voice) |
| Delta | δ | 30 min | Expanded pronunciation |
| Epsilon | ε | 45 min | Most expressive and complete |
- Owner decision 2026-12-11: Epsilon is no longer offered for new voices (`RecordingPackage.offered` = α β γ δ). It stays in the enum so existing Epsilon voices and legacy rows mapped to it keep working.
- The database stores `RecordingPackage.storageId` (min5 … min45), never the display name. Rows written by 0.3.0
  hold the old names (ALPHA=20, BETA=30, GAMMA=45, DELTA=60) and are mapped by `fromStorageId`.
- Sessions of ~30–60 s each; progress = **accepted** speech duration only (exclude rejected, duplicates,
  excessive silence, consent and mic-test recordings). Never cut a user off mid-passage.
- Upgrades reuse earlier accepted recordings; only the difference is recorded (e.g. γ→δ 10, γ→ε 25, δ→ε 15 minutes).
- Earlier voice revisions are never deleted or overwritten automatically; an upgrade becomes preferred only after evaluation + user approval.
- Logic lives in `core/domain` (`RecordingPackage`) and is unit-tested.

## 5. AI model strategy (modular, replaceable engines)
- English: Qwen3-TTS (1.7B VoiceDesign, 1.7B Base, 0.6B Base) — Apache-2.0. Does NOT officially support Bangla.
- Bangla: IndicF5 (listed MIT) — commercial use must be re-verified (F5-TTS lineage / training data). OK for personal use.
- Quality tools: DeepFilterNet (noise), Silero VAD (speech), SpeechBrain ECAPA-TDNN (speaker), Whisper small (reading check).
- Before integrating ANY model, fill its row in `docs/MODEL_LICENSE_REGISTER.md` (license, weights license, commercial use, size, memory, Android runtime, limitations).
- Never load Python checkpoints directly on Android; use a verified runtime (LiteRT / ONNX Runtime / other) after testing.
- If a model cannot run acceptably on a phone: clear compatibility warning + optional free-notebook workflow. Never silently send audio anywhere. Never add a paid fallback.
- Reference-based cloning and fine-tuned checkpoints are different things — never label one as the other.
- UI must show only capabilities the selected engine really has (engine capability system).

## 6. Privacy, consent, safety
- Local-first. No account required. No analytics by default. Nothing uploaded without informed, explicit consent.
- Explicit ownership consent + randomized spoken consent statement before personal voice recording; consent stored separately from training data.
- Never commit recordings, voice profiles, personal model weights, signing keys, passwords or personal data to Git.
- Permissions: only what is needed (microphone requested in context). No contacts/SMS/location/call logs.
- Full voice deletion; explain what is and is not deletable.
- Content reporting must have a real delivery mechanism before any public release. Ask the owner before configuring any contact address or external service.

## 7. Quality and honesty rules (NO FAKE FUNCTIONALITY)
Never create or claim: fake audio generation, fake training, fake AI voices, fake verification/similarity
scores, fake noise-reduction results, fake progress percentages, fake test reports, fake build results,
fake Play approval. Mocks are allowed only in tests/dev and must be labelled. A feature is "Completed"
only when connected to real processing AND verified. Never present the Android system TTS voice as the
custom AI voice. Never claim "100% identical" voices or guaranteed quality.
Status words used everywhere: **Completed, Tested, Partially implemented, Planned, Blocked, Deferred.**

## 8. Architecture and coding conventions
- Kotlin, Jetpack Compose, Material 3, Coroutines + StateFlow, ViewModel, Room, DataStore, AudioRecord, Media3, WorkManager, SAF/MediaStore.
- Modules: `:app` (Android UI + platform code), `:core:domain` (pure Kotlin business rules, fast JVM tests). More modules are added only when they earn their keep.
- Packages inside `:app`: `ui/` (theme, navigation, screens), `data/` (preferences, storage), later `audio/`, `ai/`, `export/`, `privacy/`.
- Dependency injection: manual (constructor injection via `AppContainer`) for now; revisit Hilt if the graph grows.
- All user-facing text in string resources, English (`values/`) AND Bangla (`values-bn/`). No hard-coded UI strings.
- 48 dp minimum touch targets, content descriptions on meaningful icons, never colour-only status, support font scaling, light/dark/system theme.
- No heavy work on the main thread. No personal data in logs.
- Versions are managed in `gradle/libs.versions.toml`.

## 9. Build process (GitHub Actions)
- Workflow: `.github/workflows/android-build.yml` — manual trigger + pushes/PRs that change code (docs-only changes are skipped to save free minutes).
- Steps: checkout → JDK 17 → Gradle setup + wrapper validation → unit tests → optimised release APK (R8) signed with the
  permanent key from secrets `VOKAL_KEYSTORE_BASE64` / `VOKAL_KEYSTORE_PASSWORD` → upload `vokal-tts-apk` (7-day retention)
  → Android lint → upload reports. Without the secrets a debug APK is uploaded instead, with a warning.
- Version code = 100 + GitHub run number, so every build installs as an update. Never uninstall-and-reinstall as an instruction.
- Least-privilege permissions (`contents: read`). Standard `ubuntu-latest` runner only. No secrets in logs.
- The signing key is never committed. The owner keeps the only backup. Claude cannot set repository secrets from its
  workspace (the proxy blocks that API); the owner adds them in GitHub settings (docs/BUILD.md section 7).
- An AAB for Google Play comes before any public release, signed with the same key as the upload key.

## 10. Testing requirements
- Unit tests for every business rule (package durations, progress, upgrades, normalisation, segmentation, quality logic, capability detection, task state).
- Clearly separate **automated cloud tests** from **real-device tests** (owner's phone).
- Never write "tests passed" unless an actual run shows it; link to the Actions run.

## 11. Future Google Play publication
Develop with Play in mind (AAB, target API, 16 KB page size, data safety, generative-AI policy, in-app reporting),
but do not register, pay or submit anything without the owner's separate approval. Re-verify all Play
requirements at release time; never hard-code outdated ones.

## 12. Session routine
1. Read CLAUDE.md, PROJECT_STATUS.md, README.md.
2. Continue the first unfinished task; do not restart or replace working code.
3. Commit in meaningful checkpoints; record decisions in `docs/DECISIONS.md`.
4. Update PROJECT_STATUS.md before ending (what changed, real build/test results, blockers, owner actions).
5. Git hygiene: work on `feat/…`, `fix/…`, `chore/…` or `docs/…` branches, merge through pull requests, and write
   Conventional Commit messages (`feat(ui): …`, `fix(build): …`). Never use internal planning labels such as
   "Phase N" in commits, branches, PRs, code or repository documents.
6. Keep the app lightweight: no icon packs or large libraries for small needs; justify every new dependency in `docs/DECISIONS.md`.
