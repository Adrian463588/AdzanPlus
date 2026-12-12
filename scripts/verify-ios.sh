#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
IOS_ROOT="$REPO_ROOT/iosApp"
cd "$REPO_ROOT"

echo "=== [1/5] Pure-Swift Domain Isolation Check ==="
if grep -rnE "import (UIKit|SwiftUI|WidgetKit|CoreLocation|MapKit|UserNotifications|AVFoundation|BackgroundTasks)" "$IOS_ROOT/Packages/AdzanNotifDomain/Sources"; then
  echo "FAIL: Found forbidden Apple UI/platform import in pure-Swift AdzanNotifDomain."
  exit 1
fi
echo "PASS: AdzanNotifDomain is pure Foundation."

echo "=== [2/5] Verify Bundled Assets (Star Catalog & <=29s CAF Audio Clips) ==="
python3 - <<'PY'
import json, struct
from pathlib import Path

res = Path("iosApp/Packages/AdzanNotifDomain/Sources/AdzanNotifDomain/Resources")
stars = json.loads((res / "star_catalog.json").read_text())
consts = json.loads((res / "constellation_lines.json").read_text())
assert len(stars) == 500, f"Expected 500 stars, found {len(stars)}"
assert len(consts) == 40, f"Expected 40 constellations, found {len(consts)}"

audio_dir = Path("iosApp/AdzanNotif/Resources/Audio")
cafs = sorted(audio_dir.glob("*.caf"))
assert len(cafs) == 7, f"Expected 7 .caf clips, found {len(cafs)}"
for caf in cafs:
    raw = caf.read_bytes()
    assert raw[:4] == b"caff", f"{caf.name} invalid CAF header"
    assert raw[8:12] == b"desc", f"{caf.name} missing desc chunk"
    sr = struct.unpack(">d", raw[20:28])[0]
    bytes_per_pkt = struct.unpack(">I", raw[36:40])[0]
    data_idx = raw.index(b"data")
    data_size = struct.unpack(">Q", raw[data_idx + 4:data_idx + 12])[0] - 4
    dur = (data_size / bytes_per_pkt) / sr
    assert 0.5 < dur <= 29.0, f"{caf.name} duration {dur:.2f}s exceeds 29s limit"
    print(f"  Verified {caf.name}: {dur:.2f}s @ {int(sr)} Hz")
PY
echo "PASS: Bundled star catalog and CAF clips verified."

echo "=== [3/5] Pure-Swift Domain XCTest Suite (SwiftPM) ==="
swift test --package-path "$IOS_ROOT/Packages/AdzanNotifDomain"

echo "=== [4/5] Optional SwiftLint Check ==="
if command -v swiftlint >/dev/null 2>&1; then
  swiftlint lint --path "$IOS_ROOT/AdzanNotif" --path "$IOS_ROOT/AdzanNotifWidgets" --path "$IOS_ROOT/Packages/AdzanNotifDomain"
else
  echo "INFO: swiftlint not installed; skipping lint step."
fi

echo "=== [5/5] Xcode Build & Simulator XCTest Verification ==="
if [ "$(uname -s)" != "Darwin" ] || ! command -v xcodebuild >/dev/null 2>&1; then
  echo "INFO: xcodebuild requires macOS with Xcode installed. Skipping Simulator build on $(uname -s)."
  exit 0
fi

SIM_ID="$(xcrun simctl list devices available 'iPhone' | grep -E 'iPhone (16|15|14)' | head -n1 | sed -E 's/.*\(([A-F0-9-]+)\).*/\1/')"
DEST="platform=iOS Simulator,name=iPhone 16"
if [ -n "$SIM_ID" ]; then
  DEST="platform=iOS Simulator,id=$SIM_ID"
fi

echo "Running xcodebuild test on $DEST..."
if command -v xcbeautify >/dev/null 2>&1; then
  xcodebuild test \
    -project "$IOS_ROOT/AdzanNotif.xcodeproj" \
    -scheme AdzanNotif \
    -destination "$DEST" \
    CODE_SIGNING_ALLOWED=NO \
    | xcbeautify
else
  xcodebuild test \
    -project "$IOS_ROOT/AdzanNotif.xcodeproj" \
    -scheme AdzanNotif \
    -destination "$DEST" \
    CODE_SIGNING_ALLOWED=NO
fi
