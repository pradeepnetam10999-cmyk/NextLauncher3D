![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v11.0.0 — Dual Mode & Live Discover)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v11.0.0)
**[⬇️ Direct Download: NextLauncher3D-v11.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v11.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's New & Fixed in v11.0.0
1. **2 Home Screen Modes (`Settings → Home Pages & Widgets → Home Screen Mode`)**
   - **Mode 1 — With App Drawer (Default):** Upgraded `AppDrawerView` featuring a **persisted Recent Apps strip** + **custom Application Groups inside the Drawer** (`＋ Group`, multi-select apps, expand/collapse, delete, and long-press actions dialog!).
   - **Mode 2 — No App Drawer (Smart Grouped Home):** Automatically organizes ALL installed apps into clean category folders (`Google`, `Social & Chat`, `Media & Fun`, `Shopping & Pay`, `Tools & Work`, `System`) on Page 2+ while keeping Page 1 as a clean empty Default Home! Dock center button smartly switches to `⊞ Pages`.
2. **Live Google Discover Feed (`-1` Page)**
   - Replaced static RSS-only feed with an embedded hardware-accelerated **`WebView`** loading Google's live mobile Discover/Search feed (`https://www.google.com/?igu=1`) with cookies, JS, Back/Reload/Open-Google-App buttons, plus a 1-tap switcher between **`🌐 Live Google`** and **`⚡ Fast Feed`** (RSS).
   - *(Honest Android note: Google's closed-source native `LauncherClient` AIDL overlay requires Google's proprietary client library/signature; embedded WebView loads Google's live mobile feed directly without third-party dependencies.)*
3. **Uninstalled / Deleted Ghost Icons Bug Fixed!**
   - Added a live **`packageChangeReceiver`** (`ACTION_PACKAGE_REMOVED`, `ACTION_PACKAGE_FULLY_REMOVED`, `ACTION_PACKAGE_ADDED`, `ACTION_PACKAGE_REPLACED` with `RECEIVER_EXPORTED` on Android 13+) plus automatic **`syncInstalledAppsLive()`** on `onResume()`.
   - Immediately removes uninstalled apps from Home pages, folders (unpacking single-item / dropping empty folders), custom dock slots, Recent Apps, Drawer Groups, and icon cache!
4. **Pull Down Shade Directly From the Signal / Battery Status Bar Area**
   - Updated `WindowsShadeOverlayService` with **`FLAG_LAYOUT_NO_LIMITS`**, **`LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`** (API 30+) / **`SHORT_EDGES`** (API 28–29), full status-bar height coverage (`34dp` default, `16dp–52dp` slider), and ultra-responsive `10dp` drag threshold (plus expanded `statusBarHeight + 52dp` top pull zone inside `LauncherActivity`!).

## 🛠️ Build Offline
```bash
./build-apk.sh
```
