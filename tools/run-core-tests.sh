#!/usr/bin/env sh
# Compiles and runs the Minecraft-free parts of the mod:
#   sim/        physics and probes
#   designator/ tiers, costs, magazine arithmetic, scroll arithmetic
#   recon/      observation core (sphere geometry, surface filter, column grid, terrain map, store, tracker)
#   bands/      range-band planner (elevations from the real force model)
#   identity/   cannon identity generations
#   util/       coordinate formatting
# Anything under a directory named mc/ touches Minecraft and is NOT compiled or tested here.
# Works from a checkout whose path contains spaces. A package that is missing (for example after tools/disable-m3.sh)
# is skipped, and its test is skipped with it.
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
SRC="$ROOT/src"
OUT="$ROOT/build/core-test-classes"
rm -rf "$OUT"
mkdir -p "$OUT"
LIST="$OUT/sources.txt"
: > "$LIST"
for part in sim designator recon bands identity coordinator history map spotter solution punchcard volley reference rotation util hud; do
  for tree in main test; do
    dir="$SRC/$tree/java/dev/CAOproject/artilleryoptics/$part"
    if [ -d "$dir" ]; then
      find "$dir" -name '*.java' -not -path '*/mc/*' | sed 's/.*/"&"/' >> "$LIST"
    fi
  done
done
javac --release 17 -d "$OUT" "@$LIST"
JAVA="$(dirname "$(readlink -f "$(command -v javac)")")/java"
for test in sim.SimulationSelfTest designator.DesignatorSelfTest recon.ReconSelfTest recon.RadarSelfTest bands.BandSelfTest identity.IdentitySelfTest coordinator.CoordinatorSelfTest coordinator.TargetDesignationSelfTest coordinator.PendingAcceptsSelfTest history.HistorySelfTest map.MapSelfTest spotter.SpotterSelfTest solution.SolutionSelfTest solution.ClearanceSelfTest recon.SiteSurveySelfTest punchcard.PunchCardSelfTest volley.VolleySelfTest reference.ReferenceSelfTest rotation.RotationSelfTest hud.ElevationScaleSelfTest hud.DialGeometrySelfTest hud.ReticleSelfTest hud.OverlayModelSelfTest hud.SliceSelfTest hud.OverlayInputSelfTest hud.ScopeSelfTest; do
  file="$SRC/test/java/dev/CAOproject/artilleryoptics/$(echo "$test" | tr . /).java"
  if [ -f "$file" ]; then
    "$JAVA" -cp "$OUT" "dev.CAOproject.artilleryoptics.$test"
  fi
done
