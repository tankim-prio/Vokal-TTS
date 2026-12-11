# Privacy design

Voice recordings are sensitive personal data. This document must always match what the code really does.

## Current version (0.10.4)
- No app account, no analytics, no ads. The app never sees a password: every sign-in happens on the
  service's own page (Kaggle, Hugging Face, Google) in a browser tab.
- Internet is used only for the user's own accounts, after the user connected them, always over HTTPS:
  - **Kaggle** (`api.kaggle.com`): Studio sends the script, the chosen voice, the quality and the name of the
    Bangla voice copy as a private notebook in the user's account, and downloads the finished audio and a small
    report. Downloads follow redirects by hand so the Kaggle key is sent only to Kaggle's own hosts.
  - **Hugging Face** (`huggingface.co`): only to connect the account (sign-in, or checking a pasted token), to
    check whether the user agreed to the two AI4Bharat model pages, and for the owner's one-time Bangla voice
    setup. Sign-in uses OAuth with PKCE and a random state value; the app asks only for: username, reading the
    gated models the user agreed to, and creating the one repository the app makes (`contribute-repos`).
  - **Colab**: nothing is sent by the app; Colab gives apps no key. The app only remembers "signed in".
  - Nothing is sent to the developer or any other service.
- Bangla setup through Colab (0.10.4): the app copies the owner's Hugging Face token to the clipboard only when
  the owner taps "Copy token", marked sensitive on Android 13+ so it is hidden from the clipboard preview, for
  pasting into the owner's own Colab notebook. The app then checks the owner's copy on Hugging Face with a
  HEAD request. Kaggle's weekly GPU time is read from the owner's Kaggle account (no other data).
- Notifications (0.10.3): asked only when the owner starts the Bangla voice setup, used for one notification
  when it ends ("ready" or "stopped"). It names no account, voice or token. Declining changes nothing else.
- Keys and tokens (Kaggle key, Hugging Face token) are stored only on the phone, each encrypted with its own
  Android Keystore key (AES-GCM) that never leaves the device. Settings → Accounts → Edit → Disconnect deletes
  them. App data is excluded from backups and device transfer.
- The owner's Bangla voice setup puts the Hugging Face token into a **private** script on the owner's own
  Kaggle account (the script needs it to save the voice copy). The script never prints or reports the token,
  and the app deletes the script from Kaggle as soon as the setup finishes, fails or is stopped.
- Microphone (`RECORD_AUDIO`) is requested only when the user starts recording, after an explanation.
  Recording stops if the app is hidden; nothing records in the background.
- Personal voice data is stored only in private app storage:
  - `files/recordings/<voice>/sessions/` and `/reference/` — accepted sessions and reference clips (WAV).
  - `files/recordings/<voice>/room/` — 15-second room-sound samples, one per sitting (0.10.17). They stay on the phone.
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
- "Create my voice" (0.11.0) uploads one voice's sessions and room samples ONLY after the user taps "I agree,
  start", to a private dataset in the user's own Hugging Face account (`<user>/vokal-my-voice-<id>`). A private
  Kaggle notebook in the user's account (it carries the Hugging Face token) cleans them and is deleted when it
  ends. Cleaned copies and the reference clip stay in that private dataset; "Delete online copy" deletes it.
  Results to listen to are kept in `files/recordings/<voice>/clone/`.
- Offline voice (0.12.0): the private Kaggle notebook downloads the cleaned recordings from the user's private
  dataset, trains the voice, and the app downloads the finished voice package into `files/voice-packs/`. A copy of
  the package is kept in the same private dataset (`offline/`). The notebook is deleted when it ends.
- Deleting a voice removes its recordings, reference clips, room-sound samples, consent record and consent audio.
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
