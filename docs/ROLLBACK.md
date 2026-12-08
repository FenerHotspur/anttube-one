# Backup & rollback

- ANTTUBE ONE is a separate package (`dk.anttube.one`). It never modifies, updates or reads data of DanishAntTube, KarıncaTube, Karlı Ekran, Plex or the TV launcher.
- It is **not** the default HOME app. The HOME entry exists only as a disabled `activity-alias`.
- Remove completely: `scripts\3_rollback.bat` (= `adb uninstall dk.anttube.one`).
- Source backup: keep this folder in `Documents\Projelerim\AntTubeOne` and zip it before big changes (`AntTubeOne-backup-YYYYMMDD.zip`).

## Only with your explicit approval: make it selectable as HOME
`adb shell pm enable dk.anttube.one/.HomeAlias` → then pick it in Android settings.
Undo: `adb shell pm disable dk.anttube.one/.HomeAlias` (the TV launcher returns immediately).
