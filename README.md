# Vokal TTS

**Your Voice. Your Creativity.**

Vokal TTS is an Android app (in development) for AI text-to-speech, original voice design and
personal voice cloning in **Bangla and English** — built with free, open-source tools and a strict
**$0 additional development budget**.

> ⚠️ Early development. The current app is a foundation (navigation, theme, language settings).
> It does **not** generate AI speech yet. See [`PROJECT_STATUS.md`](PROJECT_STATUS.md) for the honest, current state.

## Planned features
- Text to speech for long YouTube / audiobook narration
- Voice Designer — create original synthetic voices
- Create My Voice — guided recording packages **Alpha (α) 5 min, Beta (β) 10, Gamma (γ) 20, Delta (δ) 30, Epsilon (ε) 45**
- Recording quality checks: noise, speech detection, speaker consistency, reading mistakes
- My Voices library with upgrades between packages
- Audio Studio editing, MP3 / WAV export, projects, history, backup
- Privacy first: everything stays on your phone unless you choose otherwise

## How it is built (no Android Studio needed)
1. Code lives in this GitHub repository.
2. GitHub Actions compiles the app in the cloud (`.github/workflows/android-build.yml`).
3. You download the APK from the **Actions** tab and install it on your phone — step by step in [`docs/BUILD.md`](docs/BUILD.md).

## Documents
| File | Purpose |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | Permanent project rules |
| [`PROJECT_STATUS.md`](PROJECT_STATUS.md) | What is done, tested, planned, blocked |
| [`docs/MASTER_SPEC.md`](docs/MASTER_SPEC.md) | Full original specification |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | How the code is organised |
| [`docs/BUILD.md`](docs/BUILD.md) | Cloud build + install on your phone |
| [`docs/TESTING.md`](docs/TESTING.md) | Automated and phone tests |
| [`docs/PRIVACY.md`](docs/PRIVACY.md) | Privacy design |
| [`docs/MODEL_LICENSE_REGISTER.md`](docs/MODEL_LICENSE_REGISTER.md) | AI model licences |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Technical decision record |
| [`docs/RELEASE_CHECKLIST.md`](docs/RELEASE_CHECKLIST.md) | Future Play Store checklist |
| [`SECURITY.md`](SECURITY.md) | Security rules |
| [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) | Open-source licences used |
| [`CHANGELOG.md`](CHANGELOG.md) | Changes per version |

## Licence
A licence for this project's own code has not been selected yet (owner decision).
