# Changelog

All notable changes to this project are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.12.1] — 2026-12-11
### Fixed
- **Offline voice training stopped with "Only 11 sentences could be matched".** Recordings are now cut where each
  sentence's share of the text ends (near a pause); where no pause is found, neighbouring sentences stay together
  instead of the whole recording being dropped, and pieces over 15 s are cut again. Only a piece that does not
  fit its words is left out. When too few pieces remain, the message says to record a bigger package.
- After training, the voice page says how many pieces of your recordings were used.

## [0.12.0] — 2026-12-11
### Added
- **Voice names:** name a voice when you start it (suggested "My voice 1"); change it any time with ✏️ in My Voices.
  Finished voices show **Create voice** on their card.
- **Offline voice:** on the "Create my voice" page, **Train offline voice** trains a small voice on your cleaned
  recordings with Kaggle's free GPU (about 1.5–5 hours by package, estimate). When it finishes it is added to
  **Generate → In this phone** under your voice's name ("My voice 1 · v1"), listed first, and works without
  internet. Training again makes a new version; old ones are kept.

### Not yet
- The trained Studio voice (IndicF5) comes after the offline training has run on Kaggle.
- Neither training has run on Kaggle yet; the first runs may find problems (shown on a red card).

## [0.11.0] — 2026-12-11
### Added
- **Create my voice (Bangla):** when a package is complete, "Create my voice" (on the voice page and right after
  the last session). After you agree, your recordings go to a private folder in your own Hugging Face account,
  Kaggle's free GPU removes your room sound and sudden noises, picks your clearest 6–14 seconds and makes a sample
  in your voice. You hear **before cleaning**, **after cleaning** and **new words in your voice**, then save it.
  Progress shows the real step (and how many recordings were sent); the Kaggle notebook is deleted when it ends.
  "Delete online copy" removes the private folder.
- **Studio speaks with your voice:** after saving, Studio's Bangla voices have "Speak with my own voice (quick
  clone)" (Kaggle).
- **Room sound level:** the room-sound screen shows a live level with words (quiet, good / some sound / loud).

### Note
- This is a quick clone from a short clip. The trained voice (your pronunciation and style) is the next step.
  The Kaggle part has not run yet; the first real runs may find problems, shown on a red card.

