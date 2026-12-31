![Next Launcher 3D Banner](docs/banner.jpg)

# Next Launcher 3D (v3.0.0 — Fluid Engine)

<p align="center">
  <img src="docs/icon.png" width="96" alt="Next Launcher 3D Icon" />
</p>

A butter-smooth, GPU hardware-accelerated **3D Android Home Launcher** inspired by **Next Launcher 3D** and modern fluid OS motion — rebuilt from the ground up in **v3.0** to eliminate all lag, broken clicks, and scattered buttons.

## 📥 Download Latest APK (v3.0.0)
**[⬇️ Direct Download: NextLauncher3D-v3.0.apk](https://github.com/pradeepnetam10999-cmyk/NextLauncher3D/raw/main/releases/NextLauncher3D-v3.0.apk)**

(Android 7.0+ / API 24–35 • Signed v2/v3 APK • Zero external dependencies)

## 🚀 What's Fixed & New in v3.0.0
1. **Zero Lag / 60–120 FPS Fluid Engine**
   - Removed all `LAYER_TYPE_SOFTWARE` bottlenecks from workspace icons and page indicators.
   - Replaced translucent `GLSurfaceView` punch-through with a pure GPU hardware-accelerated `LiveSceneView` (zero SurfaceView Z-order glitches or missed taps).
   - Downsampled `RGB_565` wallpapers cached in `PerformanceEngine`'s bounded `LruCache` (50% less RAM, 2× faster blitting).
   - Zero `Paint`/`Shader` allocations inside `onDraw` and throttled 1-second clock tick.
   - Upgraded Folder, Drawer, and Dock animations to RenderThread `ViewPropertyAnimator` (real touch hit-boxes!).
2. **One Clean Dedicated Settings Screen (`SettingsActivity`)**
   - Removed scattered home screen buttons — tap the single **Settings** tab in the floating **Morph Dock** to open the full organized Settings screen.
3. **6 Complete User-Selectable App Open & Close Animations** (+ Live Preview & Speed Control `Fast / Smooth / Cinematic`):
   - **Elastic Spring Zoom** (damped overshoot pop from icon to full screen & back)
   - **Fluid iOS Expand** (silky bottom-up expansion & collapse)
   - **Parallax Card Slide** (horizontal layered card slide)
   - **Morph Orb Burst** (circular radial orb expand & collapse)
   - **3D Cube Flip** (3D perspective fold-open & fold-back)
   - **Glide Fade** (ultra-fast minimal fade/scale)
4. **Liquid Morph Dock**
   - Floating pill dock with animated spring-lifting active orb indicator: `Home • Phone • Apps • Search • Settings`.
5. **Performance & Memory Monitor**
   - Shows real Device RAM & Launcher Heap usage, one-tap Cache Trim, GPU Smooth Boost, Live FX toggle, Tilt Parallax toggle, and Sound FX toggle.
   - *(Technical note: Unrooted Android cannot convert storage into real OS-level 4GB Virtual RAM/swap. Real GPU optimization eliminates lag safely without wasting 4GB of storage.)*
6. **8 Full-HD (1080×1920) 3D Themes • 6 Home Transitions (incl. Parallax Card) • 5 Icon Shapes • 7 Sci-Fi SFX • JSON Layout Persistence**

## 🛠️ Build Offline
```bash
./build-apk.sh
```
Output: `app/build/outputs/apk/debug/app-debug.apk`
