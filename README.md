![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v10.0.0 — Discover & One Shade)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v10.0.0)
**[⬇️ Direct Download: NextLauncher3D-v10.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v10.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's New in v10.0.0
1. **Minus-One (`-1`) Google Discover Page (`DiscoverPageView`)**
   - Swipe left from **Page 1** to open your interactive **-1 Discover** feed!
   - **Google Search bar** + **Voice Search** + **Lens** shortcut + 1-tap **"Open Live Google Discover Feed"** button.
   - Quick Google ecosystem row (`Search`, `YouTube`, `Maps`, `Weather`, `News`, `Translate`).
   - **Live Google News India RSS headlines** (`Top Stories`, `India`, `Tech`, `Sports`, `Business`) with background loading, category cache, and offline fallback.
   - **ON/OFF Toggle** right inside **Settings → Home Pages & Widgets → `Show -1 Google Discover Page`** (defaults to ON; toggling never shifts your Page 1 / Default Home!).
   - Shown as a clean **`G`** dot on the left of the Page Indicator.
2. **Global Windows Shade — Super Shade / One Shade Mode**
   - Upgraded `WindowsShadeOverlayService` to work **anywhere on the device over ANY app** (WhatsApp, YouTube, Instagram, Chrome, Games, Settings, etc.) once **`Display Over Other Apps`** is granted!
   - **Customizable Top Trigger Area:** `Full Width` (default), `Center`, `Left Half`, or `Right Half`.
   - **Trigger Height Sensitivity slider** (`10dp`–`32dp`, default `18dp`) + optional **Subtle Top Edge Line** toggle.
   - Smooth **`VelocityTracker` fling physics**, persistent foreground service with **`Settings`** and **`Pause`** actions, live **`● ACTIVE / ○ NOT RUNNING`** status badge in Settings, instant **`▶ Start / Restart Now`** button, and **auto-restart after phone reboot** (`ShadeBootReceiver`).
   - *(Honest Android note: On unrooted Android, granting `Display Over Other Apps` once lets our shade pull down over every app just like Super Shade / One Shade.)*
3. **All v9.0.0 Features Included**
   - Visual **Page Preview Manager** (`PageOverviewOverlayView`), **Set Default Home Page (`★`)**, delete/add pages, clean 2-page starter layout (Page 1 Empty Default, Page 2 Removable Clock + 4 apps), 1-tap `→ P1 / P2 / P3` moves, and touch-and-hold app action menu.

## 🛠️ Build Offline
```bash
./build-apk.sh
```
