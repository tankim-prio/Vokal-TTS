# Architecture — Vokal TTS

## Modules (current)
```
Vokal-TTS/
├── app/            Android application: Compose UI, navigation, platform code (DataStore, later audio/AI)
├── core/domain/    Pure Kotlin business rules (no Android) — fast JVM unit tests
├── docs/           Specification, build, testing, privacy, licences, decisions
└── .github/workflows/android-build.yml   Cloud build
```
The master spec proposes many more modules (`core/database`, `features/*`, `ai/*` …). They will be
created when the code for them exists, so the build stays simple and fast on free CI minutes.

## Layers
| Layer | Where | Rule |
|---|---|---|
| UI | `app/.../ui/` | Compose screens, no business rules, all text from string resources |
| State | ViewModels (`StateFlow`) | Survives rotation, exposes immutable UI state |
| Data | `app/.../data/` | DataStore preferences now; Room, file storage later |
| Domain | `core/domain` | Pure Kotlin: packages, durations, upgrades, later text normalisation & segmentation |
| AI engines (later) | `app/.../ai/` behind a `VoiceEngine` interface | Each engine declares its real capabilities; engines are replaceable |

## Dependency injection
Manual: `VokalApplication` owns an `AppContainer` that creates shared objects (e.g. `UserPreferencesRepository`).
ViewModels get dependencies through a factory. Switch to Hilt only if the object graph becomes large.

## Key decisions
See [`docs/DECISIONS.md`](docs/DECISIONS.md).
