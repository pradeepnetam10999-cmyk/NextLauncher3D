![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v4.0.0 — True 3D Fluid)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

## 📥 Download Latest APK (v4.0.0)
**[⬇️ Direct Download: NextLauncher3D-v4.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v4.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## ✨ What's Fixed & New in v4.0.0
1. **True Perspective 3D Page Transitions (Fixed!)**
   - Fixed the camera distance math bug that made v3.0 transitions look nearly flat on high-DPI phones (`w * 2.6f` true perspective instead of `w * density * 5.2f`).
   - **7 unmistakable 3D transitions** (`Parallax Card`, `3D Cube`, `3D Carousel`, `3D Cylinder`, `Depth Flip`, `Sphere Arc`, `Classic Flat`) with hardware layers during active drag and a **Live 3D Preview Stage** right inside Settings!
   - Always maintains at least 2 swipeable pages so 3D swiping works out of the box.
2. **Lush 1.0s Exact-Origin Animations Everywhere**
   - **App Opening & Closing**: Morphs corner radius & glowing aura straight out of the exact tapped icon `(x, y)` to full screen (default **`Lush 1s (1.0s)`**, configurable `0.4s / 0.65s / 1.0s / 1.3s`) and smoothly reverses all the way back into that exact icon when returning!
   - **Folders, App Drawer, Search, Widget Picker & Settings**: All expand from their exact origin button/icon and collapse back smoothly.
3. **Real Android Widgets (`AppWidgetHost`) + Built-in Widgets**
   - Long-press empty space on Home → **`＋ Widgets`** (or **Settings → Add Widget**).
   - Supports **ALL installed phone/third-party Android widgets** plus built-in **Live RAM Monitor** & **Quick System Controls** widgets! Long-press any widget to remove.
4. **Custom Home Screen Wallpaper Support**
   - **Pick any photo from Gallery** (`ACTION_OPEN_DOCUMENT`, zero storage permission needed!)
   - **Use Phone System / Live Wallpaper** (transparent pass-through)
   - **Set any of the 8 Built-in HD 3D Themes** (or apply it as the real Android System Wallpaper!).
5. **Original Icon Mode (Default)**
   - Crisp untouched native app icons with zero borders/cropping by default — plus 4 optional 3D frame shapes (`Cyber Squircle`, `Orb Circle`, `Hexagon 3D`, `Diamond Frame`).

## 🛠️ Build Offline
```bash
./build-apk.sh
```
