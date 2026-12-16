<p align="center">English | <a href="USAGE_AND_EXPORTS_ZH.md">简体中文</a></p>

# Usage, Exports, and Privacy

This guide covers lens profiles, export preservation rules, file limits, fonts, and privacy controls for **Fuyao Photos**.

## Save Defaults and Photographer Credit

- **Default save options**: Open **Settings → Default save options** to store your preferred format, JPEG quality (0–100, default 100), and metadata switches. Each save starts from these defaults; changes made in the save sheet apply to that save only.
- **Save location**:
  - Android 10 and later save exports to `Pictures/FuyaoPhotos`.
  - Android 8 and 9 ask for a destination file (single photo) or folder (batch).
  - Original files are never overwritten. After saving, you can tap **Open** for the last exported image or **Share** for all exported images.
- **Photographer credit**: Set a default name in **Settings**. If a photo already has an EXIF Artist tag, that tag takes priority; you can still apply your saved default to the current photo.

## Lens Profiles

Open **Settings → Lens profiles** to map camera hardware to readable display names.

1. Enter a **product name** for the card display and the **original EXIF model** used for matching.
2. Configure **native equivalent focal lengths**, **native zoom**, and an optional **maximum digital zoom** separately.
3. For **physical focal lengths**, enter the real Camera2 or EXIF value—never the equivalent focal length from the table below. Leave unknown fields blank.
4. Use **camera scanning** to list unconfigured lenses on the current device and link them to profiles.
5. Apply each lens edit, save the profile list, then re-import photos to pick up the updated rules.

Lens matching checks physical focal length first, then configured equivalent focal ranges and digital zoom ranges. If a match is ambiguous, the lens field stays blank.

Example configuration for Xiaomi 17 Ultra:

| Lens | Native equivalent range | Native zoom | Optional digital maximum |
| --- | --- | --- | --- |
| Main | 23–23 mm | 1–1× | 3.1× |
| Ultra-wide | 14–14 mm | 0.6–0.6× | 0.9× |
| Telephoto | 75–100 mm | 3.2–4.3× | Confirmed total maximum if needed |

For cross-client lens profile import/export format details, see [EXCHANGE.md](../shared/formats/EXCHANGE.md).

## Supported Exports and Preservation Rules

| Input | Output | What is preserved |
| --- | --- | --- |
| Standard still photo | JPEG / 8-bit PNG | Original dimensions; selected capture metadata |
| JPEG Ultra HDR (Android 14+) | JPEG | Gainmap and decoded color space |
| Supported JPEG Motion Photo / Microvideo | JPEG | Original encoded video and audio; selected metadata |
| Supported JPEG Ultra HDR Motion Photo (Android 14+) | JPEG | Both Ultra HDR gainmap and motion video/audio |

Key behavior and limits:

- **Re-encoding vs. passthrough**: JPEG base images and HDR gainmaps are re-encoded; embedded Motion Photo video and audio are never transcoded.
- **Video metadata handling**: Location and capture-time toggles apply to both the photo and its embedded video. For supported MP4/MOV tracks, metadata is cleared in place without shifting encoded samples or playback timing, and untouched byte ranges are verified. When all metadata is kept, the video stream is copied byte for byte.
- **Format restrictions**: HDR photos and Motion Photos cannot be exported as PNG. Always import the full original file (use **Import from Files (original)** when needed); media stripped by chat apps or intermediate pickers cannot be recovered.
- **Not supported**: HEIC/AVIF preservation, separate-file Apple Live Photos, undocumented vendor motion formats, animated images, and high-bit-depth PNG export. Unrecognized or damaged media halts export rather than silently dropping data.
- **Input and runtime limits**: Up to 512 MB or 200 MP per photo, subject to available device memory. Export never downscales images to fit memory. Background export and free card dragging are not supported.
- **Preview controls**: Motion playback plays the original embedded video. Toggling HDR preview only changes on-screen display and does not strip the gainmap or alter export settings. Actual HDR display and video playback depend on the device and gallery app.

## Fonts

When local Apple font files are present, the reference card style pairs **SF Compact Rounded Medium** with **SF Mono Medium** for most ASCII digits (an approximation of the keynote reference screenshots, not a confirmed identification of Apple's original fonts). Builds without those local files fall back to Android system fonts.

You can also import a custom `TTF`, `OTF`, or `TTC` font (up to 10 MB) to apply across the entire card.

Font binaries are not checked into this repository. See [android/app/src/main/assets/fonts/README.md](../android/app/src/main/assets/fonts/README.md) for local setup and licensing rules.

## Privacy and Metadata Controls

- **On-device processing**: Image rendering and export happen locally on your device. Optional place lookup sends photo coordinates to the Android system geocoding service and can be turned off in Settings.
- **Minimal permissions**: Camera permission is optional and only used to scan device lenses. The app does not ask for your current device location or broad storage access.
- **Granular EXIF toggles**: Capture parameters, location, and capture time each have their own switch; **location retention is off by default**. Embedded video follows the same toggles, and export stops if metadata removal cannot be verified for a container.
- **Stripped fields**: Serial numbers, MakerNote, arbitrary source XMP, and embedded thumbnails are not copied into exports. Text drawn onto the card itself (such as photographer name and location) remains visible in the pixels of the image.
- **File timestamps**: Turning off capture-time retention removes original photo and video dates from metadata, though the newly written file still gets a filesystem creation timestamp that gallery apps may show as the save time.
