#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
python3 ../scripts/generate-motion-tokens.py --check
# DEVELOPER_DIR can select Xcode 27.1 or 27.2 without changing xcode-select globally.
SDK_VERSION="$(xcrun --sdk macosx --show-sdk-version)"
if [[ "$SDK_VERSION" != 27.* ]]; then
    printf 'Select Xcode with SDK 27 via DEVELOPER_DIR (current SDK: %s).\n' "$SDK_VERSION" >&2
    exit 2
fi
python3 scripts/check-localizations.py
python3 scripts/test-build-number.py
swift test --package-path Packages/PhotoMapCore -c release
# AVFoundation readers contend for system media resources when the media suites run together.
swift test --package-path . --no-parallel
bash scripts/test-cards.sh
export FUYAO_BUILD_PHASE="${FUYAO_BUILD_PHASE:-release}"
# Xcode removes stale products when a target name changes within one DerivedData directory.
SUFFIX=""
case "$FUYAO_BUILD_PHASE" in
    beta) CONFIGURATION=Debug; SUFFIX="-beta" ;;
    release) CONFIGURATION=Release ;;
    *) echo "Expected FUYAO_BUILD_PHASE=beta or release" >&2; exit 2 ;;
esac
read -r BUILD_NUMBER BUILD_TRAIN MARKETING_VERSION < <(python3 scripts/reserve-build-number.py)
printf 'Building Fuyao Photos %s (%s, build %s) for macOS and iOS Simulator.\n' \
    "$MARKETING_VERSION" "$BUILD_TRAIN" "$BUILD_NUMBER"
xcodebuild -project FuyaoPhotos.xcodeproj -scheme FuyaoPhotos -configuration "$CONFIGURATION" \
    -destination 'generic/platform=macOS' -derivedDataPath ".build/macos$SUFFIX" CODE_SIGNING_ALLOWED=NO \
    FUYAO_BUILD_PHASE="$FUYAO_BUILD_PHASE" FUYAO_RESERVED_BUILD_NUMBER="$BUILD_NUMBER" \
    CURRENT_PROJECT_VERSION="$BUILD_NUMBER" FUYAO_BUILD_TRAIN="$BUILD_TRAIN" MARKETING_VERSION="$MARKETING_VERSION" build
xcodebuild -project FuyaoPhotos.xcodeproj -scheme FuyaoPhotos -configuration "$CONFIGURATION" \
    -destination 'generic/platform=iOS Simulator' -derivedDataPath ".build/ios$SUFFIX" CODE_SIGNING_ALLOWED=NO \
    FUYAO_BUILD_PHASE="$FUYAO_BUILD_PHASE" FUYAO_RESERVED_BUILD_NUMBER="$BUILD_NUMBER" \
    CURRENT_PROJECT_VERSION="$BUILD_NUMBER" FUYAO_BUILD_TRAIN="$BUILD_TRAIN" MARKETING_VERSION="$MARKETING_VERSION" build
