#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if [[ $# -eq 0 || ${1:-} == --help ]]; then
    cat <<'USAGE'
Usage: bash apple/scripts/xcodebuild-numbered.sh [xcodebuild options] build|archive

Reserves one ignored local build number, then forwards the supplied Xcode build
with matching CFBundleVersion and FuyaoBuildTrain values. Use this wrapper for
one-platform command-line builds. For the standard macOS + iOS pair, use
apple/scripts/build.sh so both outputs share one number.

Direct Xcode builds reserve a number in the app target's build phase. This
wrapper reserves it up front and passes it through without a second increment.
FUYAO_BUILD_PHASE=beta selects Debug. The release channel selects Release.
An explicit -configuration must match the channel, or sets it when omitted.
Choose distinct -derivedDataPath directories for the two channels.
USAGE
    exit 0
fi

BUILD_ACTION=false
CONFIGURATION=""
PREVIOUS=""
for ARGUMENT in "$@"; do
    if [[ "$PREVIOUS" == -configuration ]]; then
        case "$ARGUMENT" in
            Debug) SELECTED=beta ;;
            Release) SELECTED=release ;;
            *) echo "Expected -configuration Debug or Release" >&2; exit 2 ;;
        esac
        if [[ -n "$CONFIGURATION" || "${FUYAO_BUILD_PHASE:-$SELECTED}" != "$SELECTED" ]]; then
            echo "Configuration must match FUYAO_BUILD_PHASE" >&2
            exit 2
        fi
        CONFIGURATION="$ARGUMENT"
        FUYAO_BUILD_PHASE="$SELECTED"
    fi
    PREVIOUS="$ARGUMENT"
    case "$ARGUMENT" in
        build|archive) BUILD_ACTION=true ;;
        FUYAO_BUILD_PHASE=*|CURRENT_PROJECT_VERSION=*|FUYAO_BUILD_TRAIN=*|MARKETING_VERSION=*|FUYAO_RESERVED_BUILD_NUMBER=*)
            printf 'Version build settings are supplied by this wrapper: %s\n' "$ARGUMENT" >&2
            exit 2
            ;;
    esac
done
if [[ "$PREVIOUS" == -configuration ]]; then
    echo "Missing value after -configuration" >&2
    exit 2
fi
if [[ "$BUILD_ACTION" != true ]]; then
    printf 'Pass an explicit build or archive action. Use xcodebuild directly for read-only queries.\n' >&2
    exit 2
fi

cd "$ROOT"
SDK_VERSION="$(xcrun --sdk macosx --show-sdk-version)"
if [[ "$SDK_VERSION" != 27.* ]]; then
    printf 'Select Xcode with SDK 27 via DEVELOPER_DIR (current SDK: %s).\n' "$SDK_VERSION" >&2
    exit 2
fi

export FUYAO_BUILD_PHASE="${FUYAO_BUILD_PHASE:-release}"
if [[ -z "$CONFIGURATION" ]]; then
    if [[ "$FUYAO_BUILD_PHASE" == beta ]]; then CONFIGURATION=Debug; else CONFIGURATION=Release; fi
    set -- -configuration "$CONFIGURATION" "$@"
fi
read -r BUILD_NUMBER BUILD_TRAIN MARKETING_VERSION < <(python3 scripts/reserve-build-number.py)
printf 'Building Fuyao Photos %s (%s, build %s).\n' \
    "$MARKETING_VERSION" "$BUILD_TRAIN" "$BUILD_NUMBER"
xcodebuild "$@" FUYAO_BUILD_PHASE="$FUYAO_BUILD_PHASE" FUYAO_RESERVED_BUILD_NUMBER="$BUILD_NUMBER" CURRENT_PROJECT_VERSION="$BUILD_NUMBER" \
    FUYAO_BUILD_TRAIN="$BUILD_TRAIN" MARKETING_VERSION="$MARKETING_VERSION"
