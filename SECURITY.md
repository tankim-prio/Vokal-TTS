# Security — Vokal TTS

## Never commit
- Voice recordings, consent recordings, voice profiles, speaker embeddings, personal model weights
- Signing keystores (`*.jks`, `*.keystore`), passwords, API keys, tokens, `local.properties`
These patterns are blocked in `.gitignore`. Release signing (later) will use GitHub encrypted secrets.

## App rules
- Private app storage by default; exports only through the Storage Access Framework / MediaStore.
- Only required permissions; microphone requested when the user starts recording, with an explanation.
- Only the launcher activity is exported.
- Cleartext (non-HTTPS) network traffic is disabled.
- Imported files and models: validate type, size and checksum; protect against path traversal; never execute imported code.
- No personal voice data in logs or diagnostics.
- Android auto-backup is disabled so voice data is never copied to cloud backups without consent.

## CI rules
- Workflow permissions: `contents: read` only.
- Standard GitHub-hosted runners only; actions from official `actions/*` and `gradle/*` publishers.
- Gradle wrapper is validated on every build.

## Reporting a vulnerability
The owner has not configured a contact address yet. Until then, use GitHub's private vulnerability reporting on this repository if enabled.
