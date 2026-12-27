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

Use signed Beta APKs (the Gradle debug variant) for local development. Select Release explicitly for production builds. Pushes to `main`, `beta`, `beta/**` or `vY.M.P-beta…` tags build only signed, debuggable Beta APKs as Actions artifacts. Only stable `vY.M.P` tags enter the release workflow.

The script writes Beta APKs to `android/app/build/outputs/apk/debug/`. Pass `--release` first to build Release APKs under `android/app/build/outputs/apk/release/`. Any failure exits with a nonzero code; check the first reported error. Run `./gradlew clean` inside `android/` to clear build outputs.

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
| Beta | `.beta` | Local debug key |
| Release | None | Configured private key, or local debug key |

Copy and fill [android/signing.properties.example](../android/signing.properties.example) as `android/signing.properties` (gitignored) to enable private signing. Signed variants enable APK v1 and v2 signatures. Release builds enable R8 and resource shrinking.

### Shared Version and APK Naming

Android and Apple share the product version in [shared/Version.xcconfig](../shared/Version.xcconfig). Android builds currently use the **1B** train, incrementing a build sequence number once per build and sharing it across all variants and ABIs in that run. APKs are produced for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`, and `universal`:

```text
FuyaoPhotos-<applicationId>-<version>(1B<sequence>)-<ABI>-<variant>.apk
```

### Release baseline checks

From the repository root, use the FuyaoUI revision pinned in the workflow. Sign in with GitHub CLI. The first command checks the latest stable release tag, both sets of assets and their SHA-256 manifest. After building signed Beta and Release APKs together, run the second command to check identities, build numbers, signatures and debug flags across ABIs.

```bash
python3 ../FuyaoUI/tools/android_ci.py baseline FuyaoPhotos .
python3 ../FuyaoUI/tools/android_ci.py check FuyaoPhotos . both
```

The minor version selects the release letter (0 = A, 25 = Z, 26 = AA). Correcting the letter preserves patch numbering. Require a strictly higher versionCode for each package ID. On failure, stop publication and keep the local counter. After publication, verify the certificates and asset digests, then append `--write` to the first command. Review and commit the four fields for version, build number, counter and versionCode. A tag or a local build alone cannot establish a release baseline.

Apple keeps its own cumulative counter. Beta uses the previous release version and train. Release builds use the target minor. Run `python3 apple/scripts/test-build-number.py` to check channel identities, concurrent reservations and promotions.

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
