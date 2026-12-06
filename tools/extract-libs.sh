#!/usr/bin/env sh
# Extracts the jar-in-jar libraries bundled inside Create Fabric (porting_lib, flywheel, Registrate, ...)
# into libs/ so javac can resolve Create's and CBC's supertypes. Compile-only; nothing is bundled into the mod.
set -eu
cd "$(dirname "$0")/.."
found=0
for jar in libs/create-fabric-*.jar; do
  [ -f "$jar" ] || continue
  found=1
  unzip -o -j -q "$jar" 'META-INF/jars/*.jar' -d libs/
done
[ "$found" -eq 1 ] || { echo "libs/create-fabric-*.jar not found; copy it in first." >&2; exit 1; }
echo "Extracted inner jars into libs/ ($(ls libs/*.jar | wc -l) jars total)."
