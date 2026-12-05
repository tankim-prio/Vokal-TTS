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
| 8 | 2026-12-04 | System fonts for now; bundle Inter + Noto Sans Bengali later if needed | Claude workspace cannot download font files; system fonts already render Bangla on most phones. |
| 9 | 2026-12-04 | Lint runs after the APK is built and uploaded | A lint warning must not block the owner from testing; lint failures are still reported as a failed run. |
| 10 | 2026-12-04 | `android:allowBackup="false"` | Voice data must never go to cloud backups without consent. |
| 11 | 2026-12-04 | Own line icons drawn in code (`ui/icons/VokalIcons.kt`); `material-icons` dependency removed | Keeps the APK small; icons stay original and consistent with the design system. |
| 12 | 2026-12-04 | Room 2.7.2 with KSP for projects and the pronunciation dictionary; schema exported to `app/schemas/` | Reliable local storage with safe migrations; KSP is faster than kapt. |
| 13 | 2026-12-04 | "Report a problem" uses Android's share sheet (user picks email or another app) | No server, no cost, no contact address configured without the owner's approval; nothing is sent automatically. |
| 14 | 2026-12-04 | Delete-all-data uses `ActivityManager.clearApplicationUserData()` | Erases every database, file and preference of the app in one system call. |
| 15 | 2026-12-04 | Wide screens (≥ 840 dp) get a permanent side bar; phones keep the bottom bar | Matches the design's responsive layout without extra libraries. |
| 16 | 2026-12-04 | Git workflow: feature branches, pull requests, Conventional Commits | Professional, reviewable history; no internal planning labels in the repository. |
| 17 | 2026-12-05 | Recording uses `AudioRecord` with the VOICE_RECOGNITION source, 16-bit mono PCM WAV, first supported rate of 48 / 44.1 / 16 kHz | Android requires this source to deliver audio without automatic gain control or noise suppression (spec section 26); falls back to the default microphone. |
| 18 | 2026-12-05 | Quality checks are measured signal values (energy-based speech detection, level, noise floor, clipping); speaker and reading checks stay "not checked" | Honest results today with no model download; Silero VAD, ECAPA-TDNN and Whisper are added later only after the license register and phone tests. |
| 19 | 2026-12-05 | Passage selection by category coverage (largest remaining category target first) | Spec section 21 allows a curated coverage system until reliable Bangla phoneme alignment exists. |
| 20 | 2026-12-05 | Passage library as plain text files in `assets/passages`, validated by a unit test | Easy to review and extend without tools; a broken edit fails the cloud build. |
| 21 | 2026-12-05 | Database migration written by hand and checked by `MigrationSqlTest` against Room's exported schema | Keeps user data across updates and catches mistakes in CI instead of on a phone. |
| 22 | 2026-12-05 | Two reference clips before the sessions; mic test and consent never counted | Spec sections 19 and 24. |
| 23 | 2026-12-05 | Packages changed by the owner to Alpha 5, Beta 10, Gamma 20, Delta 30, Epsilon 45 minutes; 60 minutes removed | Owner request. Greek names stay in size order. The database stores stable ids (min5…min45) so names can change without migrations; 0.3.0 rows are mapped by length. |
| 24 | 2026-12-05 | Ship the R8-optimised release APK signed with one permanent key from GitHub secrets; version code = 100 + run number | Owner request: install updates without uninstalling, and keep the app light. A minified release build is several times smaller than the debug build. The key lives only in encrypted secrets and the owner's private backup. |
| 25 | 2026-12-05 | On-device speech with sherpa-onnx (VITS/Piper voices, CPU, offline) instead of Qwen3-TTS/IndicF5 on the phone | The owner's Mi A3 (Snapdragon 665, 4–6 GB RAM) cannot run 0.4–1.7 B-parameter models; Piper-class voices generate in seconds on such phones. Large models stay for the free Colab workflow. |
| 26 | 2026-12-05 | The sherpa-onnx AAR is downloaded in CI and pinned by SHA-256, not committed | Keeps the repository small and prevents unknown native code from entering a build. |
| 27 | 2026-12-05 | Per-ABI APKs (arm64-v8a, armeabi-v7a), compressed native libraries, unused sherpa C/C++ API libraries excluded | The engine's native code dominates size; splitting and compression keep each download small. |
| 28 | 2026-12-05 | Voices are imported as .zip/.tar.bz2/.tar.gz packages and kept only if the engine can load them | Lets the owner add any compatible voice, including one trained from their own recordings, with no fake "installed" state. |
| 29 | 2026-12-05 | Generation splits text into sentences and writes a 16-bit WAV; progress = finished sentences | Real progress on slow phones, low memory use, and a standard file for saving and sharing. |
| 30 | 2026-12-06 | Delivery tags limited to what the on-phone engine can really do (pause, speed, loudness); expressiveness = VITS noise scale | Owner asked for ElevenLabs-style expression. Emotion tags ([laughs], [whispers]) need large models; on the phone they are skipped and reported instead of faked. Expressive Bangla (e.g. svara-TTS emotion tags) is planned for the free Colab Studio workflow. |
| 31 | 2026-12-06 | Voice language from the file name (Piper/sherpa naming) or Bangla letters in tokens.txt; no database change | Lets the app match voices to the text's language without a migration. |
