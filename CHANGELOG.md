# Changelog

All notable changes to this project are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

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
