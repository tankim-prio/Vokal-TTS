# Project status — Vokal TTS

_Last updated: 2026-12-11_

Status words: **Completed · Tested · Partially implemented · Planned · Blocked · Deferred**

## Feature status

| Area | Status | Notes |
|---|---|---|
| Project setup, docs, cloud build (GitHub Actions) | Tested | Builds a debug APK on every code change |
| Design system (colours, own icons, cards, notes, status rows, buttons) | Completed | Follows the UI design gallery; no icon library |
| App shell: top bar (theme toggle, menu), bottom bar, tablet side bar | Completed | Side bar on screens ≥ 840 dp |
| Welcome (language + appearance, no account) | Completed | Shown on first launch only |
| Home | Completed | AI-dependent actions explain that no engine is installed |
| Text to Speech: script, counts, estimate, TXT import, autosaved draft, save to project | Completed | |
| Offline speech generation (sherpa-onnx VITS/Piper): voice, speed, speaker, progress, cancel, play, save, share | Tested | Worked on the owner's Mi A3 (0.5.0) |
| Delivery tags (pause, slow, fast, soft, loud), expressiveness, language matching | Completed | Real-phone test pending (0.6.0) |
| Automatic Studio on Kaggle (no clicks), Kaggle account setup | Partially implemented | Engine tested in Colab; Kaggle API calls need the owner's phone test |
| Studio mode: expressive speech on free Google Colab (svara-TTS Bangla/Indian English, Chatterbox-Turbo US English), emotion and sound tags, import into History | Tested (notebook) · Partially implemented (app) | Notebook tested in the owner's Colab on a T4 (see below). App side built in run 47559711293; phone test pending |
| Own-voice sample for US English (reference-based copy in Colab) | Partially implemented | In the notebook; not yet tested with a real sample |
| Studio Bangla engine v3: IndicF5 with emotional samples, same-voice sounds, svara backup | Partially implemented | Code and 34 Studio tests done (stand-in engines). Needs the owner's one-time setup (`studio/Vokal_Bangla_Voice_Setup.ipynb`), then a GPU test, then the APK with the copy's name |
| Accounts hub (Home + Settings): Kaggle, Hugging Face, Colab; step-by-step connect screens; Edit (other account, key, disconnect) | Partially implemented | Built in run 47898673731 ✅; phone test pending. One-tap Hugging Face sign-in needs the owner's OAuth client id (docs/ACCOUNTS.md); until then a pasted token |
| Set up Bangla voice from the app (owner, once, on Kaggle) | Partially implemented | Built; the Kaggle job and IndicF5 are not yet run on a GPU |
| Bangla voice from the owner's own recordings | Partially implemented | Agreed plan (2026-12-11): 1) room-sound sample per sitting — built in 0.10.17; 2) "Create my voice": cleaning on Kaggle (room-sound subtraction + DeepFilterNet) and a quick reference clone to listen to — built in 0.11.0, not yet run on Kaggle; 3) fine-tuned (trained) clone saved to the owner's Hugging Face, used in Studio. On-phone use of the trained voice will be tried later, no promise (IndicF5 is about 1.4 GB) |
| Pronunciation dictionary (Room) | Completed | Readings are applied once an engine supports them |
| Projects + project editor with autosave, delete, open in generator (Room) | Completed | |
| History | Completed | Real generations with play, save, share, delete |
| My Voices | Completed | Lists voices being recorded with progress, resume and details; package information |
| Voice Designer | Partially implemented | Description + sample text; engine-specific controls hidden until an engine exists |
| Audio Studio | Planned | Honest empty state for now |
| Settings: language, theme, larger text, management links, about | Completed | |
| Model Manager: import / remove voice files (.zip, .tar.bz2, .tar.gz) | Completed | Voice kept only if the engine loads it; real-phone test pending |
| Train a voice from the owner's recordings (free Colab notebook) | Planned | Output will be an importable voice file |
| Storage (real measurements, clear temporary files) | Completed | |
| Privacy & data (explanations, delete all app data) | Completed | |
| Help Center (8 topics, Bangla + English) | Completed | |
| Report a problem (share sheet) | Completed | User chooses the app and recipient |
| Diagnostics (real device facts, truthful feature status) | Completed | |
| Guided recording flow (language → package → consent → mic test → reference → sessions → review → resume) | Tested | Automated tests plus a full 20-minute (Bangla) run on the owner's phone |
| Personal voice storage, consent record, voice deletion (Room v2 + private folders) | Completed | Migration from v1 keeps projects; checked against Room's schema in CI |
| Audio quality checks: speech, volume, noise, clipping, reading length, long silences | Completed | Measured from the real signal; thresholds need tuning on real phones |
| Audio quality checks: speaker consistency (ECAPA-TDNN), reading accuracy (Whisper), VAD model (Silero) | Planned | Shown as "Not checked yet"; models must pass the license register and phone tests first |
| Passage library (original Bangla + English) | Partially implemented | 45 session + 2 reference passages per language: enough for Alpha, Beta and Gamma (owner recorded 20:29 from 43 passages); Delta and Epsilon need more. Spec target is 150–200 per language |
| Name a voice, package upgrades, create the AI voice from recordings | Planned | Needs an AI engine |
| AI feasibility (Qwen3-TTS, IndicF5 on phones / free notebooks) | Planned | Needs the owner's phone details |
| Speech generation, export WAV/MP3, Audio Studio editing | Planned | |
| Backup & restore | Planned | |

