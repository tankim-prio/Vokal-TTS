# Testing

## Automated (cloud — GitHub Actions)
| Suite | Command | Runs on |
|---|---|---|
| Domain unit tests (packages, progress, script statistics, input rules, audio analysis, quality rules, consent statements, passage selection and the shipped passage files) | `./gradlew :core:domain:test` | Every build |
| App unit tests (preferences, WAV header, database migration SQL vs. Room's exported schema) | `./gradlew testDebugUnitTest` | Every build |
| Studio notebook (tag parsing, svara token decoding, audio assembly, notebook up to date) | `python -m pytest studio` | Every build |
| Android lint (errors fail the build, incl. missing Bangla translations) | `./gradlew lintDebug` | Every build |

Reports are uploaded as the **build-reports** artifact on every run.

## Real-device tests (owner's phone)
These cannot be done in the cloud. Record results with date, phone model and Android version.

### Phone checklist — version 0.9.0 (automatic Kaggle Studio)
- [ ] Generate → choice; Done and the Generate tab always come back to it; pages start empty
- [ ] Studio: Write → Voice → Where (Kaggle / Colab, Best / Fast) → Start
- [ ] First time with Kaggle: setup screen; the three buttons open Kaggle inside the app; wrong key → clear message; right key → "Signed in as …"
- [ ] Continue → progress screen: Sending → Waiting for a free GPU → Making and checking → Bringing the audio back, with time
- [ ] Leave the screen and come back (or close the app): it keeps waiting and the audio appears
- [ ] Result: check card (sentences, made again, listening check, tags) + Listen / Save / Share; Done → Generate; Make another → empty Studio
- [ ] Settings → Kaggle account: shows the account; Change and Remove work

### Phone checklist — version 0.8.0 (Studio, automatic hand-over)
- [ ] Make Studio audio, then open "On this phone": its "Your audio" card does not show the Studio audio; its text box has its own text
- [ ] Studio shows "Step x of 3"; step 3 **Start in Colab** opens Colab inside the app (Custom Tab) without a save dialog
- [ ] In Colab, "Choose files" shows vokal-studio-file.json in Downloads (only one copy, replaced each time)
- [ ] Back in the app after Colab finished: after allowing audio access once, the audio appears by itself and plays
- [ ] Refuse the permission → the file picker opens instead
- [ ] "Problems in Colab?" → "Use the app's notebook copy" saves Vokal_Studio.ipynb and opens Colab's start page

### Phone checklist — version 0.7.0 (Studio)
- [ ] Generate shows two cards, "On this phone" and "Studio"; each opens its own screen; Back returns to the choice
- [ ] Studio step 1: emotion buttons appear (Bangla: Happy, Sad, Angry, Afraid, Surprised, Clear; English text: Happy, Angry, Surprised, Whisper, Laugh, Chuckle, Sigh, Gasp)
- [ ] Step 2: the matching voice is marked "Recommended"; "My voice sample" needs the tick box before Continue
- [ ] Step 3: **Save Studio file** → save in Downloads → **Open Studio in Colab** opens the notebook (after the merge)
- [ ] In Colab (phone): ☰ → Runtime → Run all → Run anyway → Choose files → pick vokal-studio-file.json → the audio plays and downloads
- [ ] "Problems in Colab?" → **Save notebook file** → Open Colab → Upload notebook → Vokal_Studio.ipynb opens and runs the same way
- [ ] Step 4: **Import Studio audio** → choose the file from Downloads → it plays; History lists it as "Studio · Bangla female"
- [ ] Save to phone and Share keep the file type (WAV)
- [ ] Switch back to "On this phone" → generate with [happy] → note says the tag works in Studio mode

### Phone checklist — version 0.6.0 (clearer voices, delivery tags)
- [ ] Voices show as "Amy · English (US)" and "Female · বাংলা" in Text to Speech and Model Manager
- [ ] Type Bangla text while the English voice is selected → the Bangla voice is selected automatically
- [ ] Delete the Bangla voice, type Bangla text → a warning says the voice reads English
- [ ] Tap Pause / Slow / Fast / Soft / Loud → tags appear at the cursor; the audio follows them
- [ ] Type [laughs] → after generating, a note says it was skipped
- [ ] Expressiveness slider: calm vs lively sound different
- [ ] Import message disappears after about 6 seconds; bottom menu says "Projects"

### Phone checklist — version 0.5.0 (offline speech)
- [ ] Download a test voice on the phone:
      English: `https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-amy-low.tar.bz2` (67 MB)
      Bangla: `https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-coqui-bn-custom_female.tar.bz2` (108 MB)
- [ ] Settings → Model Manager → **Import voice file** → pick the downloaded file → "… is ready" appears
- [ ] A random file (e.g. a photo) is refused with a clear message
- [ ] Text to Speech: type text → choose the voice → **Generate** → progress "part x of y" → **Listen** plays it
- [ ] Speed slider changes the speaking speed; **Cancel** stops a long generation
- [ ] **Save to phone** creates a .wav in the chosen folder; **Share** opens the share sheet
- [ ] History lists the audio; play and delete work
- [ ] Airplane mode on: generation still works (fully offline)
- [ ] Remove the voice in Model Manager; Text to Speech then asks for a voice file again

### Phone checklist — version 0.3.0 (guided recording)
- [ ] My Voices → **Create my voice** → choose বাংলা or English → choose a package (try Alpha, 5 min) → Continue
- [ ] Consent: Android asks for the microphone only now; tick the box, record the statement, **Listen** plays it back
- [ ] Deny the microphone once: the app explains why and offers **Open app settings**
- [ ] Microphone test: speak normally → Volume / Noise / Distortion show real results; try whispering and a noisy room
- [ ] Reference: record both passages; a silent take is rejected ("No speech heard")
- [ ] Session: 3-second countdown, live level bar, timer; stopping shows Accepted / Review required / Retake required
- [ ] **Retake**, **Listen**, **Save & next**, **Show a different passage** and **A−/A+** all work
- [ ] Progress bar grows only after saving an accepted take; rejected takes do not count
- [ ] Press Home during a recording: on return the app says the recording stopped and asks to read again
- [ ] **Save & exit** → progress screen; close the app fully, reopen → My Voices → **Resume** continues where you stopped
- [ ] Switch the interface to বাংলা while recording English (and the reverse)
- [ ] Delete the voice from its progress screen (confirmation shown); it disappears from My Voices

### Phone checklist — version 0.2.0
- [ ] First launch shows the Welcome screen; English/বাংলা and Light/Dark/Auto work; **Get started** opens Home
- [ ] Top bar: moon/sun button switches theme; ☰ opens the menu with every screen
- [ ] Bottom bar: Home, Generate, My Voices, My Projects, Settings
- [ ] Generate: type a script → word count and duration update; close and reopen the app → script is still there
- [ ] Generate: **Import TXT** loads a `.txt` file; **Save to project** creates a project
- [ ] My Projects: create, rename, edit, reopen, delete (with confirmation)
- [ ] Pronunciation dictionary: add an entry, try the same word again (should be refused), remove it
- [ ] Settings: language, theme and **Larger text** all work and are remembered
- [ ] Storage shows real sizes; Diagnostics shows your phone model, Android version and RAM
- [ ] Report a problem: **Share report** opens the share menu (email, etc.)
- [ ] Privacy → Delete all app data: asks for confirmation, then the app restarts at Welcome
- [ ] Rotate the phone and use a large system font: everything stays readable
- [ ] TalkBack reads buttons, tabs and status rows

| Date | Phone | Android | Result | Notes |
|---|---|---|---|---|
| 2026-12-04 | — | — | 0.1.0 installed and opened | Details not yet reported |

## Rule
Never mark a test as passed unless it was actually run. Link the GitHub Actions run for automated results.
