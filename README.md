![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v6.0.0 — Global Windows Shade & iOS Glass 3D)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v6.0.0)
**[⬇️ Direct Download: NextLauncher3D-v6.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v6.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's Fixed & New in v6.0.0
1. **Home Screen App Opening Bug Fixed!**
   - Fixed the overly aggressive swipe-down intercept threshold in `dispatchTouchEvent` that was cancelling icon taps on slight thumb movement (`dp(64)` mid-screen, `dp(26)` from top edge!).
   - Added a **failsafe launch Handler** inside `AppLaunchOverlayView` + **3-tier fallback launcher** (explicit ComponentName → `getLaunchIntentForPackage` → no-options fallback) so **every single app opens 100% reliably**!
2. **Slower, Silky App Closing Animation**
   - Switched closing animation to a smooth graceful `PathInterpolator(0.22, 0.0, 0.25, 1.0)` curve with **~20% longer close duration** (`0.95s` open / `1.15s` close default on `Lush Feel`, plus `Snappy`, `Smooth`, and `Cinematic`) and extended XML close durations (`520–620ms`).
3. **Global Full-Featured Windows 10 Mobile Action Center**
   - **Works OVER ALL APPS** via background `WindowsShadeOverlayService` (`TYPE_APPLICATION_OVERLAY` top-edge pull strip — enable inside **Settings → Windows Shade & Permissions**!).
   - **16 real Metro 4×4 tiles** with 3D press tilt & real **1-click toggles** (`Flashlight`, `Rotation Lock`, `Auto Brightness`, `Quiet Hours/DND`, `Sound/Vibrate/Silent`, `Wi-Fi`, `Bluetooth`, `Camera`, `Airplane`, `Hotspot`, `Location`, `Battery Saver`, `Cast`, `Launcher Settings`).
   - Live **Brightness** & **Volume** sliders, automatic **System Navigation Bar / Status Bar `WindowInsets` awareness**, **Hide System Status Bar on Home** toggle, expandable notification cards (`⌄`), single **`✕` dismiss**, and cascading **`CLEAR ALL ✕`**!
   - *(Honest Android note: On unrooted Android, only the OS can permanently disable the built-in system shade globally. With `Display Over Other Apps`, pulling from the top center edge opens Windows Shade over any app.)*
4. **Redesigned Dock: Pure Clean Dock & Customizable iOS Glass 3D Dock**
   - **`Clean Dock (No Box / No Glass)`**: Pure floating app icons — **zero box, zero border, zero glass, zero orb**.
   - **`iOS Glass 3D Dock`**: Frosted translucent iOS glass capsule with specular top hairline rim, lifting frosted orb lens, AND live **Glass Opacity** & **Corner Roundness** sliders in Settings!
5. **Live Permissions Hub in Settings**
   - Shows real-time `✅ / ⚠` status & 1-tap access for `Display Over Other Apps`, `Notification Access`, `Modify System Settings`, and `Do Not Disturb Access`.

## 🛠️ Build Offline
```bash
./build-apk.sh
```
