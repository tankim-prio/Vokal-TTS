# Testing

## Automated (cloud — GitHub Actions)
| Suite | Command | Status |
|---|---|---|
| Domain unit tests (recording packages, upgrades, sessions) | `./gradlew :core:domain:test` | 11/11 passed locally (2026-12-04); cloud run pending |
| App unit tests | `./gradlew testDebugUnitTest` | Written, first run pending |
| Android lint | `./gradlew lintDebug` | First run pending |

Reports are uploaded as the **build-reports** artifact on every run.

## Real-device tests (owner's phone)
These cannot be done in the cloud. Record results here with date, phone model and Android version.

### Phase 1 phone checklist
- [ ] App installs and opens
- [ ] Splash screen shows the Vokal logo briefly, no long delay
- [ ] Five bottom tabs work: Home, Generate, My Voices, Projects, Settings
- [ ] Settings → Language → বাংলা switches the whole interface to Bangla; English switches back
- [ ] Settings → Theme → Light / Dark / System each work, and the choice is remembered after closing the app
- [ ] Rotating the phone keeps the current tab
- [ ] Large system font size (phone Settings → Display → Font size) still looks usable
- [ ] TalkBack reads the tab names and buttons

| Date | Phone | Android | Result | Notes |
|---|---|---|---|---|
| — | — | — | — | — |

## Rule
Never mark a test as passed unless it was actually run. Link the GitHub Actions run for automated results.
