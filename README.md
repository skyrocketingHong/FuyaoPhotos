<p align="center">English | <a href="README_ZH.md">简体中文</a></p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/readme/icon_dark_512.png">
    <source media="(prefers-color-scheme: light)" srcset="assets/readme/icon_light_512.png">
    <img src="assets/readme/icon_light_512.png" width="128" height="128" alt="Fuyao Photos app icon">
  </picture>
</p>

<h1 align="center">Fuyao Photos</h1>

<p align="center">A compact frosted camera-information card overlaid directly onto your photographs.</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&amp;logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4" alt="Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-blue" alt="AGPL-3.0-only"></a>
</p>

Fuyao Photos puts a clean, rounded frosted-glass shooting card directly inside your photo—showing camera model, lens, location, photographer, and exposure settings—without leaving white borders around the image. It exports at original resolution while preserving supported JPEG Ultra HDR gainmaps and Motion Photo video/audio.

## Showcase

### Exported sample

Hong Kong waterfront · Xiaomi 17 Ultra · Leica 75–100 mm telephoto. Click to open the **4080 × 3072** full-resolution export.

<p align="center">
  <a href="assets/readme/sample-hong-kong.jpg"><img src="assets/readme/sample-hong-kong.jpg" width="960" alt="Hong Kong waterfront photo with a rounded information card in the lower-right corner, showing Xiaomi 17 Ultra, Leica 75-100 mm telephoto and capture details"></a>
</p>

### Visual reference (Apple keynote)

These **2560 × 1440** Apple keynote screenshots served as the visual reference for the card layout. Click any image to view full size.

<table>
  <tr>
    <td align="center"><a href="assets/readme/apple-keynote-portrait.png"><img src="assets/readme/apple-keynote-portrait.png" width="300" alt="Apple keynote reference: portrait with a lower-right information card"></a><br>Portrait</td>
    <td align="center"><a href="assets/readme/apple-keynote-night-sky.png"><img src="assets/readme/apple-keynote-night-sky.png" width="300" alt="Apple keynote reference: night sky with a lower-right information card"></a><br>Night sky</td>
    <td align="center"><a href="assets/readme/apple-keynote-stairs.png"><img src="assets/readme/apple-keynote-stairs.png" width="300" alt="Apple keynote reference: staircase scene with a lower-right information card"></a><br>Staircase</td>
  </tr>
</table>

