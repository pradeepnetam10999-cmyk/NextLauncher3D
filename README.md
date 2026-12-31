![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v7.0.0 — Crystal Status & Bulletproof Touch)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v7.0.0)
**[⬇️ Direct Download: NextLauncher3D-v7.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v7.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's Fixed in v7.0.0
1. **System Status Bar Restored by Default!**
   - Fixed the bug where `Hide System Status Bar` defaulted to `true` (hiding clock, Wi-Fi, 5G/signal, battery icon + %, and notification icons!).
   - Switched to a fresh `hide_system_status_bar_v7` key defaulting to **`false`**, added proper Android 11–15 **`WindowInsetsController`** support with **crisp bright white icons**, and added a subtle dark top gradient scrim so clock, network, and battery percentage stay clearly readable on ANY wallpaper!
   - Made the optional Global Shade top edge strip thin (`10dp`) and completely **transparent** so nothing ever covers the status bar.
2. **Home Screen App Clicks Fixed Definitively!**
   - **Stopped global mid-screen `dispatchTouchEvent` interception**: Windows Shade pull-down now ONLY triggers when starting at the very top strip (`liveTopInset + 40dp`), so taps on app icons, widgets, and dock buttons are **never canceled**!
   - **Replaced sticky `isLaunchingApp` boolean lock** with a clean `260ms` double-tap debounce (`lastLaunchTapMs`) so icons can never become permanently unresponsive.
   - **Snappier, safer launch overlay**: Triggers launch at `42%` (max `420ms` failsafe), includes a 3-tier launch fallback, and auto-hides cleanly if the OS keeps Home visible.
   - **Live `WindowInsets` instead of `FLAG_LAYOUT_NO_LIMITS`**: The Dock (`Home`, `Phone`, `Apps`, `Search`, `Settings`) now ALWAYS sits cleanly above the 3-button or gesture navigation bar on every Android 13–15 device.
   - **Android 14/15 (`targetSdk 35`) hardened lifecycle**: Safe `RECEIVER_NOT_EXPORTED` receiver registration, wrapped sensor/widget/settings calls, and empty-app-list auto-reload in `onResume()`.
   - Slightly more tap-forgiving swipe threshold inside `WorkspacePagerView`.
3. **Launcher Settings Always Visible & Accessible (3 Ways!)**
   - Added a crisp, subtle **`⚙` Settings button** in the top-right corner of the Home Screen.
   - Plus **`⚙ Settings`** inside the Dock (safely above the navigation bar).
   - Plus **long-press empty space** on the Home Screen → `⚙ Settings`.

## 📋 Previous Features Retained
- Complete origin-based App Opening & slower silky Closing Animations (`6` styles, `4` speed presets)
- `7` true perspective 3D Home Screen page transitions with live preview
- Real Android `AppWidgetHost` + built-in HUD Clock, RAM Monitor & Quick Controls
- Custom Gallery / System Wallpaper + `8` HD 3D themes
- Original Icons (default) + `4` optional 3D icon shapes
- `Clean Dock` (borderless) & customizable `iOS Glass 3D Dock` (opacity + roundness sliders, long-press any slot to swap)
- Full-featured Windows 10 Mobile Action Center (`16` tiles, Brightness/Volume sliders, live grouped notifications, Clear All cascade)

## 🛠️ Build Offline
```bash
./build-apk.sh
```