## [0.10.17] — 2026-12-11
### Added
- **Room sound before recording:** each time you sit down to record (first time, or after an hour's break),
  the app asks for 15 quiet seconds and records the sound of your room (fan, air conditioner, hum). If speech or a
  loud knock is heard, or it stops early, it asks you to try again. It says how quiet the room is.
- Finished voices recorded before this (such as a complete Alpha) show **Record room sound** on their page.
- The voice page lists **Room sound: Recorded / Not recorded**. Deleting a voice deletes its room sound too.

### Not yet
- The sound is only recorded and saved here. Removing it from your voice happens in the voice-creation step,
  which is the next update.

## [0.10.16] — 2026-12-11
### Added
- **Delete a voice from My Voices:** a red bin button on each voice card (for example an unfinished "Alpha ·
  বাংলা"). It asks first, then removes every recording, the consent record and its audio from this phone.
- **Start on each package:** α Alpha, β Beta, γ Gamma and δ Delta each have a Start button that begins a new voice
  with that package (language first, then consent). If another recording is unfinished, the app asks first and
  keeps it.

### Changed
- **Epsilon (45 min) is no longer offered** for new voices; four packages remain (5, 10, 20, 30 minutes). Voices
  already recorded with Epsilon keep working.
- The package list is shorter, with Start on the same line.

## [0.10.15] — 2026-12-11
### Changed
- **The script box keeps its size.** A long pasted script now scrolls inside the box instead of making the box
  as tall as the text, so the tag buttons and **Continue** stay close (Studio and On this phone).

## [0.10.14] — 2026-12-11
### Added
- **Kaggle GPU time** on the Kaggle account (Home and Settings): "GPU: 18 h left this week". Tap it for used time
  out of the week's total (with a bar), time left, and when it is full again. Read from your Kaggle account; if
  Kaggle does not answer, the app says so instead of guessing.
- **Colab "GPU limit reached" mark:** Colab shares no usage numbers, so when Colab says "Cannot connect to GPU",
  tap "Colab says GPU limit reached?". The Colab account then shows "GPU limit reached · 12:43 AM" for a day (or
  until "Available again"), and the Colab choices in Studio and the Bangla setup suggest Kaggle meanwhile.

## [0.10.13] — 2026-12-10
### Changed
- **Generate → Studio card shows a running job itself:** "In progress · Step 3 of 4" with **Continue** (back to
  the job's screen, where you left it) and **Cancel** (asks first, then stops waiting and removes the job from
  your Kaggle so it uses no more GPU time). A finished job shows **Ready** with **Listen**. The separate card from
  0.10.12 is gone. "On this phone" is unchanged. All text follows the app language (English or Bangla).

## [0.10.12] — 2026-12-10
### Fixed
- **Studio said "took more than 45 minutes"** when you came back to the app, even if Kaggle had finished: the
  app now looks for your audio first, and only the working time counts (not the wait for a GPU). The limit grows
  with the length of your text (up to 3 hours).

### Added
- **Generate shows a running Studio job** ("Studio is making your audio · Step 3 of 4 · Open"), also after you
  leave the screen or close the app; and "Your Studio audio is ready" when it is done.
- **Time estimate from your text** ("This text (1000 words): about 30–52 minutes of work") instead of
  "usually 6–15 minutes".
- **Bangla voice status** before sending: "Bangla voice: Ready", or a warning that the older backup voice will be
  used because the setup is not done.
- A notification when a Studio job ends while the app is in the background.

## [0.10.11] — 2026-12-10
### Fixed
- **Bangla setup stopped at "Testing the voice"** ("Repo id must be in the form ..."). IndicF5's own code
  always looked for its files online by name; loaded from a folder it failed. Your copy now reads its files
  from its own folder (and still works from Hugging Face). Studio's Bangla voice needed the same fix.

## [0.10.10] — 2026-12-09
### Fixed
- **Bangla setup stopped while preparing the Bangla voice** ("pyarrow requires NumPy 2.0"). This was the third
  library in a row that had moved on. Instead of fixing one library at a time, the helper programs now install
  **every library as it was on 1 June 2025**, when these voice models were published and worked, and the
  model code is pinned to fixed versions. Kaggle's or Colab's future updates cannot break it this way again.
  Studio's Bangla voice uses the same frozen set. Still free: no paid service.

## [0.10.9] — 2026-12-09
### Fixed
- **Bangla setup stopped while making the emotion samples** ("cannot import name 'runtime_version'"):
  two libraries (sentencepiece and protobuf) wanted different versions. sentencepiece is now held at 0.2.1,
  which works with the protobuf version the sample model needs.

### Changed
- The setup now **prepares and checks both helper programs first** (a few minutes). If their libraries do not
  load together, it stops at once with a clear reason, before spending GPU time on the long steps.

## [0.10.8] — 2026-12-09
### Fixed
- **Bangla setup: "Could not install sampler"** on Kaggle. Kaggle now runs Python 3.13, which the pinned
  libraries do not support; the setup's helper programs (and Studio's Bangla voice) now use their own
  Python 3.11, downloaded automatically.
- The red problem card now says **the app needs an update** for this kind of version clash, instead of
  "wait and try again".

## [0.10.7] — 2026-12-09
### Fixed
- **Bangla setup stopped at "making the emotion samples"** on Kaggle. The helper programs now run in clean
  environments with matching versions (they used to mix with Kaggle's newer libraries). Studio's Bangla
  voice uses the same clean setup.

### Added
- **Red problem card** when the setup stops: where it stopped, the likely reason, what to do, and the real
  error's last lines under "Show details" (with Copy). Home shows a short red card too.

## [0.10.6] — 2026-12-09
### Added
- **Open** next to **Edit** on each connected account (Home and Settings): opens your Kaggle profile, your
  Hugging Face profile, or Colab, in the browser where you are signed in.

### Changed
- **Colab page in four numbered steps** (a green check when a step is done): 1 Token (copy it, or open the
  Hugging Face token page for a new one) · 2 Open Colab · 3 the three taps in Colab · 4 Wait (the app shows
  Ready by itself).

## [0.10.5] — 2026-12-08
### Changed
- **Colab way on one screen:** one button, **Run in Colab**, copies the token and opens Colab. In Colab: tap
  **▶**, **Run anyway**, **Paste** + Enter. No "Finished" button: the app checks every minute (also from Home)
  and shows **Ready** by itself. "Copy token again" and "Open Colab again" are small links.
- The setup notebook is now **one cell with one ▶** (no Runtime → Run all menu); its GPU is preset.

### Fixed
- The Colab link opened GitHub's search page ("Notebook not found") because the notebook was not on `main`
  yet; pull request #7 is merged, so the link opens the notebook directly.

## [0.10.4] — 2026-12-08
### Added
- **Two ways to set up the Bangla voice:** Kaggle (automatic) or **Colab** (usually gets a GPU at once).
- **Colab in four screens**, one step each, with small drawings of where to tap: copy the token
  (one button), open Colab, Runtime → Run all and paste, then the app checks your Hugging Face for the
  finished copy by itself and shows **Ready**.
- **After 10 minutes in Kaggle's line** the app asks: **Go to Colab** or **Keep waiting** (a notification if the
  app is closed). Going to Colab stops and deletes the Kaggle script first.
- **Kaggle GPU left this week** shown on the Kaggle choice; if almost none is left, it suggests Colab.
- Home card shows **Colab · Step X of 4** with Continue and Start over.

## [0.10.3] — 2026-12-08
### Added
- **Home → Bangla voice card** under the accounts: "Not set up" with the three things the setup does and
  **Set up**; while running, **Step X of 4** with a moving bar; **Try again** if it stopped; **Ready** with
  **Try it in Studio** when done.
- **See it on Kaggle** button while the setup runs, opening the setup's own Kaggle page.
- One **notification** when the setup ends (ready or stopped), if allowed. Asked when the setup starts.

### Changed
- The setup screen shows **Step X of 4** and a moving bar instead of a timer and "about 25 minutes".
- Waiting in Kaggle's line for a GPU no longer counts against the time limit. The work itself has a
  75-minute limit; after 30 minutes in line a note explains you can wait or try later.

### Fixed
- While a script waited in Kaggle's line, the app showed "Sending to your Kaggle" (Bangla setup and
  Studio). Kaggle leaves out its default status, "queued"; the app now reads that correctly.
