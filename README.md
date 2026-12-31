![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v9.0.0 — Pages Studio & Clean Home)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v9.0.0)
**[⬇️ Direct Download: NextLauncher3D-v9.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v9.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's New & Fixed in v9.0.0
1. **Visual Home Page Preview Manager (`PageOverviewOverlayView`)**
   - Open anytime via **tap on Page Indicator dots**, **long-press empty Home → `⊞ Pages`**, or **Settings → `⊞ Manage Home Pages`**.
   - Miniature visual preview cards for every Home Page showing real app icons & widget layout!
   - **1-tap `★ Default`** to choose ANY page as your Default Home Page (startup, Dock `Home` tab & Back button all go straight there!).
   - **1-tap `🗑 Delete`** to delete any page freely (adjusts default page & widget pages automatically!).
   - **1-tap `＋ Add New Page`** to add clean empty pages whenever you want.
2. **Clean 2-Page Default Home Layout (Nothing Permanently Stuck!)**
   - **Page 1 (Default Home 🏠):** **100% Empty clean canvas** — lets your wallpaper shine!
   - **Page 2:** Removable **Orbital Clock HUD widget** + **4 starter apps** (add anything else later via **App Drawer → Add to Home**!).
   - Empty pages now persist across restarts (fixed `AppRepository.loadWorkspaceLayout()` previously dropping empty pages!).
3. **Removable Per-Page Widgets (Including Clock HUD!)**
   - Removed the old hardcoded `if (p == 0) clockWidget` that prevented deleting/removing the Clock!
   - `WidgetEntry` now stores `pageIndex`: widgets live on any page, **long-press ANY widget (including Clock)** to remove it cleanly, and **Orbital Clock HUD** is now available inside the Widget Picker to re-add on any page anytime!
4. **1-Tap Cross-Page App Moves (`AppActionMenuView`)**
   - Long-press any app or folder → tap **`→ P1` / `→ P2` / `→ P3`** to move it straight to any page in 1 tap, plus `◀ Left / Right ▶`, `⇄ Move / Edit Home`, `⚙ App Info / Settings`, `✕ Remove from Home`, and `🗑 Uninstall`.
   - `App Drawer → Add to Home` now adds directly to the **currently viewed page**!

## 🛠️ Build Offline
```bash
./build-apk.sh
```
