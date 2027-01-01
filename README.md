![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v13.0.0 — Fast Widget Picker & Live Discover Feed)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v13.0.0)
**[⬇️ Direct Download: NextLauncher3D-v13.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v13.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's New & Fixed in v13.0.0
1. **Widget Picker Opens Instantly With Crash-Proof Previews**
   - Fixed the widget picker freezing/failing to open due to synchronous `AppWidgetManager` loading and raw `createPackageContext` + `LayoutInflater.inflate(previewLayout)` on the UI thread.
   - Now opens **immediately** with live built-in previews, a **Search bar**, background-loaded downsampled `previewImage` bitmaps, safe offscreen `RemoteViews` snapshots for Android 12+ `previewLayout`, and styled `cols×rows` grid-wireframe previews when a provider lacks an image.
   - Added `APPWIDGET_UPDATE` intent inside `<queries>` in `AndroidManifest.xml` so Android 11–15 lists all installed widget providers, and sized placed system widgets dynamically from `minHeight`.
2. **Real Live Discover Feed on `-1` Page**
   - Replaced the bare `https://www.google.com/?igu=1` search iframe box with a **native Google Discover-style photo card feed** (Times of India + Google News India RSS fallback across 7 categories with async hero images, publisher badges, relative time, summaries, and Share/Read actions).
   - Updated the Web tab to **`https://news.google.com/?hl=en-IN&gl=IN&ceid=IN:en`** (removed broken deprecated `FORCE_DARK_AUTO`).
   - Added a **1-tap `G` button / Open G App shortcut** for your signed-in official Google App Discover *(Note: Google blocked third-party launchers — including Nova, Lawnchair & Smart Launcher — from embedding the native `WINDOW_OVERLAY` Discover feed as of Dec 2026)*.

## ✨ Previous: v12.0.0
1. **Home Page Move & App Drawer Add-to-Home Bug Fixed**
   - Removed silent `maxSlots` truncation (`8` with widget / `12` without) — all page items now render inside a vertical `ScrollView` so moved or added apps never disappear!
   - Added `rebuildWorkspaceUI(int forceTargetUserPage)` to jump directly to the target page without race conditions, match items by `item.id` instead of object reference, prevent duplicates, and close the App Drawer smoothly on Add-to-Home.
   - Removed the 5-page cap on "Move to Page" chips by wrapping them in a `HorizontalScrollView`.
2. **Live Widget Previews in Widget Picker**
   - Built-in widgets (`Orbital Clock HUD`, `Live RAM & Storage Monitor`, `Quick System Controls`) now show live non-interactive mini previews.
   - Installed Android system/app widgets load real previews via `loadPreviewImage()` → Android 12+ `previewLayout` → fallback `loadIcon()`, plus `cols×rows` grid size labels.
3. **Direct Gallery Opening for Set Wallpaper**
   - Long-press Home → **Wallpaper** now opens the Gallery / Photo Picker directly (no more detour through Settings) and lets you apply to **Home Only** or **Set System Too**.
   - Fixed `ACTION_PICK` intent using `setDataAndType(EXTERNAL_CONTENT_URI, "image/*")` (instead of `setType` clearing the URI) plus atomic temp-file copy before applying.
4. **Rich Notification Previews & Reliable Source Launch**
   - Drop-down Action Center now extracts and displays `bigText` / `InboxStyle` lines, `subText`, rounded `largeIcon` thumbnails, wide `bigPicture` previews, and up to 3 `Notification.Action` buttons when expanded.
   - Fixed tap-to-open-source with Android 14+ `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` opt-in and automatic fallback to `getLaunchIntentForPackage()`.

## ✨ Previous: v11.0.0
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
