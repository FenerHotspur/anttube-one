# ANTTUBE ONE v2.3–2.4 — App Switcher + uniform app tiles (tested on the Thomson TV, 2026-12-09)

## Files
New: AppSwitcherActivity.java, AppleTile.java, scripts 10–13.
Changed: MainActivity.java (hold MENU / optional key, test hook open_app, undismiss on launch), Prefs.java (dismissed list, get/put),
IconCache.java (shutdown), GlassTheme.java (uniform tiles, recency order), AndroidManifest.xml (switcher activity + PACKAGE_USAGE_STATS),
res/values/strings.xml, app/build.gradle (2.4 / code 7). The separate AntTube app was not touched.

## Tested on the TV (scripts\10_test_app_switcher.bat, ADB)
Hold MENU opens switcher ✔ · LEFT/RIGHT ✔ · UP removes card ✔ · OK switches to app (VLC came to front) ✔ ·
Hold OK opens Android App info (Force stop) and BACK returns to the switcher ✔ · Close All ✔ · BACK exits to launcher ✔ ·
opened from TV app list entry "AntTube Switcher" ✔ · all 6 themes run, no crash ✔ · switcher opens in 82–145 ms.

## Android limitations (honest)
- Android 14: a launcher cannot terminate other apps (killBackgroundProcesses only affects its own app). UP / Close All remove list entries only; real termination = hold OK -> Force stop.
- This TV's usage log records no app switches after boot (only 2 "to front" events in 3 days, with access granted), so the list = apps opened from ANTTUBE ONE. Apps opened from the TV's own home screen do not appear.
- No live app snapshots: Android gives launchers no access to other apps' screens; cards show the app's own icon.
- The remote shortcut works while ANTTUBE ONE is in front. Elsewhere: open "AntTube Switcher" from the TV app list, or map it with a button-mapper app.
