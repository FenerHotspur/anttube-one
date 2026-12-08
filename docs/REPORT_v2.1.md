# ANTTUBE ONE v2.1 + Thomson TV tuning — measured report (2026-12-08, 23:50–23:58)

Measured on the real Thomson TV (Android 14, MediaTek m7632, 4 cores, 1.8 GB RAM) with `scripts\4_benchmark.bat`:
same keys, same order, same pauses for both versions. Raw logs: `test\bench_v2.0_a.txt`, `test\bench_v2.1_a.txt`, `test\bench_v2.1_b.txt`.
Note: round `v2.0_b` did not install (Android refuses a downgrade over ADB on this TV), so that file is really a second v2.1 run.
Both versions ran after the TV tuning below, so the TV changes do not favour either version.

## App: v2.0 → v2.1
| Metric | v2.0 | v2.1 (run a / run b) | Change |
|---|---|---|---|
| Cold start, `am start -W` (5 runs, median) | 464 ms | 342 / 346 ms | **−26 %** |
| Cold start, process → first frame (app log, median) | 416 ms | 313 ms | −25 % |
| Warm start (3 runs) | 89–93 ms | 73–81 ms | −15 % |
| Theme switch → Blade / PLAY / Cinema / Signal | 143 / 88 / 100 / 135 ms | 111 / 80 / 86 / 106 ms | −10…−22 % |
| Memory PSS, Original theme | 82.7 MB | 75.3 / 75.2 MB | −9 % |
| Memory PSS, other themes | 102–130 MB | 99–128 MB | −2…−3 % |
| Janky frames while navigating | Orig 27 % · Blade 41 % · PLAY 14 % · Cinema 60 % · Signal 16 % | Orig 30/30 % · Blade 36/32 % · PLAY 10/10 % · Cinema 75/60 % · Signal 15/19 % | **no clear change** (only 4–41 frames per theme: within noise) |
| Crashes | 0 | 0 | — |
| Idle CPU (app in front, no keys) | 0.0 % | 0.0 % | — |

## TV (system) — what was changed, all reversible with `scripts\8_tv_restore.bat`
| Change | Why |
|---|---|
| Window / transition / animator animation scale 1.0 / 1.0 / 0.6 → 0.5 / 0.5 / 0.5 | menus and app opening feel faster everywhere |
| Disabled (not uninstalled): `tv.anoki.acr.anokiacroptin` | ACR = viewing-tracking service |
| Disabled: `com.google.android.feedback`, `com.android.tv.feedbackconsent` | feedback reporting |
| Disabled: `com.google.android.play.games` | unused |
| Stopped background apps once (they restart normally): cricfytv, file manager, Prime Video, Google TTS; `am kill-all` | free RAM |

RAM right after: MemAvailable 724 → 862 MB, free swap 50 → 413 MB. This is a one-time effect of stopping apps; it will drift back as apps are used.

## Deliberately NOT touched
HDMI/inputs (`com.mediatek.tvinput`), Live TV (`com.mediatek.wwtv.tvcenter`), TV service, audio/Dolby/eARC, remote and Bluetooth pairing, the TV launcher, Assistant/voice (`katniss`), Chromecast (`mediashell`), Google Play + services, YouTube, factory/settings packages, network, updates, DanishAntTube, KarıncaTube, Karlı Ekran. No package was uninstalled.

## Remaining bottlenecks (measured)
1. **Blade**: 6–10 "slow UI thread" frames and 90th percentile 77–93 ms on every blade switch, in both versions. The first visit still builds every row; the tab views are rebuilt on each switch.
2. **All themes**: every janky frame is counted as "slow issue draw commands" (GPU command submission), not the UI thread. Likely candidates: elevation shadows on focused tiles, full-screen photo + gradient layers. Removing shadows would change the look, so this needs your decision.
3. **TV memory**: 1.8 GB RAM with swap almost full before the tuning. Background apps (cricfytv ran 9 min of CPU in the background, Prime Video 100 MB) are the main pressure.

## Needs your decision (not changed)
- `org.merbgbhnisp.ocdewrtlsohjf.qawev.viwywzznreg` — user-installed app with a random-looking package name (version 478.5.612). Find out what it is; if you don't recognise it, uninstall it.
- Disable more: Prime Video (`com.amazon.amazonvideo.livingroom`), retail demo service (`fusion.android.tv.demo`, runs as system), home-screen recommendations (`com.google.android.tvrecommendations`, home rows would disappear), Google TTS (Assistant would stop speaking answers).