- The Bangla setup could stop by itself after 90 minutes even though it was only waiting for a GPU.

## [0.10.2] — 2026-12-08
### Changed
- **Settings:** interface language and appearance now share one small card, each a single row of three
  choices (English | বাংলা | Phone, Light | Dark | Phone), with Larger text below.
- **Set up Bangla voice:** each "Agree" row now shows four short steps underneath (open the page, log in,
  tap "Agree and access repository", come back). They hide once the row turns green Done.

## [0.10.1] — 2026-12-08
### Added
- **Half-finished connections:** if you stop part-way through connecting Kaggle, Hugging Face or Colab, the
  account shows an amber **In progress · Step X of N** label with **Continue** (opens at the saved step) and
  **Start over**. It turns green **Connected** when finished. Only step numbers are saved, never a key.
- **Open the token page** button on the Hugging Face paste step, so the token is one tap away.

### Changed
- **Home** now shows only **Connect your accounts** (Kaggle, Hugging Face, Colab). Generate, My Voices,
  Projects, Studio and History stay in the bottom bar and the ☰ menu.

### Fixed
- Tapping **Home** in the bottom bar after visiting another tab (Generate, My Voices…) now always opens Home.

## [0.10.0] — 2026-12-07
### Added
- **New Studio Bangla voice (engine v3):** IndicF5 by AI4Bharat, the most natural free Bangla model, speaks
  each part by copying the tone of an emotional sample of the same voice: calm, happy, sad, angry, scared,
  surprised, disgusted, whisper and storytelling.
- **Sounds in Bangla:** `[laugh]`, `[chuckle]`, `[sigh]`, `[gasp]`, `[crying]`, `[sniff]`, `[cough]` and more
  are made in the same voice and placed where you put the tag. New tag buttons: Whisper, Laugh, Crying, Sigh,
  Gasp, Story.
- **Accounts** on Home and in Settings → Manage: Kaggle, Hugging Face and Google Colab, each green with
  **Connected** and **Edit** (use another account, change the key, disconnect), or **Connect**.
- **Step-by-step connect screens**: one step at a time with a progress bar and the list of steps; the next
  step opens by itself when you come back from the page. Kaggle in 4 steps with a **Paste** button;
  **Sign in with Hugging Face** (nothing to copy) or a pasted token; Colab with Google sign-in.
