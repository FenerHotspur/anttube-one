# Changelog

## Unreleased — new icon (2026-12-24)
- New launcher icon and TV banner, drawn as vector and exported from the owner's icon set. The old files are in the tag `backup/icons-2026-12-24`.
- No new APK yet: it has to be built and signed on the owner's laptop.

## v2.5 — stability (tested on an Android TV 14 emulator, not yet on the real TV)
Old and new code ran through the same remote-control test (`tests/tv`): see the pull request for the results.
- Apps installed or removed while another app is in front now show up when you return (before: only after a restart).
- An install no longer steals the focus from the open theme picker (before: OK then opened a random app).
- A system component change no longer rebuilds the home screen and moves the focus.
- Cinema: the Control Center / Themes buttons under the rows were selectable but never drawn; title no longer lies over the rows.
- Blade: the selected row is readable (dark text on the light bar).
- App Switcher ignores the release of a key that was pressed in another window (holding MENU). Not reproduced on the emulator; check with the real remote.
- No threads left behind when the launcher is closed; Control Center opens before it reads the app names.
- Texts: Holte Station instead of DanishAntTube, six themes instead of five.

## v2.4 — uniform app tiles
- Glass theme and App Switcher use one tvOS-style tile for every app (the app's own icon on a tint of its own colour).
- Glass shelf and drawer list the most recently used apps first.

## v2.3 — App Switcher
- Hold MENU opens a card carousel: ◀ ▶ browse, OK return, ▲ remove, Close All, hold OK for Android's App info / Force stop.
- "AntTube Switcher" entry in the TV app list; optional extra key (INFO / RED / GUIDE).
- Honest about Android 14 limits: removing a card never claims the app was closed.

## v2.2 — Glass theme
- Sixth theme: featured top shelf, frosted glass shelf (pre-blurred, no live blur), app drawer, drawn scenes, adaptive tint.

## v2.1 — performance pass
- Cold start −26 %, warm start −15 %, theme switch −10…22 % (measured on the TV).

## v2.0
- Five themes, Control Center, measured start-up and frame monitor.
