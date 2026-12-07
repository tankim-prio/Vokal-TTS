# Privacy design

Voice recordings are sensitive personal data. This document must always match what the code really does.

## Current version (0.9.0)
- No account, no analytics, no ads.
- Internet (0.9.0) is used for one thing only: Studio on the user's own Kaggle account, after the user
  connected it. The app then sends the script, the chosen voice and quality to `api.kaggle.com` as a private
  notebook in that account, and downloads the finished audio and a small report. Nothing else is sent, and
  nothing is sent to the developer or any other service.
- The Kaggle username and API key are stored only on the phone; the key is encrypted with an Android Keystore
  key (AES-GCM) that never leaves the device. "Kaggle account → Remove" deletes both. App data is excluded
  from backups.
- Microphone (`RECORD_AUDIO`) is requested only when the user starts recording, after an explanation.
  Recording stops if the app is hidden; nothing records in the background.
- Personal voice data is stored only in private app storage:
  - `files/recordings/<voice>/sessions/` and `/reference/` — accepted sessions and reference clips (WAV).
  - `files/consent/<voice>/` — the spoken consent statement, kept apart from training recordings.
  - Database tables `voice_profiles`, `voice_consents` (statement text, revision, date, language) and
    `voice_recordings` (passage, duration, measured speech length, checksum).
  - `cache/takes/` — the take being reviewed; deleted when discarded and on the next app start.
- Microphone-test recordings and rejected takes are never kept.
- Imported voice files: `files/voice-packs/<folder>/` (chosen by the user through the system file picker;
  no storage permission). Generated speech: `files/outputs/` plus the `generations` table (text, voice name, length).
- Speech is generated on the phone; text and audio are never sent anywhere.
- Studio mode: the app only copies the text to the clipboard and opens the notebook link in the browser.
  The user pastes the text into their own Google Colab session; Colab (Google's terms) runs the models and
  downloads them from Hugging Face. The finished audio comes back only when the user imports it through the
  system file picker. The optional "my voice sample" (US English) is uploaded by the user into their own
  Colab session after ticking an ownership confirmation; it is not stored by the app.
- Studio (0.8.0): "Start in Colab" writes `vokal-studio-file.json` (text + voice) into the phone's Downloads
  folder and opens Colab in a Chrome Custom Tab. To pick up the result by itself, the app asks once for
  access to audio files (READ_MEDIA_AUDIO, or READ_EXTERNAL_STORAGE on Android 12 and older) and then only
  looks for files named `vokal-studio-*` added after Start. Refusing is fine: the user can pick the file.
- Sharing uses a FileProvider limited to `files/outputs/`; recordings, consent audio and voices can never be shared through it.
- Deleting a voice removes its recordings, reference clips, consent record and consent audio.
  Files the user exported or uploaded elsewhere must be deleted separately (the app says so).
- Stored on the phone only: theme, larger-text and language preferences, the Text-to-Speech draft,
  projects and pronunciation entries (Room database).
- Android cloud backup and device-to-device transfer are disabled for all app data.
- "Delete all app data" erases everything the app stored, after confirmation.
- "Report a problem" hands text to an app the user chooses; it can include app version, phone model
  and Android version (user can untick this). No voice data is ever attached.

## Planned rules (apply as features are added)
- Everything stays on the phone by default (private app storage).
- Optional cloud training (Colab/Kaggle) only after the user sees: what is uploaded, where, why, and how to delete it.
- Full voice deletion: profile, raw/processed recordings, reference audio, embeddings, manifests, personal weights, temp files, internal backups — with a clear list of what cannot be deleted by the app (files already exported or uploaded by the user).
- No personal voice data in logs.
- A privacy policy web page (free static hosting) will be prepared before any public release.
