<div align="center">

<img src="app/src/main/res/drawable-nodpi/zxpeq_logo.png" width="140" alt="ZxPEQ Logo" />

# **ZxPEQ** — Retro Audio DSP Console

**1979/80s Vintage Hi-Fi Styled System-Wide Android Equalizer & Mastering Rack**

![Platform](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-FFB03A?style=for-the-badge&logo=android&logoColor=14100D)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20M3-59E88A?style=for-the-badge&logo=kotlin&logoColor=14100D)
![Ads](https://img.shields.io/badge/Ads%20%26%20Trackers-ZERO-5CE0C8?style=for-the-badge)
[![Release](https://img.shields.io/github/v/release/prabir-hansda/ZxPEQ?style=for-the-badge&color=FFB03A)](https://github.com/prabir-hansda/ZxPEQ/releases/latest)

**Created & Developed by [Prabir Hansda](https://github.com/prabir-hansda)**

[Download Latest APK](https://github.com/prabir-hansda/ZxPEQ/releases/latest) · [Report Issue](https://github.com/prabir-hansda/ZxPEQ/issues) · [Support on PayPal](https://paypal.me/PRABIRHANSDA)

</div>

---

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_eq_console.png" width="240" alt="EQ Console" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_rack_peq.png" width="240" alt="Parametric EQ & 3D/BBS Rack" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_rack_mbc_limiter.png" width="240" alt="3-Band MBC & Master Limiter" />
</p>
<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_tapes_presets.png" width="240" alt="Presets & Devices" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_setup_settings.png" width="240" alt="Audio Engine Settings" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6_setup_about.png" width="240" alt="Updates, Backup & About" />
</p>

---

## Features

- **Retro 80s Hi-Fi Hardware UI** — Walnut wood side cheeks, brushed bronze anodized faceplates, brass corner screws, warm tungsten amber & phosphor green CRT scope, custom `ZxPEQ` photorealistic launcher icon & smooth animated splash screen.
- **Real Dual Analog Meters**
  - **Left Meter (`VOLUME`)** — Tracks live Android `STREAM_MUSIC` volume (drag directly to adjust).
  - **Right Meter (`MUSIC VU`)** — Reacts live to actual playing music amplitude via Android's `Visualizer` API with studio soft-knee calibration.
- **5 / 10 / 13 / 21-Band Graphic EQ**
  - Segmented LED ladder bars with smooth **draw-across-to-paint** curve gesture, **pinch-to-zoom**, double-tap reset, floating live drag value balloons, tap-to-fine-adjust numeric dialog on all rotary knobs, vertical zoom, expand/collapse, and Dry/Wet `MIX` ring.
- **Full Mastering Rack (`RACK`)**
  - **4-Band Parametric EQ (LF / LMF / HMF / HF)** with draggable Ultracurve response editor.
  - **3D Surround & Bass Boost System (BBS)** with toggles & rotary strength knobs.
  - **3-Band Multiband Compressor (MBC)** with draggable **XO1 / XO2** crossovers & 8 built-in MBC presets.
  - **Master Limiter** & **Volume / Stereo L/R Balance**.
- **Universal Auto-Detect Cassette Deck**
  - Auto-detects songs from **any** music/video app (Spotify, YouTube Music, Metrolist, YouTube, VLC, Chrome, etc.) with album art, live seek bar, player switcher, and swipe-to-skip gestures.
- **Presets & Device Auto-Profiles (`TAPES`)**
  - 26 built-in presets, custom save/update/rename/delete/reorder, clipboard JSON share/import, full backup & restore.
  - Auto-detects Speaker, Wired, Bluetooth, USB DAC and auto-switches linked presets.
- **Smart Foreground Notification**
  - Shows silently while EQ is **ON** (`Turn Off EQ` quick button). Automatically disappears when EQ is **OFF**.
- **Built-in GitHub In-App Auto-Updater**
  - Automatically checks `prabir-hansda/ZxPEQ` GitHub Releases on launch and shows a retro **Update Available** popup with **one-tap in-app APK download & install** (live MB/`%` progress bar, Cancel/Retry, auto-resume after allowing unknown apps, and Browser fallback). Also available manually under **SETUP → Check for Updates**.

---

## Tech Stack

- **Language:** Kotlin 2.1.20
- **UI:** Jetpack Compose + Material 3 + custom Canvas hardware controls
- **Audio DSP:** Android `DynamicsProcessing`, `BassBoost`, `Virtualizer`, `LoudnessEnhancer`, `Visualizer`
- **Package ID:** `com.zxpeq.app`
- **Min SDK:** Android 10 (API 29) · **Target SDK:** API 35

---

## Download & Install

1. Download the latest signed APK from [**GitHub Releases (`v4.5.0`)**](https://github.com/prabir-hansda/ZxPEQ/releases/latest).
2. Starting from **`v4.4.1`**, updates download and install cleanly **inside ZxPEQ** via the `UPDATE AVAILABLE` popup (with `BROWSER` only shown if a download error occurs).
3. If you previously installed an older debug-signed build (`v3.7.0` / `v3.8.0`), **uninstall it once** before installing. All releases signed with the official `ZxPEQ` RSA-4096 key update seamlessly in-place.
4. For F-Droid / IzzyOnDroid / Obtainium instructions, see [FDROID_SUBMISSION.md](FDROID_SUBMISSION.md).

---

## Build from Source

```bash
git clone https://github.com/prabir-hansda/ZxPEQ.git
cd ZxPEQ
gradle assembleRelease
```

---

## Support the Developer

- **GitHub:** [github.com/prabir-hansda](https://github.com/prabir-hansda)
- **PayPal:** [paypal.me/PRABIRHANSDA](https://paypal.me/PRABIRHANSDA)