- **Set up Bangla voice** (owner, once) from Settings: runs on your Kaggle, ticks the two Agree pages by
  itself, and plays four test clips at the end. Studio uses the new voice at once.
- The same setup as a Colab notebook (`studio/Vokal_Bangla_Voice_Setup.ipynb`), as a fallback.

### Changed
- Bangla speech flows across sentences (sentences in one mood are made together) and `[hmm]` reads as a natural "হুম…".
- If the new Bangla voice cannot be used, svara-TTS takes over by itself. English voices are unchanged.

### Security
- Hugging Face sign-in uses OAuth with PKCE and a checked random state; no secret is in the app.
- Every key and token is encrypted with its own Android Keystore key; the Kaggle key is sent only to Kaggle
  (redirects are followed by hand) and only over HTTPS.
- The Bangla setup's private Kaggle script, which holds the Hugging Face token, is deleted when it ends.

### Fixed
- The listening check no longer ignores Bangla vowel signs, so it now notices mispronounced words when it
  chooses the clearest take.

## [0.9.0] — 2026-12-06
### Added
- **Automatic Studio on Kaggle:** choose "Kaggle · automatic", tap Start, and the app sends the job to your
  own free Kaggle account, follows it and brings the audio back by itself. A separate progress screen shows
  each stage and the time; the result shows a short check (sentences, takes made again, listening check,
  tags used). Problems (no internet, wrong key, phone not verified, weekly GPU time used up) are explained.
- **Kaggle account** (first-time setup screen and Settings): create account, verify phone and get an API key
  with one button each; the key is checked with Kaggle before it is kept, and stored encrypted on the phone.
- Studio "Where" step (Kaggle or Colab) and quality choice (Best or Fast).
- Voice engine v2 (Colab and Kaggle): one sentence per take, pauses from punctuation and paragraphs, Bangla
  numbers read as words, `[hmm]` and `[breath]` tags for every voice, Whisper listening check that keeps the
  clearest of 2–3 takes, even loudness, hum removal and soft joins.

### Changed
- Every visit to "On this phone" or Studio starts with an empty page; older audio is in History. The Generate
  tab and the new Done buttons always return to the choice of the two modes.
- The app now has the INTERNET permission, used only for Kaggle Studio (see docs/PRIVACY.md).

## [0.8.0] — 2026-12-06
### Changed
- Studio has three steps: Write, Voice, Make. **Start in Colab** saves the Studio file into Downloads by
  itself and opens Colab in an in-app browser tab (Chrome Custom Tabs) instead of switching apps.
- When you come back from Colab, the app finds the new `vokal-studio-*.wav` in Downloads and adds it by
  itself (after a one-time "allow access to audio" question); "Choose the file myself" still works.
- "On this phone" and Studio keep their own text and their own latest audio; Studio audio no longer
  appears on the phone screen.
- Shorter texts on the Generate and Studio screens; help is folded away under "Problems in Colab?".

## [0.7.0] — 2026-12-06
### Added
- **Generate now starts with a choice:** "On this phone" (offline) or "Studio" (most natural). Each opens
  its own screen.
- **Studio** guides you in four steps: write the text (with emotion buttons), choose a Studio voice, make
  the audio in your own free Google Colab session, and import it. The app saves a small "Studio file"
  that the notebook reads, so nothing is typed into code in Colab. The app still has no internet permission.
- Studio notebook `studio/Vokal_Studio.ipynb`: Bangla and Indian English with svara-TTS (emotion tags
  [happy] [sad] [angry] [fear] [surprised] [disgust] and styles [clear] [formal] [chat]) and US English
  with Chatterbox-Turbo (sound tags [laugh] [chuckle] [sigh] [gasp] [cough] … and [whisper]); an
  optional own-voice sample for US English (reference-based copy, not training).
- Emotion and sound tag buttons in Studio mode, chosen by the text's language; a warning lists tags the
  chosen Studio voice cannot perform.
- The app carries a copy of the Studio notebook. When Colab cannot load it from GitHub ("Notebook not found",
  "rate limit exceeded" on busy mobile networks), "Save notebook file" + Colab's "Upload notebook" works
  without GitHub. A "Problems in Colab?" section explains this and the usual GPU and download issues.
- Colab steps match what a phone shows (menu ☰ → Runtime → Run all), as a numbered list.
- Imported Studio audio (WAV, MP3, M4A, OGG, FLAC) appears as the latest result and in History, with
  Listen, Save to phone and Share (saved and shared in its own format).