Apple and the credited photographers retain all rights to their respective images. See [media sources and rights](assets/readme/README.md) and the [Apple-related notice](#apple-related-notice).

## Features

- **In-photo frosted card**: Displays device, photographer, location, lens, and exposure metadata inside a rounded translucent overlay.
- **Automatic EXIF & GPS parsing**: Reads EXIF metadata and resolves place names from photo coordinates, with manual editing for every field.
- **Batch editing**: Open up to 50 photos at once, swipe between them, and save the whole batch—each photo keeps its own text and styling.
- **Card styling & custom fonts**: Adjust card size, text size, opacity, blur, corner radius, and margins, or import custom `TTF`/`OTF`/`TTC` fonts (up to 10 MB).
- **Lens profiles & photographer credit**: Save a default photographer name and define per-camera lens names, focal lengths, and zoom ranges (with optional Camera2 hardware scanning).
- **Full-resolution, HDR & Motion Photo export**: Compare against the original, inspect at 100%, play embedded Motion Photo video, toggle HDR preview, and export JPEG (quality 0–100, default 100) or 8-bit PNG at original resolution. Supported JPEG Ultra HDR gainmaps and Motion Photo video/audio are preserved without video transcoding.
- **Granular metadata & privacy controls**: Process everything on device; separately toggle EXIF capture details, location (off by default), and capture time for both photos and embedded videos.

## Quick Start

### Download (Android)

Download the [latest release](https://github.com/skyrocketingHong/FuyaoPhotos/releases/latest) (pick the **universal** APK if you are unsure of your CPU architecture). Requires **Android 8.0+**; HDR display requires **Android 14+** and compatible hardware.

### Basic Usage

1. Open one or more photos from the picker, share directly from your gallery to **Fuyao Photos**, or choose **Import from Files (original)** to preserve HDR and Motion Photo data.
2. Edit metadata fields and card appearance; swipe horizontally in multi-photo sessions.
3. Tap **Save**, verify format, JPEG quality, and metadata switches, then export.

Exports go to `Pictures/FuyaoPhotos` on Android 10+ without touching original files. Detailed guides on lens profiles, supported formats, limits, fonts, and privacy are in [guides/USAGE_AND_EXPORTS.md](guides/USAGE_AND_EXPORTS.md).

## Building from Source

- **Android prerequisites**: JDK 17+, Android SDK Platform 37 (`android-37` / `android-37.0`), Gradle 9.6.1 via Wrapper.
- **Quick Android build**:

```bash
cd android
bash scripts/build-macos.sh
```

This runs motion-token checks, JVM unit tests, Harmony DOM tests, Debug/Release Lint, and builds Debug and Release APKs into `android/app/build/outputs/apk/`.

For ADB installation, signing setup, build variants, APK naming, device tests, and the Apple (`apple/`) SwiftUI build (`bash apple/scripts/build.sh` with Xcode SDK 27), see [guides/BUILD.md](guides/BUILD.md).

## Repository Structure

| Path | Description |
| --- | --- |
| `android/` | Android client (Kotlin, Jetpack Compose, Material 3, Camera2, ExifInterface 1.4.2, AGP 9.2.1, compile/target SDK 37, app ID `ing.fuyaoskyrocket.photoinfo`) |
| `apple/` | Native SwiftUI client for iOS, iPadOS, and macOS 26+ (built with Xcode SDK 27) |
| `shared/` | Shared version config (`Version.xcconfig`), cross-client exchange specs, fixtures, and motion token contracts |
| `assets/` | App icons, SF Symbols / Material Symbols action icons, and README media |
| `guides/` | Detailed usage, export/privacy, and build guides |
| `scripts/` | Cross-platform motion token generator and workspace helper scripts |
| `third_party/` | Vendored third-party notices and attribution |

## Related Documentation

- [Usage, Exports, and Privacy](guides/USAGE_AND_EXPORTS.md) — lens profiles, HDR/Motion Photo rules, limits, fonts, and privacy
- [Build, Signing, and Testing](guides/BUILD.md) — Android/Apple build commands, signing, APK naming, and tests
- [Exchange Formats](shared/formats/EXCHANGE.md) — `.fuyaophotos` package and lens-profile JSON specifications
- [Native Motion, Navigation, and Appearance](shared/motion/IMPLEMENTATION.md) — GPU particle effects, liquid backdrop, and transition contracts
- [Font Setup and Licensing](android/app/src/main/assets/fonts/README.md) — optional local Apple font pairing and license requirements
- [Changelog](CHANGELOG.md) — release history

## License

Original source code is licensed under **AGPL-3.0-only**; see [LICENSE](LICENSE) and [NOTICE](NOTICE). Fonts, screenshots, and sample photographs remain under their own respective licenses.

## Apple-related notice

Fuyao Photos is an independent third-party project and is not developed, sponsored, endorsed by, or affiliated with Apple Inc. Apple, iPhone, and macOS are trademarks of Apple Inc.; all other names and media belong to their respective owners.

Mentions of Apple products, fonts, and visual styles describe design references and local implementation details only. Card dimensions and layout ratios are estimated from reference screenshots, not official Apple specifications or resources.

Apple fonts (such as SF Compact Rounded and SF Mono) remain governed by their own licenses and are not covered by `AGPL-3.0-only`. Their presence on macOS, the local copy script, and Git ignore rules do not grant redistribution rights on Android. Obtain an appropriate license or build with system/openly licensed fonts before distributing APKs. See Apple's [trademark guidelines](https://www.apple.com/legal/intellectual-property/guidelinesfor3rdparties.html), [trademark list](https://www.apple.com/legal/intellectual-property/trademark/appletmlist.html), and [font terms](https://developer.apple.com/fonts/).

## AI-Assisted Development

Generative AI was used to assist with coding during the development of this project.

[![Vibe PR](https://raw.githubusercontent.com/fenxer/llm-things/main/stickers/vibe-pr.svg)](https://github.com/fenxer/llm-things/blob/main/stickers/vibe-pr.svg)
