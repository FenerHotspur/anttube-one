# AI_HANDOFF — ANTTUBE ONE

This file lets any developer or AI assistant (Claude, ChatGPT, Gemini, …) continue the project without earlier chat history. Keep it short and update it with every significant change.

## What it is
Lightweight Android TV launcher (~200 KB): six themes, App Switcher, Control Center. Pure Java on Android Views, no AndroidX. See README.md and CHANGELOG.md.

## Entry points
- `app/` — launcher module (Java)
- `scripts/` — build/install helpers · `downloads/` — released APKs · `docs/` — images

## Build / test
`gradlew assembleDebug`, install with `adb install -r`. Tested on a 1.8 GB Thomson Android TV (Android 14, 32-bit ARM). Automated: `tests/tv` drives the launcher on an Android TV emulator in GitHub Actions ("TV emulator test"); never run it on the owner's TV (it installs and removes a probe app).

## Known limitations
Tuned for low-memory TVs; keep the no-dependency rule (APK size is a feature).

Licence: MIT (see LICENSE).

## Rules
- The owner (GitHub: FenerHotspur) makes product decisions. Ask before purchases, publishing, deleting or visibility changes.
- Never commit secrets (keystores, API keys, Plex tokens, `.env`, `local.properties`).
- Work on a branch and open a pull request; never force-push the default branch.
- Keep this project separate from the owner's other projects (RetroVision, Holte Station, KarıncaTube, AntTube One, Teddy Vera).
