<p align="center">
  <img src="app_icon.png" width="180" alt="My Collage icon">
</p>

# My Collage

**A native Android collage app with no ads, no watermark and no internet permission.**

My Collage is a fork of [PicCollage for Android](https://github.com/tailgunnerx/PicCollage-Android) by tailgunnerx, based on version 1.4 and modified by polarpolar914 since December 2026. Most of the app is the original author's work. This fork is independent: it is not made or endorsed by tailgunnerx, and it is not related to the PicCollage app by Cardinal Blue Software, Inc.

## ✨ Features

- **📥 Add Many Photos at Once** *(new in this fork)*: Pick up to 25 photos and get a layout that fits them.
- **🧩 Auto Layout** *(new in this fork)*: Rows that fit any number of photos with little or no cropping.
- **✂️ Free Layout** *(new in this fork)*: Hold any line between cells to move it, or split a cell with a new vertical or horizontal line.
- **🎨 50 Dynamic Gradient Borders:** A massive library of Neon, Cyberpunk, Holographic, Luxury Metallics, Pastels, Botanicals, and Conical Sweep gradients.
- **🎨 24 Procedural Themed Borders:** Vector-drawn skulls & crossbones, gothic cobwebs, ghosts, Beach Vibes waves, Tropical palms, Camping pines & tents, Baby Blue & Baby Pink clouds, Pet Paws, Celestial planets, Checkerboard, and seasonal classics.
- **📐 11 Pro Layouts + Custom Grid Builder:** Includes `3×3` grid plus a custom builder where you choose rows & columns and drag the divider lines.
- **📲 Flexible Aspect Ratios & Fit Mode:** Auto-match the canvas ratio to your loaded photos, or pick Square (`1:1`), Portrait (`4:5`, `3:4`, `2:3`), Story (`9:16`), Landscape (`5:4`, `4:3`, `3:2`), Wide (`16:9`), or any Custom `W:H` ratio—with **Fill** (crop) or **Fit** (full uncropped image) globally or per cell.
- **🖼️ Slot-Based Photo Management:** Pinch-to-zoom, pan, rotate 90°, or remove individual photos directly in the live preview.
- **🎀 Titles, Banners & Stickers:** Add header titles above your collage with 8 3D banner styles (3D Pill, 3D Ribbon, 3D Block, 3D Glass, 3D Ticket, 3D Neon, 3D Bar, 3D Text), 4 fonts, 3 sizes, custom solid & custom/preset gradient fills, plus offline vector stickers and emojis (drag, pinch or corner-handle resize & rotate)—session-only for full privacy.
- **🌈 Advanced Color, Spacing & Corner Control:** Full-spectrum HSV color picker, independent outer border + horizontal/vertical inner spacing sliders (with link/split toggle), and photo corner radius slider (`0` = square corners).
- **💾 Multi-Resolution Export:** Standard (`1080p`), High (`1440p`), and Ultra (`2160p`) crisp JPEG output saved directly to your Gallery.

## 📱 Specifications
- **Package ID:** `io.github.polarpolar914.mycollage`
- **License:** [Apache License 2.0](LICENSE), see also [NOTICE](NOTICE)
- **OS:** Android 7.0+ (API 24+)
- **Device Type:** Optimized for Android Phones (Portrait Mode)

## 🔒 Privacy & Transparency
- **Zero Tracking:** No Firebase, no analytics, no crashlytics.
- **No Internet Required:** The app works 100% offline. No internet permission is requested.
- **No Photo Library Permission** *(new in this fork)*: The system photo picker shares only the photos you choose.
- **No Ads:** Pure, uninterrupted creative experience.

## 🛠️ Tech Stack
- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)
- **Rendering:** Custom `CollageRenderer` using Android `Canvas` and `Shader` APIs.

## 🚀 Getting Started

1. **Clone the Repo:** `git clone https://github.com/polarpolar914/PicCollage-Android.git`
2. **Open in Android Studio:** Select the root project folder.
3. **Build & Run:** Deploy to your physical device or emulator.

---
*Created with focus on Rich Aesthetics and High Performance.*
