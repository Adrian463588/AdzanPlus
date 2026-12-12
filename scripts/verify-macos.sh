#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$REPO_ROOT"

SCREENSHOT_DIR="$REPO_ROOT/desktop/build/verification/screenshots-macos"
TMP_STATE_DIR="$(mktemp -d /tmp/adzanotif-macos-verify-XXXXXX)"
RUN_PACKAGE=false
for arg in "$@"; do
  case "$arg" in
    --package) RUN_PACKAGE=true ;;
  esac
done

cleanup() {
  rm -rf "$TMP_STATE_DIR"
}
trap cleanup EXIT

GRADLE_ARGS=(--console=plain --no-daemon)

echo "=== [1/6] Pure-KMP Domain Isolation Check ==="
if grep -rn "import android\." core-prayer/src/commonMain core-astronomy/src/commonMain; then
  echo "FAIL: Found forbidden android.* import in pure-KMP core modules."
  exit 1
fi
echo "PASS: Zero android.* imports in core-prayer and core-astronomy."

echo "=== [2/6] macOS Toolchain & Runtime Dependency Check ==="
if [ "$(uname -s)" != "Darwin" ]; then
  echo "FAIL: scripts/verify-macos.sh must run on macOS (Darwin)."
  exit 1
fi
for tool in java swiftc osascript afplay open iconutil hdiutil; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "FAIL: Required macOS tool missing: $tool"
    exit 1
  fi
done
echo "PASS: macOS SDK and CLI tools available."

echo "=== [3/6] Compile Native Swift Helper (AdzanMacHelper) ==="
HELPER_OUT="$REPO_ROOT/desktop/build/macos-helper/AdzanMacHelper"
mkdir -p "$(dirname "$HELPER_OUT")"
swiftc -O \
  -framework AppKit \
  -framework UserNotifications \
  -framework CoreLocation \
  -framework ServiceManagement \
  "$REPO_ROOT/desktop/src/main/macos/AdzanMacHelper.swift" \
  -o "$HELPER_OUT"
test -x "$HELPER_OUT"
echo "PASS: AdzanMacHelper compiled cleanly at $HELPER_OUT."

echo "=== [4/6] Kotlin Compile & Unit Tests (JVM + KMP) ==="
./gradlew :core-prayer:jvmTest :core-astronomy:jvmTest :shared:jvmTest :desktop:test "${GRADLE_ARGS[@]}"
echo "PASS: All KMP and Desktop unit tests passed."

echo "=== [5/6] Headless macOS UI Renders & Live Alert Verification ==="
rm -rf "$SCREENSHOT_DIR"
mkdir -p "$SCREENSHOT_DIR"
./gradlew :desktop:run --args="--render-screenshots=$SCREENSHOT_DIR --os=macos" "${GRADLE_ARGS[@]}"

EXPECTED_SHOTS=(
  "desktop_today_light.png"
  "desktop_today_dark.png"
  "desktop_schedule.png"
  "desktop_qibla.png"
  "desktop_observatory_overview.png"
  "desktop_observatory_sun.png"
  "desktop_observatory_moon.png"
  "desktop_observatory_starmap.png"
  "desktop_hijri_calendar.png"
  "desktop_settings_prayers.png"
  "desktop_settings_widgets.png"
  "widget_prayer_detailed.png"
  "widget_moon.png"
  "widget_sun.png"
  "location_picker_light.png"
  "location_picker_dark.png"
)
for shot in "${EXPECTED_SHOTS[@]}"; do
  if [ ! -s "$SCREENSHOT_DIR/$shot" ]; then
    echo "FAIL: Missing or empty screenshot: $SCREENSHOT_DIR/$shot"
    exit 1
  fi
done
echo "PASS: All ${#EXPECTED_SHOTS[@]} macOS Compose UI, Observatory, Map & Widget screenshots generated."

./gradlew :desktop:run --args="--verify-live --state-dir=$TMP_STATE_DIR" "${GRADLE_ARGS[@]}"
echo "PASS: Live notification, CoreAudio playback & scheduler verification passed."

if [ "$RUN_PACKAGE" = true ]; then
  echo "=== [6/6] Package macOS .app & .dmg Distributables ==="
  ./gradlew :desktop:createDistributable :desktop:packageDmg "${GRADLE_ARGS[@]}"
  find "$REPO_ROOT/desktop/build/compose/binaries" \( -name "*.dmg" -o -name "*.app" \) -maxdepth 4
  echo "PASS: macOS .app and .dmg artifacts built."
else
  echo "=== [6/6] Packaging Skipped (pass --package to build .app & .dmg) ==="
fi
