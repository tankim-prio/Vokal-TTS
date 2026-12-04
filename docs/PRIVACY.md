# Privacy design

Voice recordings are sensitive personal data. This document must always match what the code really does.

## Current version (0.2.0)
- No account, no analytics, no ads, no network permission (the app cannot use the internet).
- No microphone use yet.
- Stored on the phone only: theme, larger-text and language preferences, the Text-to-Speech draft,
  projects and pronunciation entries (Room database).
- Android cloud backup and device-to-device transfer are disabled for all app data.
- "Delete all app data" erases everything the app stored, after confirmation.
- "Report a problem" hands text to an app the user chooses; it can include app version, phone model
  and Android version (user can untick this). No voice data is ever attached.

## Planned rules (apply as features are added)
- Everything stays on the phone by default (private app storage).
- Microphone permission is requested only when the user starts recording, after an explanation.
- Explicit voice-ownership consent + randomized spoken consent statement, stored separately from training data.
- Optional cloud training (Colab/Kaggle) only after the user sees: what is uploaded, where, why, and how to delete it.
- Full voice deletion: profile, raw/processed recordings, reference audio, embeddings, manifests, personal weights, temp files, internal backups — with a clear list of what cannot be deleted by the app (files already exported or uploaded by the user).
- No personal voice data in logs.
- A privacy policy web page (free static hosting) will be prepared before any public release.
