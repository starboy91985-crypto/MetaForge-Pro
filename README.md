# MetaForge Pro

**100% Offline Android Photo Gallery, Metadata (EXIF / XMP / IPTC / C2PA / PNG) Editor & AI-Tag Inspector**  
Built by **STARBOYZIND** · Kotlin · Jetpack Compose · Material 3 · MVVM · Room DB · Android Keystore

> **100% Offline & Private by Design**  
> MetaForge Pro **does NOT request `INTERNET` permission**. Zero cloud uploads, zero analytics, zero telemetry, and zero third-party trackers. Every EXIF edit, AI-tag scan, RGB histogram, reverse-geocode lookup (via system Geocoder), and AES-256-GCM encryption happens strictly on your device.

---

## Download APK
Download the signed, R8-minified **100% Offline Release APK** directly:
- **[MetaForgePro-v1.1.0.apk (Latest)](https://github.com/starboy91985-crypto/MetaForge-Pro/raw/main/releases/MetaForgePro-v1.1.0.apk)** · or browse [GitHub Releases](../../releases/latest)

---

## Core Features

### 1. Google Photos-Style Gallery (Photos & Videos)
- Date-grouped timeline (**Today**, **Yesterday**, **Month Year**) with edge-to-edge mosaic grid and **video duration pills**
- Floating search pill bar + smart filter chips: **All**, **Photos**, **Videos**, **Edited**, **Has GPS**, **Has AI Tags**, **JPG**, **PNG**, **WEBP**, **RAW**, **Heavy Meta**
- Branded animated **Welcome Screen** & **Loading Screen**

### 2. Edit Origin & Tool Provenance Detector
- Automatically identifies **Original Camera Capture** vs **Edited / Re-encoded** vs **AI-Generated / Synthetic**
- Detects exact editing tools & platforms (Adobe Photoshop, Lightroom, CapCut, VN, InShot, KineMaster, Snapseed, PicsArt, DaVinci Resolve, Premiere Pro, FFmpeg/Lavf, HandBrake, WhatsApp/Telegram compression, Midjourney, Stable Diffusion, ComfyUI, Gemini, etc.)
- Displays step-by-step **XMP Edit History (`xmpMM:History`)** timelines

### 3. Deep Photo & Video Metadata Inspector
- **Video & Audio Telemetry**: Duration, Video Codec (`H.264/HEVC/AV1`), FPS, Bitrate, Audio Codec/Channels/Sample Rate, Container Brand (`mp42`/`isom`/`qt`), Rotation, Encoder, and raw ISO BMFF MP4/MOV atoms (`©too`, `©swr`, `©xyz`, `XMP_`, `c2pa`)

### 2. Deep Metadata Inspector & Editor (EXIF, XMP, IPTC, PNG Chunks)
- Built with `androidx.exifinterface` + a custom pure-Kotlin binary parser for **XMP XML packets**, **IPTC IIM (`APP13` / `8BIM`)**, **JUMBF/C2PA boxes (`APP11`)**, and **PNG `tEXt` / `iTXt` / `zTXt` chunks**
- **5 Categorized Inspector Tabs**:
  - **Camera & Exposure**: Make, Model, Lens, Focal Length, Aperture, Shutter Speed, ISO, Flash, White Balance, Metering Mode
  - **Date & Time**: `DateTimeOriginal`, `DateTimeDigitized`, `SubSecTime`, Timezone Offset, plus quick `±1h` / bulk time-shift
  - **GPS & Location**: Latitude, Longitude, Altitude, GPS Timestamp, Reverse Geocoding, Randomize GPS, or Erase GPS
  - **File & Forensics**: Resolution, Megapixels, Aspect Ratio, Color Space, File Size, MIME Type, **SHA-256 hash**, live **RGB Histogram**, and **Dominant Color Palette (HEX)**
  - **Author & Rights**: Artist, Copyright, Software, `UserComment`, `ImageDescription`, Orientation
- **Reusable Presets** (encrypted at rest), **Before vs. After Diff Preview**, **Save as New Copy**, and **Overwrite Original** (Scoped Storage `MediaStore.createWriteRequest`)

### 3. AI-Tag Inspector & Privacy Lab
- Scans for AI generation & provenance markers:
  - XMP / IPTC `DigitalSourceType` (e.g., `trainedAlgorithmicMedia`), `CreatorTool`, `SoftwareAgent`
  - C2PA Content Credentials (`c2pa`, `jumb`)
  - PNG AI generator prompt chunks (`parameters`, `prompt`, `workflow`, `Description`, `Comment`)
- **1-Tap Strip AI & Software Tags Only** (preserves camera EXIF)
- **Nuclear Privacy Scrub** (clean pixel re-encode at selectable 90%–100% quality, removing 100% of EXIF, GPS, XMP, IPTC, C2PA, and embedded thumbnails)

### 4. Batch Studio
- Multi-select photos for bulk Artist & Copyright stamping, bulk Date/Time shifting, and 1-tap bulk privacy scrubbing

### 5. Encrypted Private Vault & Security
- **AES-256-GCM** encryption backed by **Android Keystore** for vault images, thumbnails, presets, edit history, and PBKDF2 PIN hash
- **Biometric + PIN Lock** with intruder-timeout cooldown
- **Strict `FLAG_SECURE`** screenshot blocking inside the Vault and Lock screens (plus optional app-wide toggle)
- **Bilingual UI**: Instant live switching between **English** and **हिन्दी (Hindi)**
- **3 Studio Themes**: AMOLED Pitch Black, Crisp Studio White, and Material You Dynamic Color

---

## Play Protect Safe & Minimal Permissions
- `compileSdk = 35` · `targetSdk = 35` · `minSdk = 26`
- Only standard Scoped Storage & Biometric permissions:
  - `READ_MEDIA_IMAGES` (API 33+) / `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`)
  - `ACCESS_MEDIA_LOCATION`
  - `USE_BIOMETRIC`
- **No** `INTERNET`, **No** `MANAGE_EXTERNAL_STORAGE`, **No** `WRITE_EXTERNAL_STORAGE`, **No** dynamic code loading

---

## Build From Source
```bash
git clone https://github.com/starboy91985-crypto/MetaForge-Pro.git
cd MetaForge-Pro
./gradlew assembleDebug
```
For a signed release build, provide your own `.jks` keystore in `app/metaforge-release.jks` (or via `METAFORGE_STORE_PASS`, `METAFORGE_KEY_ALIAS`, `METAFORGE_KEY_PASS` environment variables) and run:
```bash
./gradlew assembleRelease
```
