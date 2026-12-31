![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v2.0 — Re-Engineered)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

A fully re-engineered, flagship **3D Android Home Launcher** inspired by the classic **Next Launcher 3D** architecture — combining faithful Java ports of all 8 core Smali animations with a modern **OpenGL ES 2.0 3D engine**, **8 Full-HD 3D themes**, **synthesized sci-fi UI sound effects**, **live battery HUD**, **gesture controls**, and **persistent JSON layouts**.

## 📥 Download APK
**[⬇️ Direct Download: NextLauncher3D-v2.0.apk (17.7 MB)](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v2.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 Debug APK • Zero external dependencies)

## ✨ What's New in v2.0
- **8 Full-HD (1080×1920) 3D Wallpaper & Accent Themes**: `Cyber Nebula`, `Quantum Aurora`, `Solar Gold 3D`, `Crimson Matrix`, `Deep Void Glass`, `Emerald Cyber`, `Violet Hyperloop`, `Arctic Cyber` — switching a theme live-recolors the entire launcher, OpenGL 3D rings, clock HUD, icons, dock, folders & app drawer!
- **Transparent OpenGL ES 2.0 3D Engine (`GLBackdropView`)**: 4 live scenes (`Orbital Grid`, `Warp Starfield`, `Matrix Wave`, `Minimal Clear`) rendered seamlessly over HD parallax wallpapers.
- **Dual Parallax Depth**: Smooth camera tilt from both **page swiping** and **accelerometer/gyroscope tilt**.
- **Touch Ripple Shockwaves**: Glowing energy rings burst outward on every screen tap.
- **6 Real 3D Page Transitions**: `3D Cube`, `3D Carousel`, `3D Cylinder`, `Card Stack`, `Depth Flip`, `Classic Flat`.
- **5 3D Icon Frame Shapes**: `Cyber Squircle`, `Orb Circle`, `Hexagon 3D`, `Diamond Frame`, `Clean Original`.
- **Live Battery HUD Clock + Quick Control Bar**: Animated seconds arc, real device battery % ring & charging indicator, plus one-tap **Search**, **Flashlight Torch**, **Wi-Fi Panel**, **Sound FX toggle**, and **Theme Studio**.
- **Sci-Fi Sound FX Engine (`SoundPool`)**: 7 custom synthesized `.wav` sound effects (`tap`, `pickup`, `drop`, `jelly`, `drawer`, `delete`, `swipe`).
- **Smart Gestures**:
  - `Swipe Up` → Open categorized App Drawer
  - `Swipe Down` → Open App Search
  - `Double-Tap` → Trigger Jelly Shake Wave + GL Energy Pulse
  - `Long-Press` empty space → Open 4-tab 3D Command Center
- **Full JSON Layout Persistence**: Drag-to-reorder, drag-to-create folders, inline folder renaming, and uninstall/remove drop zone are all saved across restarts.

## 🔁 Re-Engineered Smali → Java Mapping

| Original Smali Class | Ported Java Class | Behavior |
|---|---|---|
| `MainActivity.smali` | `MainActivity.java` | `ACTION_MAIN` + `CATEGORY_HOME` trampoline with fallback explicit launch |
| `ClickGLModeIconViewAnim` | `animations/ClickIconAnim.java` | Two-phase `remapTime(0, 0.5)` / `(0.5, 1.0)` squash/stretch + alpha fade |
| `DelGLViewAnim` | `animations/DeleteIconAnim.java` | Independent X/Y scale curves + `sy <= 0.55f` latched linear fade |
| `LongClickIconAnim` | `animations/LongClickIconAnim.java` | `1.21x` overshoot pickup (`288ms`) + `0.8264 → 1.0` damped release (`500ms`) |
| `d.smali` (`LongClickIconBackAnimCreator`) | `animations/LongClickBackAnimCreator.java` | `550ms` `BounceInterpolator` + damped move-back `AnimationSet` |
| `QuickInOutGLAnimation` & `e.smali` | `animations/QuickInOutAnimation.java` | Scale `0↔1` / `1↔0.2` + alpha fade for Folder, Drawer & Command Center |
| `ShakeAnim` | `animations/ShakeAnim.java` | Two-phase `sin(2πt)` rotation wobble (`15° ↔ -12°`) & looping Edit Mode wobble |
| `TranslateValueAnimation` | `animations/TranslateValueAnimation.java` | Interruptible retargeting translate animation preserving offset |
| `b.smali` & `c.smali` (`JellyShakeAnimaiton`) | `animations/JellyShakeAnimation.java` | 1×1 4-corner mesh deformation (`Canvas.drawBitmapMesh`), `700ms` damped rebound |

## 🛠️ Build Offline
Zero external Maven dependencies — pure Android SDK + OpenGL ES 2.0:
```bash
./build-apk.sh
```
Or open the folder directly in **Android Studio** (Gradle project included).

## 📄 Output
`app/build/outputs/apk/debug/app-debug.apk`
