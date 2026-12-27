#!/usr/bin/env bash
# Removes the big north village. Keeps every house, field and your well build,
# because the hamlets and farmstead use them.
# Usage: bash delete.sh [path/to/gorble-master]
set -euo pipefail

project="${1:-.}"
data="$project/src/main/resources/data/got"
[ -f "$project/build.gradle" ] && [ -d "$data" ] || { echo "Not the project folder: $project" >&2; exit 1; }

rm -rfv \
  "$data/worldgen/structure/north_village.json" \
  "$data/worldgen/structure_set/villages.json" \
  "$data/tags/worldgen/biome/has_structure/north_village.json" \
  "$data/worldgen/template_pool/north_village" \
  "$data/structure/north_village/streets" \
  "$data/structure/north_village/terminators" \
  "$data/structure/north_village/town_centers/well_ring.nbt" \
  "$data/structure/north_village/town_centers/well_ring_t.nbt"

# The farmstead kept away from villages; drop that link or the game can't load a world.
cat > "$data/worldgen/structure_set/north_farmstead.json" <<'JSON'
{
  "structures": [ { "structure": "got:north_farmstead", "weight": 1 } ],
  "placement": {
    "type": "minecraft:random_spread",
    "spacing": 24,
    "separation": 8,
    "salt": 6139274,
    "frequency_reduction_method": "legacy_type_1",
    "frequency": 0.5
  }
}
JSON

echo "Big village removed."
