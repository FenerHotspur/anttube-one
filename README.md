<div align="center">

<img src="docs/hero.jpg" alt="ANTTUBE ONE – Android TV launcher" width="100%">

# ANTTUBE ONE

**A fast, lightweight Android TV launcher with six themes, an App Switcher and a Control Center.**<br>
Pure Java on Android Views: no AndroidX, no Compose, no third-party libraries. The APK is about 200 KB.

[![Download APK](https://img.shields.io/badge/Download-APK%20v2.4-E8B04A?style=for-the-badge&logo=android&logoColor=white)](downloads/AntTubeOne-2.4.apk?raw=1)
&nbsp;
![Android TV](https://img.shields.io/badge/Android%20TV-7%20→%2014-3DDC84?style=for-the-badge&logo=androidtv&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-5A6E96?style=for-the-badge)

**English** · Measured on a real 1.8 GB Thomson Android TV (Android 14, 32-bit ARM)

</div>

---

## ✨ Highlights

| | |
|---|---|
| 🎨 **6 themes, one tap apart** | Original · Blade · PLAY · Cinema · Signal · Glass. Switching takes about 0.1 s, with no restart. |
| 🔀 **App Switcher** | A tvOS-style card carousel. **◀ ▶** to browse, **OK** to jump back, **▲** to swipe a card away, **Close All**. |
| 🧊 **Glass theme** | A frosted shelf of six favourites, a featured top shelf, drawn scenes (aurora, night desert, dusk ocean) and a tint that follows the app's colour. |
| 🎛️ **Control Center** | HDMI sources, volume, HDR and display info, network, memory and storage. Every control shows whether it is *really* direct. |
| ⚡ **Built for weak TVs** | Cold start in about 0.34 s. No services, no polling, no continuous animation. |
| 🧾 **Honest by design** | It never fakes a state. If Android doesn't allow something, the UI says so. |

---

## 🖼️ Themes

<table>
<tr>
<td width="50%"><img src="docs/screenshots/glass.jpg" alt="Glass theme"><br><b>Glass</b> · frosted shelf, uniform tvOS-style tiles, featured top shelf</td>
<td width="50%"><img src="docs/screenshots/original.jpg" alt="Original theme"><br><b>ANTTUBE Original</b> · charcoal, brass accent, editorial rows</td>
</tr>
<tr>
<td><img src="docs/screenshots/play.jpg" alt="PLAY theme"><br><b>PLAY</b> · cinematic backdrop, circular app row</td>
<td><img src="docs/screenshots/cinema.jpg" alt="Cinema theme"><br><b>Cinema</b> · a private screening room, artwork that follows focus</td>
</tr>
<tr>
<td><img src="docs/screenshots/blade.jpg" alt="Blade theme"><br><b>Blade</b> · homage to 2005-era blade navigation (◀ ▶ slides blades)</td>
<td><img src="docs/screenshots/signal.jpg" alt="Signal theme"><br><b>Signal</b> · chamfered panels and live device readouts</td>
</tr>
</table>

<details>
<summary><b>More screenshots</b>: app drawer, theme picker, Control Center</summary>
<br>
<img src="docs/screenshots/glass-drawer.jpg" alt="Glass app drawer" width="49%"> <img src="docs/screenshots/theme-picker.jpg" alt="Theme picker" width="49%">
<img src="docs/screenshots/control-center.jpg" alt="Control Center" width="49%">
</details>

All screenshots were captured from a real TV over ADB. The app icons are the installed apps' own icons.

---

## 🔀 App Switcher

<img src="docs/screenshots/app-switcher.jpg" alt="App Switcher" width="100%">

| Remote | Action |
|---|---|
| **Hold MENU** (inside ANTTUBE ONE) | Open the App Switcher. A short press still opens the theme picker. |
| **◀ ▶** | Move between cards; the focused card grows. |
| **OK** | Return to that app (Android resumes its existing task). |
| **▲** | Swipe the card up and off the list. |
| **Hold OK** | Open Android's *App info* page, where **Force stop** really closes the app. |
| **▼ → Close All** | Clear every card. |
| **BACK** | Exit. |

You can also open it from anywhere through the **"AntTube Switcher"** entry in the TV's app list, or map that entry to a remote button with a button-mapper app.

> **Why ▲ doesn't kill the app:** since Android 14, no launcher can terminate another app's process (`killBackgroundProcesses()` only affects the caller's own app). ANTTUBE ONE therefore removes the card and *tells you so*. Real termination is one **hold-OK** away, through Android's own Force stop.

---

## ⚡ Performance

All numbers were measured on the TV with `scripts/4_benchmark.bat` (same keys, same order, same pauses for every version):

| | v2.0 | **v2.4** |
|---|---|---|
| Cold start (`am start -W`, median of 5) | 464 ms | **≈ 345 ms** |
| Warm start | 89–93 ms | **74–84 ms** |
| Theme switch | 88–143 ms | **80–119 ms** |
| App Switcher open | n/a | **82–145 ms** |
| Memory (PSS, Original theme) | 82.7 MB | **≈ 75 MB** |
| Crashes / idle CPU | 0 / 0 % | 0 / 0 % |

What made the difference:
- Opaque layers are flattened into one bitmap, so the screen isn't drawn twice per frame.
- Focus states reuse drawables instead of allocating new ones on every key press.
- Fades are rendered once into a GPU layer instead of an offscreen pass per frame.
- Banner and icon load as a single job, with a cache that remembers which apps have no banner.
- Binder calls run off the UI thread, and app discovery uses one package query instead of one per app.

Full reports: [`docs/REPORT_v2.1.md`](docs/REPORT_v2.1.md) · [`docs/REPORT_v2.4.md`](docs/REPORT_v2.4.md)

---

## 📥 Install

**Easiest:** download [**`downloads/AntTubeOne-2.4.apk`**](downloads/AntTubeOne-2.4.apk?raw=1) and sideload it (for example with *Downloader* or *Send Files to TV*).

<sub>SHA-256: `71743685ee61d87ad36d54fa9a4a6368391673dbda22554dc0751776bd8d209c`</sub>

**With ADB:**
```bash
adb connect <TV-IP>:5555
adb install -r AntTubeOne-2.4.apk
```

ANTTUBE ONE installs as a **normal app**. It does not replace your TV's home screen. You can make it the default home later; see [`docs/ROLLBACK.md`](docs/ROLLBACK.md) for how to do that and undo it safely.

<details>
<summary><b>Optional: Usage access for the App Switcher</b></summary>

```bash
adb shell appops set dk.anttube.one GET_USAGE_STATS allow
```
With this, the switcher can also list apps opened outside ANTTUBE ONE, **if your TV's usage log records app switches**. (Some firmwares don't; the switcher then shows apps opened from ANTTUBE ONE and says so on screen.)
</details>

## 🛠️ Build

```bash
git clone https://github.com/FenerHotspur/anttube-one.git
cd anttube-one
./gradlew assembleRelease        # Windows: gradlew.bat assembleRelease
```
Requirements: JDK 17 and an Android SDK with platform 34. On Windows, `scripts/1_build.bat` finds the SDK bundled with Unity automatically; edit `scripts/_env.bat` to use your own.

<details>
<summary><b>Windows helper scripts</b></summary>

| Script | What it does |
|---|---|
| `1_build.bat` | Release build → `release/AntTubeOne-x.y.apk` |
| `2_install_and_test.bat` | Installs, screenshots every theme, measures start-up, frames and memory |
| `4_benchmark.bat <apk> <label>` | Comparable A/B benchmark of any build |
| `10_test_app_switcher.bat` | End-to-end App Switcher test on the TV |
| `6_tv_audit.bat` | **Read-only** TV audit (packages, RAM, CPU) |
| `7_tv_optimize.bat` / `8_tv_restore.bat` | Reversible TV tuning and its exact undo |
| `3_rollback.bat` | Removes ANTTUBE ONE only |

Set your TV's IP address in `scripts/_env.bat` first.
</details>

---

## 🧭 Architecture

```mermaid
flowchart LR
    A[MainActivity] -->|Host interface| T{{HomeTheme}}
    T --> O[Original] & B[Blade] & P[PLAY] & C[Cinema] & S[Signal] & G[Glass]
    A --> R[AppRepo<br/>PackageManager query]
    A --> I[IconCache<br/>1 thread · 10 MB LRU]
    A --> CC[ControlCenterActivity]
    A -->|hold MENU| SW[AppSwitcherActivity]
    G & SW --> AT[AppleTile<br/>uniform tiles]
    A --> TV[TvSystem<br/>public APIs only]
```

- **One activity, swappable themes:** each theme is a plain `HomeTheme` that builds its own View tree.
- **Public APIs only:** no root, no private APIs, no access to other apps' data.

---

## 🤝 Integrations

ANTTUBE ONE finds these apps by package or label and opens them through their normal launcher entry. Nothing is modified:
- Plex
- DanishAntTube
- KarıncaTube
- Karlı Ekran (Static TV)
- the TV's own Live TV

## ⚠️ Known limitations

- **Closing apps:** Android 14 doesn't let a launcher terminate other apps. Use **hold OK → Force stop**.
- **App Switcher previews:** cards show icons, not live snapshots, because Android gives launchers no access to other apps' screens.
- **HDMI switching:** handled by the TV's own input app through Android's official TV input intent. It works when the TV publishes its inputs to `TvInputManager`.
- **TV restart and audio routing:** not available to normal apps, so they are shown as unavailable instead of faked.

---

<div align="center">

Made by **SefBlood** · [MIT License](LICENSE)

<sub>Brand names and app icons shown in screenshots belong to their owners. Blade and Glass are original homages; no third-party logos, fonts or artwork are bundled.</sub>

</div>
