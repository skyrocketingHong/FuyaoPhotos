<p align="center">English | <a href="EXCHANGE_ZH.md">简体中文</a></p>

# Fuyao Photos Exchange Formats

Both the Apple and Android clients share these version 1 exchange formats. Readers must reject unsupported versions and never silently drop resources.

## Photo Package (`.fuyaophotos`)

- **Extension**: `.fuyaophotos`
- **MIME type**: `application/vnd.fuyaophotos`
- **Apple UTI**: `ing.fuyaoskyrocket.photos.package` (conforms to `public.data`)

### Binary Layout

The file stores four segments back-to-back with no padding or trailing bytes:

1. **16-byte magic header**: ASCII `FUYAOPHOTOS` followed by `00 01 0D 0A 1A`.
2. **4-byte length**: unsigned big-endian integer giving the JSON manifest byte length (`1` to `32,768`).
3. **Manifest**: UTF-8 JSON object.
4. **Payloads**: raw photo bytes immediately followed by raw MOV bytes.

### Manifest Fields and Safety Rules

- `format`: `"fuyaophotos.live-photo"`
- `version`: `1`
- `assetIdentifier`: canonical UUID string
- `stillImageTimeUs`: nonnegative microsecond timestamp (`0` to `60,000,000`)
- `photo` and `movie`: resource objects, each containing:
  - `fileExtension`: `jpg` or `heic` for `photo`; `mov` for `movie`
  - `bytes`: exact byte length (maximum 512 MiB per resource)
  - `sha256`: 64-character lowercase hex digest (checks transfer integrity, not authenticity)

A package always holds exactly two uncompressed resources with no paths, directories, symlinks, executable payloads, or arbitrary filenames. Readers create their own temporary directory and filenames, verify lengths before writing, hash streams while reading, and remove partial files on failure.

### Apple Live Photo Pairing Requirements

- The photo must include Apple MakerNote tag 17.
- The MOV must carry the same `com.apple.quicktime.content.identifier` (UTF-8 with no trailing NUL) and a valid timed `com.apple.quicktime.still-image-time` track.
- The `mebx` key table uses indexed key boxes, not the count-prefixed global `mdta` key table.
- Apple clients validate the pair before saving photo + paired video into Photos; native photographic-style images also require matching video style data.

## Lens Configuration (`.json`)

Each file is a compact, single-line UTF-8 JSON document describing one EXIF camera model (up to 128 KiB and 64 lenses). See [lenses-v1.json](../fixtures/lenses-v1.json).

### Root Fields

- `format`: `"fuyaophotos.lenses"`
- `version`: `1`
- `device`: display product name
- `exifModel`: raw EXIF model string used for matching
- `lenses`: array of lens objects
- `hardwareModel` *(optional)*: model-level identifier (up to 512 characters); never a serial number or per-device ID

### Lens Fields

- **Required**: `name`, `facing` (`unspecified`, `back`, `front`, `external`), `equivalentMin`, `equivalentMax`.
- **Optional numeric pairs / caps**: `physicalMin` & `physicalMax`, `zoomMin` & `zoomMax`, and `digitalZoomMax` (kept separate from optical zoom). Numbers must be finite and satisfy both clients' `LensProfile` rules; missing values stay absent and are never guessed on import.
- `stylePrefix` *(optional)*: string up to 64 characters without control characters. When a lens matches uniquely, this prefix is prepended to a nonempty photographic style name on the card (skipped if already present; never creates a style out of thin air or edits source metadata).
- `originalMegapixels` *(optional)*: finite JSON number in MP (`> 0` and `<= 1000`, or `null`/omitted when unknown; numeric strings and booleans are rejected). Records the official spec-sheet pixel count for that lens. After a unique lens match, the editor can fill `IMAGE SIZE` from this value. The app-wide **Use lens pixel count by default** setting (off by default) governs initial card values and field reset; when off or unavailable, the card computes actual `width × height / 1,000,000`. Toggling the setting does not overwrite existing card text and never alters image dimensions or source metadata. See [lenses-v1-with-pixels.json](../fixtures/lenses-v1-with-pixels.json).
- `id` *(optional)*: source hardware lens ID string (up to 256 characters). See [lenses-v1-with-ids.json](../fixtures/lenses-v1-with-ids.json).

### Import and Binding Rules

- Optional fields (`stylePrefix`, `originalMegapixels`, `id`, `hardwareModel`) are backwards-compatible with v1 files that omit them.
- `id` and `hardwareModel` act only as hints during import: local profile UUIDs are regenerated and verified hardware bindings are cleared.
- **Automatic binding** checks the local device model, scanned lens facing, available focal calibration, and 1-to-1 uniqueness. An `id` alone never picks a lens or breaks a tie; missing, wrong, or cross-platform IDs do not block matching via verified local hardware traits.
- **Manual binding** also validates against the scanned camera (AVFoundation on Apple, Camera2 on Android), known facing/focal constraints, and existing bindings. If the system model string cannot be matched to a product name, the user can manually designate a profile as belonging to the current device.
- Importing only replaces the matching normalized EXIF model in a draft (with confirmation when replacing an existing entry) and writes to disk only after **Save**. Original photo metadata is never modified.