## Actual build results
- 2026-12-04 — run 47357186160: ✅ success (first project build).
- 2026-12-04 — run 47358237821: ✅ success, 0 warnings.
- 2026-12-05 — run 47392352844 (pull request #1, workspace UI): ✅ success — unit tests, debug APK (12.4 MB) and Android lint all passed. The first attempt failed on a transient KSP plugin download and passed on re-run.
- 2026-12-05 — run 47405579404 (pull request #2, guided recording, 0.3.0): ✅ success — unit tests, debug APK (12.7 MB zipped) and Android lint (0 errors; 20 warnings, all newer-dependency-version notices plus two minor configuration notes). No Kotlin compiler warnings.

## Actual test results
- Domain unit tests (53): recording packages, progress, script statistics, input rules, audio analysis, quality rules, microphone advice, consent statements, passage selection, passage format and the shipped passage files. Run locally and on every cloud build; passing in run 47405579404.
- App unit tests: preference parsing, WAV header, migration SQL compared with Room's exported schema. Passing in run 47405579404.
- Real-device tests: the owner installed the first APK on 2026-12-04. On 2026-12-05 the owner completed the full guided-recording flow on their phone with 0.3.0: Bangla, the 20-minute package (then called Alpha, now Gamma), consent, microphone test, 2 reference clips and 43 accepted sessions (20:29 of 20 min), and the progress screen and completion message all worked. The one issue found (the next-passage notice still shown after completion) was fixed in run 47429136624.

## Known limitations
- The passage library covers up to Gamma (about 20–25 minutes of reading per language). Delta and Epsilon can be chosen, but the app will say when this version's passages run out.
- Quality thresholds (volume, noise, clipping) are conservative defaults and must be tuned with real recordings on the owner's phone.
- Studio needs internet, a Google account and Colab's free GPU time (limited per day). The first run of a session takes about 5–6 minutes.
- svara-TTS sometimes slurs a Bangla word; running again gives a different take.
- System fonts are used (they render Bangla correctly on modern phones).
- Debug builds are signed with a temporary key per build, so an update may require uninstalling first.
- The Claude workspace cannot download Android dependencies; builds are verified only on GitHub Actions.

- 2026-12-05 — run 47540454405 (0.4.0, version code 117): ✅ success — first build signed with the permanent key from repository secrets; optimised release APK is 1.7 MB zipped (the debug APK was 12.7 MB).

- 2026-12-05 — owner retested 0.4.0 on the phone: Alpha (5 min, Bangla) completed with 11 accepted sessions (5:27); the five packages and the completion screen are correct.

- 2026-12-05 — run 47546990735 (pull request #3, offline speech, 0.5.0): ✅ success — 65 domain tests, app unit tests (incl. migration v3), signed release APKs (arm64-v8a 11.5 MB zipped, armeabi-v7a 10.7 MB), lint 0 errors. No Kotlin warnings. Real-phone test pending.

- 2026-12-06 — owner's screen recording of 0.5.0: Bangla and English voices imported and generated speech on the Mi A3 (13–17 s clips). Issues found: technical voice names, no language matching, sticky import message, cut-off "Projects" label, flat delivery. All addressed in run 47552285134 (0.6.0): ✅ success, 75 domain tests, lint 0 errors, no Kotlin warnings.

- 2026-12-06 — run 47559711293 (Studio app side, before the docs commit): ✅ success — unit tests, signed APKs, lint.
- 2026-12-06 — owner's phone test of the 4-step Studio: the screens worked; Colab failed with "404" (notebook not on
  `main` yet) and then "GitHub API rate limit exceeded" for the mobile network's shared IP. Fix: the APK now carries the
  notebook ("Save notebook file" → Colab "Upload notebook", no GitHub needed), numbered phone-accurate Colab steps
  (checked in a phone-sized Colab: ☰ → Runtime → Run all; the start page has an "Upload notebook" button), and a help section.
- 2026-12-06 — run 47565556234 (notebook copy in the app, phone-accurate steps, help): ✅ success.
- 2026-12-06 — run 47563586473 (0.7.0, Generate choice + 4-step Studio): ✅ success — 87 domain tests, app unit tests, 15 Studio notebook tests, signed APKs, lint.
- 2026-12-06 — run 47560692297 (0.7.0, pull request #4): ✅ success — 83 domain tests, app unit tests, 13 Studio notebook tests, signed APKs (arm64 11.5 MB, 32-bit 10.8 MB), lint.
- 2026-12-06 — **Studio notebook tested in Google Colab** (owner's account, free T4 GPU, branch `feat/studio`):
  - Bangla - Female, 4 sentences with [happy], [pause], [sad], [normal]: first run 286 s including the 13.2 GB model
    download; 10.8 s of audio; both tags used. That run used bfloat16 by mistake (T4 only emulates it); with float16 the
    same text took **22 s for 11.4 s of audio**. Pitch variation 4.3 semitones (phone voice Amy: 2.2), i.e. lively.
    Whisper large-v3-turbo transcribed it as mostly the right sentence with a few slurred words — understandable,
    not perfect.
  - English (US) - Studio voice with [laugh], [sigh], [pause], [whisper], [surprised]: 340 s first run (one-time
    install of its own environment); 9.7 s of audio; all four expression tags used; Whisper transcribed the text
    word for word.
  - Not yet tested: "My voice sample" upload, Save to Google Drive, Indian English voices, very long texts.
- 2026-12-06 — owner's phone test of 0.7.0: "Open Studio in Colab" showed "Notebook not found" because the notebook is
  not on `main` until the pull requests are merged. The owner also asked for separate screens per mode and a
  step-by-step Studio. Done in the next build: Generate choice screen, 4-step Studio, and a "Studio file" the notebook
  reads (checked in Colab: the notebook connects to a T4 by itself, asks for the file, and a cancelled upload gives a
  clear message).

- 2026-12-06 — owner's test of 0.7.0: Studio audio showed on the "On this phone" screen, both modes shared one text, and
  the owner asked for Colab inside the app with automatic file hand-over and results. Done in 0.8.0 (run 47570283670 ✅:
  88 domain tests, app tests, 15 notebook tests, signed APKs, lint): separate drafts and audio, 3-step Studio, Colab in a
  Custom Tab, Studio file saved into Downloads by itself, finished audio found in Downloads by itself. Not possible
  (Colab rules, no API): pressing Run all, inserting the file into Colab, or showing Colab's quota messages in the app.

- 2026-12-06 — **Studio engine v2 tested in Colab** (owner's account, free T4, the exact script the app sends to Kaggle):
  - Bangla - Female, best quality, 7 sentences with [fear] [hmm] [breath] [sad] [happy] [surprised] [angry] and a number:
    report ok, all 7 tags used, 20.8 s of audio, 15 takes (one sentence made again), Whisper heard 65.5 % of the
    letters as written (Whisper's own Bangla is imperfect, so this is a relative measure). 358 s including the
    13 GB model download.
  - English (US), best quality, 8 sentences with [whisper] [fear] [gasp] [hmm] [breath] [sigh] [laugh] [happy]:
    report ok, all 8 tags used, 20.6 s of audio, 16 takes, Whisper heard 100 % of the letters as written.
    393 s including the one-time install of the English voice.
  - The Kaggle API calls themselves are not tested yet: they need the owner's Kaggle account and key on the phone.
- 2026-12-06 — run 47577438535 (0.9.0, automatic Kaggle Studio, final): ✅ success — 93 domain tests, app tests, 23 Studio tests, signed APKs, lint.

- 2026-12-07 — pull requests #6 and #5 merged into `main` with the owner's approval; main build run 47871961761 ✅.
- 2026-12-07 — Bangla engine v3 (pull request #7): 93 domain tests and 34 Studio tests pass locally. Not yet run on a GPU.
  Owner action: run the one-time Bangla voice setup notebook and send the copy's name.
- 2026-12-08 — accounts hub, connect screens and in-app Bangla voice setup (pull request #7): run 47898673731 ✅ —
  99 domain tests, app tests, 39 Studio tests (including the setup runner with stand-in models), signed APKs
  (arm64 11.7 MB), lint 0 errors. Not yet tested on the phone or on a GPU.
  Owner actions: connect Hugging Face (token for now), Settings → Set up Bangla voice, then send the copy's name;
  optionally create the Hugging Face OAuth app (docs/ACCOUNTS.md) and send its public client id.
- 2026-12-08 — 0.10.1 (pull request #7): Home shows only the accounts card; the Home tab fix; "Open the token
  page" on the Hugging Face paste step; half-finished connections show "In progress · Step X of N" with Continue
  and Start over. Run 47903740024 ✅ — 103 domain tests, app tests, 39 Studio tests, signed APKs (arm64 11.7 MB),
  lint passed. The first attempt (run 47900727919) did not start because of a GitHub Actions outage.
  Not yet tested on the phone.
- 2026-12-08 — the owner confirmed 0.10.1 installs as an update. 0.10.2: compact Settings language and appearance
  card; four short steps under each "Agree" row of the Bangla voice setup. Run 47911152523 ✅. Not yet tested on the phone.
- 2026-12-08 — 0.10.3: Home Bangla voice card; Kaggle "queued" status fix (an answer without a status is QUEUED);
  step X of 4 with a moving bar instead of a timer; waiting in line no longer counts against the limit; "See it on
  Kaggle"; one notification when the setup ends. Run 48096418501 ✅ (108 domain tests, 39 Studio tests, APKs, lint).
  Not yet tested on the phone. The owner's first setup (night of 2026-12-08) waited in Kaggle's GPU line.
- 2026-12-08 — 0.10.4: Bangla setup offers Kaggle or Colab; Colab in four illustrated steps (copy token, open
  notebook in the browser, Run all + paste, automatic check of `vokal/samples.json`); after 10 minutes in Kaggle's
  line a dialog/notification offers Colab; Kaggle GPU time shown from `GetAcceleratorQuotaStatistics`.
  Run 48113290082 ✅ (114 domain tests, 39 Studio tests, APKs, lint). The first push (run 48112787540) failed to
  compile (a missing brace) and was fixed. Not yet tested on the phone. The Colab button opens the notebook on
  `main`, so it works only after pull request #7 is merged (owner approval needed). The Colab notebook itself has
  not yet been run on a GPU.
- 2026-12-08 — Pull request #7 merged into `main` with the owner's "yes merge" (merge commit 7ad540f).
- 2026-12-08 — 0.10.5 (pull request #8): the Colab way on one screen (one button copies the token and opens Colab;
  ▶, Run anyway, Paste in Colab; automatic check every minute, also from Home); the notebook is one cell.
  Run 48120609071 ✅ (114 domain tests, 39 Studio tests, APKs, lint). Not yet tested on the phone; the notebook has
  not yet run on a GPU. Until #8 is merged, the app's Colab link opens the older four-cell notebook on `main`.
- 2026-12-09 — 0.10.6 (same pull request #8): Open button on each connected account; Colab page in four
  numbered steps with a link to Hugging Face's token page. Run 48129205760 ✅. Not yet tested on the phone.
- 2026-12-09 — First real Kaggle run of the Bangla setup: GPU obtained, then stopped at the sample step ("sampler
  stopped with an error"); the log was lost because the script is deleted. 0.10.7: clean pinned environments for
  the workers and Studio's Bangla engine; failure reports carry the step and the last 25 output lines; red problem
  card in the app. Run 48137695192 ✅ (118 domain tests, 43 Studio tests). The fix itself is not yet proven on a
  GPU. Kaggle uses the script inside the APK; Colab uses the notebook on `main` (needs pull request #8 merged).
- 2026-12-09 — Second real Kaggle run: the new problem card showed the real reason, "No solution found ...
  torchaudio==2.5.1 ... You require CPython 3.13" (Kaggle moved to Python 3.13). 0.10.8: workers and Studio's Bangla
  engine use their own Python 3.11 via uv; version clashes are reported as "needs an app update".
  Run 48347536252 ✅. Not yet proven on a GPU.
- 2026-12-09 — Third real Kaggle run: Python 3.11 environment installed; stopped in the sampler with
  "cannot import name 'runtime_version' from 'google.protobuf'" (sentencepiece 0.2.3 vs protobuf <5 from
  descript-audiotools). 0.10.9: sentencepiece==0.2.1 + protobuf>=4,<5; import check after each install; both
  environments prepared before the long steps. Run 48356611016 ✅ (118 domain tests, 46 Studio tests).
  Not yet proven on a GPU.
- 2026-12-09 — Fourth real Kaggle run: the early check stopped at "prepare" within minutes (sampler environment
  OK; voice environment: "pyarrow requires NumPy 2.0 or newer, found 1.26.4"). 0.10.10: environments frozen with
  `uv --exclude-newer 2025-06-01`, git sources pinned to commits, Python 3.10, transformers 4.49.0 for IndicF5.
  Run 48364655838 ✅. Not yet proven on a GPU.
- 2026-12-10 — Fifth real Kaggle run: copy, preparation and all emotion samples succeeded; stopped at the voice
  test with HFValidationError (IndicF5's model.py fetches files by `config.name_or_path`). 0.10.11: the copy reads
  its files from its own folder. Owner agreed to fix only this now (usage limit); a full rehearsal on GitHub's
  free runners was proposed for later.
- 2026-12-10 — Owner's Studio test (1000-word Bangla script on Kaggle) was declared "more than 45 minutes" after
  the app reopened (462 minutes since sending). 0.10.12: result looked for first; working-time limit from script
  length; word-based estimate; Generate shows running jobs; Bangla voice Ready/backup status; notification.
  Run 48598073792 ✅ (122 domain tests, 48 Studio tests). Not yet tested on the phone. The Bangla setup has not yet
  been reported Ready, so Studio Bangla still uses the backup voice until it is.
- 2026-12-10 — **Bangla voice setup succeeded** on the owner's phone (Home: "Bangla voice · Ready", copy
  tankim-prio/vokal-bangla; seen in the owner's screen recording). The recording also showed 0.10.11 still
  installed. 0.10.13: the Studio card on Generate shows the running job with Continue and Cancel (Cancel deletes
  the Kaggle script). Run 48607882108 ✅. Not yet tested on the phone.
- 2026-12-11 — 0.10.14: Kaggle GPU time on the Kaggle account row (used/left/reset from Kaggle's quota
  statistics); Colab "GPU limit reached" mark for 24 hours with warnings on the Colab choices. Run 48618007730 ✅
  (125 domain tests). Not yet tested on the phone; Kaggle's quota call has not yet been seen answering for this
  account (the app shows "unknown" if it does not).
- 2026-12-11 — 0.10.15: the script box is a fixed 240 dp and scrolls inside (owner's screen recording showed a
  long paste pushing Continue far down). Run 48623947987 ✅. Not yet tested on the phone.
- 2026-12-11 — 0.10.16: My Voices delete button (confirmation, full deletion), Start per package (language →
  consent), Epsilon no longer offered (owner decision; CLAUDE.md updated). First run 48631161989 failed lint
  (restricted NavController.currentBackStack), fixed; run 48632036965 ✅ (126 domain tests). Not yet tested on
  the phone.
- 2026-12-11 — 0.10.17: room sound before each recording sitting (15 quiet seconds; refused on speech,
  distortion or an early stop; never counted; stored as kind ROOM, no database change); "Record room sound" on
  finished voices without one. Run 48749972190 ✅ (136 domain tests, lint). Not yet tested on the phone. The
  sample is only recorded; removing the sound comes with the voice-creation update.
- 2026-12-11 — 0.11.0: "Create my voice" for Bangla (private Hugging Face dataset upload, Kaggle cleaning with
  room sound + DeepFilterNet, 6–14 s reference, IndicF5 sample, listen/save, delete online copy), Studio "speak
  with my own voice", live level on the room-sound screen. Run 48756866590 ✅ (142 domain tests, 57 Studio tests,
  lint). NOT yet run on Kaggle or on the phone: the upload (Git LFS) and the notebook are untested for real.
- 2026-12-11 — 0.12.0: voice names (consent screen, ✏️ rename), offline voice training (Piper fine-tune on
  Kaggle → sherpa-onnx package → In this phone as "<name> · vN"). Run 48801210001 ✅ (145 domain tests,
  60 Studio tests, lint). Training NOT yet run on Kaggle; trained IndicF5 Studio voice deferred (Planned).
- 2026-12-11 — Owner's phone: "Create my voice" (upload, cleaning, quick clone) worked on Kaggle. Offline
  training stopped at the pieces step ("Only 11 sentences could be matched"). 0.12.1 fixes the cutting rule.
  Run 48818300195 ✅ (62 Studio tests). Offline training still to be re-run by the owner.

## Owner's test phone
Xiaomi Mi A3 (M1906F9SH), Android 11, Snapdragon 665 (8 × Kryo 260, Adreno 610), 4 or 6 GB RAM, 720 × 1560 screen.
Its screenshots are 1411 px tall, so the bottom bar's labels are cut off in screenshots only, not on the screen.
Large AI models (Qwen3-TTS 1.7B, IndicF5) cannot run on it; any on-phone voice engine must be small (for example a Piper/VITS model through sherpa-onnx).

## Maintenance backlog
- Lint lists newer versions of Gradle, AGP, Kotlin, Compose and AndroidX libraries. Upgrade them together in a dedicated `chore(deps)` pull request and re-test on the phone.

## Open questions
- Can Qwen3-TTS 0.6B run acceptably on the owner's phone?
- IndicF5 commercial-use status (personal use is fine).
- MP3 encoder choice and licence.
- Owner's phone model, Android version and RAM — not yet provided.

## Owner actions needed
1. Install 0.7.0 (run 47565556234) over the old app and follow docs/TESTING.md "version 0.7.0 (Studio)".
   Pull requests #2, #3 and #4 were merged on 2026-12-06 with the owner's approval; the app's "Open Studio in Colab"
   link (main branch) was checked to open the notebook in Colab.

## Free-resource usage
- Additional expenditure: **$0**. No payment card is used anywhere.
- GitHub Actions: public repository, standard runners — free and unlimited.
- Google Colab: free tier, the owner's own account, used through the notebook UI only. No paid compute units.
- Hugging Face: public, ungated models; no account or token needed.
