#!/usr/bin/env bash
# cleanup_structures.sh
# Deletes village worldgen leftovers that NOTHING points to anymore
# (checked by walking structure -> start_pool -> templates -> jigsaw pools).
#
#   ./cleanup_structures.sh            dry run, only lists what would go
#   ./cleanup_structures.sh --apply    actually deletes
#
# Run it from the project root (the folder with build.gradle).
# Deliberately NOT touched yet: well_ring (the plaza), fields, extra well
# variants, main_road_2/5, barns/tavern/blacksmith templates. Those are the
# raw material for the new region-based layouts. Once layouts are locked
# we nuke whatever is still unused.

set -euo pipefail
APPLY=0; [[ "${1:-}" == "--apply" ]] && APPLY=1
[[ -f build.gradle ]] || { echo "run this from the project root (build.gradle not found)"; exit 1; }

FILES=(
  "src/main/resources/data/got/worldgen/template_pool/north_village/alehouse.json"
  "src/main/resources/data/got/worldgen/template_pool/north_village/barn.json"
  "src/main/resources/data/got/worldgen/template_pool/north_village/blacksmith.json"
  "src/main/resources/data/got/worldgen/template_pool/north_village/buildings_mixed.json"
  "src/main/resources/data/got/worldgen/template_pool/north_village/fields.json"
  "src/main/resources/data/got/worldgen/template_pool/north_village/head.json"
  "src/main/resources/data/got/worldgen/template_pool/north_village/houses.json"
  "src/main/resources/data/got/worldgen/template_pool/north_village/streets.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/alehouse.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/barn.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/blacksmith.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/buildings_mixed.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/fields.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/head.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/houses.json"
  "src/main/resources/data/got/worldgen/template_pool/reach_village/streets.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/alehouse.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/barn.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/blacksmith.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/buildings_mixed.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/fields.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/head.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/houses.json"
  "src/main/resources/data/got/worldgen/template_pool/riverlands_village/streets.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/alehouse.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/barn.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/blacksmith.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/buildings_mixed.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/fields.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/head.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/houses.json"
  "src/main/resources/data/got/worldgen/template_pool/westerlands_village/streets.json"
  "src/main/resources/data/got/structure/north_village/town_center.nbt"
  "src/main/resources/data/got/structure/smithy_plus_barn.nbt"
)

n=0
for f in "${FILES[@]}"; do
  if [[ -e "$f" ]]; then
    n=$((n+1))
    if [[ $APPLY -eq 1 ]]; then rm -v -- "$f"; else echo "would delete: $f"; fi
  fi
done

if [[ $APPLY -eq 1 ]]; then echo "deleted $n files"; else echo "$n files would be deleted. re-run with --apply"; fi
