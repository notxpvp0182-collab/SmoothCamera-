#!/usr/bin/env bash
# Validates the remapped mod jar produced by `gradle build`.
# Usage: scripts/verify_jar.sh [path/to/jar]   (default: the non-sources jar in build/libs)
set -euo pipefail

JAR="${1:-}"
if [ -z "$JAR" ]; then
  JAR=$(ls build/libs/*.jar 2>/dev/null | grep -v -- '-sources\.jar$' | head -n 1 || true)
fi
[ -n "$JAR" ] && [ -f "$JAR" ] || { echo "::error::No mod jar found in build/libs"; exit 1; }
echo "Verifying $JAR"

unzip -tq "$JAR" >/dev/null || { echo "::error::Jar failed integrity test"; exit 1; }

LIST=$(unzip -Z1 "$JAR")
require() {
  echo "$LIST" | grep -qx -- "$1" || { echo "::error::Missing entry in jar: $1"; exit 1; }
}

require "fabric.mod.json"
require "smoothcamera.mixins.json"
require "assets/smoothcamera/icon.png"
require "assets/smoothcamera/lang/en_us.json"
require "com/thenotx/smoothcamera/SmoothCameraClient.class"
require "com/thenotx/smoothcamera/gui/SmoothCameraScreen.class"
require "com/thenotx/smoothcamera/update/UpdateChecker.class"
for m in CameraMixin ClientPlayerEntityMixin GameRendererMixin HeldItemRendererMixin MouseMixin; do
  require "com/thenotx/smoothcamera/mixin/$m.class"
done
if ! echo "$LIST" | grep -q 'refmap\.json$'; then
  echo "::error::No mixin refmap in jar. Non-class entries: $(echo "$LIST" | grep -v '\.class$' | tr '\n' ' ') | mixins.json: $(unzip -p "$JAR" smoothcamera.mixins.json | tr -d '\n ')"
  exit 1
fi

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
unzip -q -o "$JAR" fabric.mod.json smoothcamera.mixins.json -d "$TMP"

python3 - "$TMP" <<'PY'
import json, sys, os
d = sys.argv[1]
meta = json.load(open(os.path.join(d, "fabric.mod.json")))
mix = json.load(open(os.path.join(d, "smoothcamera.mixins.json")))
assert meta["id"] == "smoothcamera", "unexpected mod id"
assert "${" not in meta["version"], "version placeholder was not expanded"
assert meta["entrypoints"]["client"], "no client entrypoint"
assert "refmap" in mix, "mixin config has no refmap"
print("fabric.mod.json OK, version =", meta["version"])
PY

SIZE=$(stat -c %s "$JAR")
[ "$SIZE" -gt 20000 ] || { echo "::error::Jar suspiciously small ($SIZE bytes)"; exit 1; }
echo "Jar OK ($SIZE bytes)"
