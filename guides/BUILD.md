<p align="center">English | <a href="BUILD_ZH.md">简体中文</a></p>

# Build, Signing, and Testing

## Android Build

### Prerequisites

- **JDK 17** or a compatible newer JDK
- **Android SDK platforms 37.0 and 37.2**
- Gradle **9.9.3** (included via Gradle Wrapper)
- Set `JAVA_HOME` and `ANDROID_HOME` if they are not in standard locations; first-time builds need network access to fetch dependencies

### Build Commands

```bash
(cd ../FuyaoUI && ./gradlew :core:publishReleasePublicationToStagingRepository :ui:publishReleasePublicationToStagingRepository :liquidglass:publishReleasePublicationToStagingRepository)
cd android

# Optional on macOS; subject to Apple font licenses
bash scripts/copy-macos-font.sh

# Runs motion-token check, JVM unit tests, Harmony DOM tests, Debug/Release Lint, and APK builds
bash scripts/build-macos.sh
```

Each build type produces four ABI splits and one universal APK. Select files using `output-metadata.json`. GitHub tag builds include signed Release and Debug APKs with separate verified certificates. Debug and Debug Unsigned include the ribbon and error dialog. Unsigned APKs are separate build options. See `docs/Integration.md` in FuyaoUI for signing configuration.

Output APKs are written to `android/app/build/outputs/apk/debug/` and `android/app/build/outputs/apk/release/`. Any failure exits with a nonzero code; check the first reported error. Run `./gradlew clean` inside `android/` to clear build outputs.

### Installing via ADB

To install the latest universal Release APK onto an authorized ADB device (run from `android/`):

```bash
python3 - <<'PYAPK'
from pathlib import Path
import json, subprocess
metadata = Path('app/build/outputs/apk/release/output-metadata.json')
artifacts = json.loads(metadata.read_text())['elements']
apk = metadata.parent / next(item['outputFile'] for item in artifacts if not item['filters'])
subprocess.run(['adb', 'install', '-r', str(apk)], check=True)
PYAPK
```

A successful install prints `Success`. If ADB reports a signature mismatch, rebuild with the original signing key to keep existing app data.

### Build Variants and Signing

| Variant | Application ID suffix | Signing |
| --- | --- | --- |
| Debug | `.debug` | Local debug key |
| Debug Unsigned | `.debug.unsigned` | None |
| Release | None | Configured private key, or local debug key |
| Release Unsigned | `.unsigned` | None |

Copy and fill [android/signing.properties.example](../android/signing.properties.example) as `android/signing.properties` (gitignored) to enable private signing. Signed variants enable APK v1 and v2 signatures; unsigned variants must be signed before installation. Release builds enable R8 and resource shrinking.

### Shared Version and APK Naming

Android and Apple share the product version in [shared/Version.xcconfig](../shared/Version.xcconfig). Android builds currently use the **1B** train, incrementing a build sequence number once per build and sharing it across all variants and ABIs in that run. APKs are produced for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`, and `universal`:

```text
FuyaoPhotos-<applicationId>-<version>(1B<sequence>)-<ABI>-<variant>.apk
```

### Android Tests

- `bash android/scripts/build-macos.sh` runs JVM unit tests and Android Harmony DOM compatibility tests.
- With an authorized device attached, run `./gradlew :app:connectedDebugAndroidTest` inside `android/` for on-device rendering and media tests (HDR cases require Android 14+). Host tests do not replace real-device verification.

## Apple Build

The `apple/` directory contains the native SwiftUI client targeting iOS, iPadOS, and macOS 26+ (built with Xcode SDK 27).

```bash
# Point DEVELOPER_DIR to an Xcode with SDK 27 if it is not your default
bash apple/scripts/build.sh
```

`apple/scripts/build.sh` verifies motion tokens, localizations, and build-number scripts, runs SwiftPM test suites (`Packages/PhotoMapCore` and root tests) plus card tests, and builds unsigned Release targets for macOS and iOS Simulator under `apple/.build/`.