### Changed
- On the phone, skipped emotion tags now come with a hint that Studio mode can perform them.

## [0.6.0] — 2026-12-06
### Added
- Delivery tags with tap-to-insert buttons: [pause], [pause 2s], [slow], [fast], [soft], [loud], [normal].
  Tags a voice cannot perform (e.g. [laughs]) are skipped and listed after generating.
- Expressiveness slider (VITS noise scale): calm, natural or lively delivery.
- Readable voice names with their language (e.g. "Amy · English", "Female · বাংলা").
- The voice switches automatically to one that reads the text's language; a warning appears when no
  matching voice is installed.

### Fixed
- Voices can be renamed (e.g. "Bangla 1", "English 2") and keep their language.
- The last generated audio stays on the Text to Speech screen after switching apps.
- The voice-import message now disappears after a few seconds.
- The bottom menu shows "Projects" instead of a cut-off "My…".

## [0.5.0] — 2026-12-05
### Added
- Offline speech engine (sherpa-onnx) inside the app: Text to Speech now really speaks.
- Import voice files (.zip, .tar.bz2, .tar.gz sherpa-onnx VITS/Piper voices) in Model Manager;
  each voice is tested by loading it before it is kept, and can be removed again.
- Voice choice, speed (0.5–2.0×) and speaker choice for multi-speaker voices.
- Generation with real progress (sentence by sentence), cancel, playback, Save to phone and Share.
- History lists every generated audio with play, save, share and delete.

### Changed
- Separate APKs per processor type; most phones use the arm64-v8a APK.
- Database upgraded to version 3; existing data is kept.

## [0.4.0] — 2026-12-05
### Changed
- Recording packages are now Alpha 5, Beta 10, Gamma 20, Delta 30 and Epsilon 45 minutes; the
  60-minute package was removed. Voices recorded with 0.3.0 keep their recordings and length.
- Cloud builds produce a small, optimised release APK signed with one permanent key. New versions
  install over the old one (no uninstall), and every build has a higher version code.

## [0.3.0] — 2026-12-05
### Added
- Guided personal voice recording: recording language, package choice (Alpha 20, Beta 30, Gamma 45, Delta 60 minutes),
  ownership consent with a randomised spoken statement, microphone test, two reference clips and
  guided reading sessions with a countdown, live microphone level, playback, retake and resumable progress.
- Measured quality results after every take (speech, volume, background noise, clipping, reading
  length, long silences) shown as Accepted, Review required or Retake required. Speaker and reading
  checks are shown as not available until their AI models exist.
- Original passage library: 45 reading passages and 2 reference passages each in Bangla and English.
- Saved recording progress screen; My Voices lists voices in progress; a voice can be deleted with
  all of its recordings and consent.
- Microphone permission (`RECORD_AUDIO`), requested only when recording starts.
- Unit tests for audio analysis, quality rules, consent statements, passage selection and format,
  the shipped passage files, the WAV header and the database migration.

### Changed
- Local database upgraded to version 2; existing projects and pronunciations are kept.
- Diagnostics now reports microphone recording as available.

## [0.2.0] — 2026-12-04
### Added
- Design system from the UI design gallery: brand palette, status colours, cards, info notes,
  status rows, option cards, empty states and buttons.
- Original line icons drawn in code (no icon library).
- Top bar with theme toggle and full menu; bottom navigation on phones; side bar on tablets.
- Welcome screen with language and appearance choice (first launch, no account).
- Home, Text to Speech (TXT import, word/character count, duration estimate, autosaved draft),
  pronunciation dictionary, projects with autosaving editor, history, My Voices, Voice Designer,
  Audio Studio, Model Manager, model details, storage, privacy, help center, problem report and diagnostics.
- "Larger text" accessibility setting.
- Local database (Room) for projects and pronunciations.
- Unit tests for script statistics and input validation.

### Changed
- Recording colour updated to `#C83B49`; warning colour `#9A6517` added.

### Removed
- `material-icons-core` dependency.

## [0.1.0] — 2026-12-04
### Added
- Project documentation, Android project (Kotlin, Compose, Material 3), splash screen and adaptive icon.
- Bangla and English interface, light/dark/system theme.
- Recording package rules (Alpha, Beta, Gamma, Delta) with unit tests.
- GitHub Actions workflow that tests, builds and publishes the debug APK.
