# Development log
- 2026-12-08 — Inspection: cloud workspace has Java 21 + Gradle 8.14.3, no Android SDK/Google Maven access; Windows PC not linked → code written here, build/test moved to PC scripts.
- 2026-12-08 — Architecture: single Activity + theme engine (HomeTheme interface, runtime swap, prefs), ControlCenterActivity, TvSystem (public APIs only), IconCache (LRU 10 MB), Perf (on-device measurement).
- 2026-12-08 — PLAY theme geometry measured from the user's reference (docs/BEHANCE_REFERENCE_SHEET.md).
- 2026-12-08 — Blade theme from the user's 2005-era reference: blade stack + left/right switching, original artwork only.
- 2026-12-08 — javac syntax pass OK. Next: build on PC, install, run test script, compare screenshots, fix deviations.

## 2026-12-08 v2.1
Performance pass (no feature/visual change): no window bg overdraw, reusable focus drawables, Blade apps rows cached + layered swing, Cinema layered fades, banner-or-icon single job + no-banner cache, one getInstalledPackages call, memory sampling and Signal readouts off the UI thread. Measured: cold start -26%, warm -15%, theme switch -10..22%. TV tuning (reversible): animations 0.5x, ACR/feedback/Play Games disabled. See REPORT_v2.1.md.
