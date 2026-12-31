![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v8.0.0 — Smooth & Actions)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v8.0.0)
**[⬇️ Direct Download: NextLauncher3D-v8.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v8.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's Fixed & New in v8.0.0
1. **Settings Menu Crash Fixed (Opens Instantly!)**
   - Fixed the Android 11–15 `NullPointerException` caused by calling `window.getInsetsController()` **before** `setContentView()` in `SettingsActivity.onCreate()`.
   - Replaced synchronous decoding of 8 full-res `1080×1920` PNG wallpapers (`~66 MB` on UI thread!) with cached **`RGB_565` `inSampleSize=8` thumbnails** (`~0.3 MB` total!) and eliminated the redundant double render in `onResume()` — Settings now opens instantaneously without lag or OOM crashes!
2. **Removed Top-Right `⚙` Gear Button**
   - Cleaned up the Home Screen top bar per request (only the subtle Windows Shade center pull pill remains). Settings stays easily accessible via the **Dock `Settings` tab**, **long-press empty Home space → `Settings`**, and **Windows Shade tile #16 (`LAUNCHER SET`)**.
3. **New Touch-and-Hold App Action Menu on Home Screen**
   - Long-pressing any app icon (or folder) now pops up a sleek glassmorphic menu anchored neatly near the icon:
     - **`◀ Move Left` / `Move Right ▶`** — instant 1-tap reorder (even moves across pages!)
     - **`⇄ Move / Edit Home`** — enters wobble Edit Mode so you can freely drag & drop icons or merge into folders
     - **`⚙ App Info / Settings`** — opens Android's official App Settings page for that app
     - **`✕ Remove from Home`** — removes shortcut cleanly without uninstalling
     - **`🗑 Uninstall App`** — opens uninstall dialog (for non-system apps)
     - For folders: **`✎ Open / Rename Folder`** & **`✕ Remove Folder`**
4. **System Status Bar Visible by Default**
   - Clock, Wi-Fi, network signal, battery icon + %, and notification icons remain clearly visible with crisp white icons and a subtle top dark scrim.

## 🛠️ Build Offline
```bash
./build-apk.sh
```
