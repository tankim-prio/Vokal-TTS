# Privacy design

Voice recordings are sensitive personal data. This document must always match what the code really does.

## Current version (Phase 1)
- Collects **no** personal data. No account, no analytics, no network calls, no microphone use.
- Stores only two preferences on the phone: theme choice and interface language.
- Android auto-backup is disabled (`android:allowBackup="false"`).

## Planned rules (apply as features are added)
- Everything stays on the phone by default (private app storage).
- Microphone permission is requested only when the user starts recording, after an explanation.
- Explicit voice-ownership consent + randomized spoken consent statement, stored separately from training data.
- Optional cloud training (Colab/Kaggle) only after the user sees: what is uploaded, where, why, and how to delete it.
- Full voice deletion: profile, raw/processed recordings, reference audio, embeddings, manifests, personal weights, temp files, internal backups — with a clear list of what cannot be deleted by the app (files already exported or uploaded by the user).
- No personal voice data in logs.
- A privacy policy web page (free static hosting) will be prepared before any public release.
