#!/usr/bin/env bash
# Deletes dead village worldgen files for the got mod (unreachable from any structure start_pool).
# Run from anywhere; it works relative to this script, so keep it in the project root (next to build.gradle).
# Usage:  ./delete.sh            delete everything listed
#         ./delete.sh --dry-run  only show what would be deleted
# Apply the patch files FIRST (they rewire the pools/jigsaws that used to point at these).

set -u
cd "$(dirname "$0")" || exit 1
DRY=0; [ "${1:-}" = "--dry-run" ] && DRY=1
n=0; skipped=0

del() { if [ -f "$1" ]; then if [ $DRY -eq 1 ]; then echo "would delete $1"; else rm -f "$1" && echo "deleted $1"; fi; n=$((n+1)); else skipped=$((skipped+1)); fi; }

# --- Fields: everything except the lead_n / lead_s pieces (rye/oat/barley _field_1 and _tail, plus the pools that spawned them) ---
del "src/main/resources/data/got/structure/north_village/fields/north_barley_field_1.nbt"
del "src/main/resources/data/got/structure/north_village/fields/north_barley_tail.nbt"
del "src/main/resources/data/got/structure/north_village/fields/north_oat_field_1.nbt"
del "src/main/resources/data/got/structure/north_village/fields/north_oat_tail.nbt"
del "src/main/resources/data/got/structure/north_village/fields/north_rye_field_1.nbt"
del "src/main/resources/data/got/structure/north_village/fields/north_rye_tail.nbt"
del "src/main/resources/data/got/structure/reach_village/fields/reach_barley_field_1.nbt"
del "src/main/resources/data/got/structure/reach_village/fields/reach_barley_tail.nbt"
del "src/main/resources/data/got/structure/reach_village/fields/reach_oat_field_1.nbt"
del "src/main/resources/data/got/structure/reach_village/fields/reach_oat_tail.nbt"
del "src/main/resources/data/got/structure/reach_village/fields/reach_rye_field_1.nbt"
del "src/main/resources/data/got/structure/reach_village/fields/reach_rye_tail.nbt"
del "src/main/resources/data/got/structure/riverlands_village/fields/riverlands_barley_field_1.nbt"
del "src/main/resources/data/got/structure/riverlands_village/fields/riverlands_barley_tail.nbt"
del "src/main/resources/data/got/structure/riverlands_village/fields/riverlands_oat_field_1.nbt"
del "src/main/resources/data/got/structure/riverlands_village/fields/riverlands_oat_tail.nbt"
del "src/main/resources/data/got/structure/riverlands_village/fields/riverlands_rye_field_1.nbt"
del "src/main/resources/data/got/structure/riverlands_village/fields/riverlands_rye_tail.nbt"
del "src/main/resources/data/got/structure/westerlands_village/fields/westerlands_barley_field_1.nbt"
del "src/main/resources/data/got/structure/westerlands_village/fields/westerlands_barley_tail.nbt"
del "src/main/resources/data/got/structure/westerlands_village/fields/westerlands_oat_field_1.nbt"
del "src/main/resources/data/got/structure/westerlands_village/fields/westerlands_oat_tail.nbt"
del "src/main/resources/data/got/structure/westerlands_village/fields/westerlands_rye_field_1.nbt"
del "src/main/resources/data/got/structure/westerlands_village/fields/westerlands_rye_tail.nbt"
del "src/main/resources/data/got/worldgen/template_pool/north_village/fields.json"
del "src/main/resources/data/got/worldgen/template_pool/north_village/fields_tail.json"
del "src/main/resources/data/got/worldgen/template_pool/reach_village/fields.json"
del "src/main/resources/data/got/worldgen/template_pool/reach_village/fields_tail.json"
del "src/main/resources/data/got/worldgen/template_pool/riverlands_village/fields.json"
del "src/main/resources/data/got/worldgen/template_pool/riverlands_village/fields_tail.json"
del "src/main/resources/data/got/worldgen/template_pool/westerlands_village/fields.json"
del "src/main/resources/data/got/worldgen/template_pool/westerlands_village/fields_tail.json"

# --- Old town centers that no village starts from any more (only well_ring is used) ---
del "src/main/resources/data/got/structure/north_village/town_center.nbt"
del "src/main/resources/data/got/structure/north_village/town_centers/well.nbt"
del "src/main/resources/data/got/structure/north_village/town_centers/well_central_square.nbt"
del "src/main/resources/data/got/structure/north_village/town_centers/well_grid_blocks.nbt"
del "src/main/resources/data/got/structure/north_village/town_centers/well_high_street.nbt"
del "src/main/resources/data/got/structure/north_village/town_centers/well_spine.nbt"
del "src/main/resources/data/got/structure/reach_village/town_centers/well.nbt"
del "src/main/resources/data/got/structure/reach_village/town_centers/well_central_square.nbt"
del "src/main/resources/data/got/structure/reach_village/town_centers/well_grid_blocks.nbt"
del "src/main/resources/data/got/structure/reach_village/town_centers/well_high_street.nbt"
del "src/main/resources/data/got/structure/reach_village/town_centers/well_plain.nbt"
del "src/main/resources/data/got/structure/riverlands_village/town_centers/well.nbt"
del "src/main/resources/data/got/structure/riverlands_village/town_centers/well_central_square.nbt"
del "src/main/resources/data/got/structure/riverlands_village/town_centers/well_grid_blocks.nbt"
del "src/main/resources/data/got/structure/riverlands_village/town_centers/well_high_street.nbt"
del "src/main/resources/data/got/structure/riverlands_village/town_centers/well_plain.nbt"
del "src/main/resources/data/got/structure/westerlands_village/town_centers/well.nbt"
del "src/main/resources/data/got/structure/westerlands_village/town_centers/well_central_square.nbt"
del "src/main/resources/data/got/structure/westerlands_village/town_centers/well_grid_blocks.nbt"
del "src/main/resources/data/got/structure/westerlands_village/town_centers/well_high_street.nbt"
del "src/main/resources/data/got/structure/westerlands_village/town_centers/well_spine.nbt"

# --- Pools nothing points to (buildings_mixed, barn, head) and the houses only they used ---
del "src/main/resources/data/got/structure/north_village/houses/north_barn_1.nbt"
del "src/main/resources/data/got/structure/north_village/houses/north_blacksmith_house_1.nbt"
del "src/main/resources/data/got/structure/reach_village/houses/reach_barn_1.nbt"
del "src/main/resources/data/got/structure/riverlands_village/houses/riverlands_alehouse_1.nbt"
del "src/main/resources/data/got/structure/riverlands_village/houses/riverlands_barn_1.nbt"
del "src/main/resources/data/got/structure/westerlands_village/houses/westerlands_barn_1.nbt"
del "src/main/resources/data/got/worldgen/template_pool/north_village/barn.json"
del "src/main/resources/data/got/worldgen/template_pool/north_village/buildings_mixed.json"
del "src/main/resources/data/got/worldgen/template_pool/north_village/head.json"
del "src/main/resources/data/got/worldgen/template_pool/reach_village/barn.json"
del "src/main/resources/data/got/worldgen/template_pool/reach_village/buildings_mixed.json"
del "src/main/resources/data/got/worldgen/template_pool/reach_village/head.json"
del "src/main/resources/data/got/worldgen/template_pool/riverlands_village/barn.json"
del "src/main/resources/data/got/worldgen/template_pool/riverlands_village/buildings_mixed.json"
del "src/main/resources/data/got/worldgen/template_pool/riverlands_village/head.json"
del "src/main/resources/data/got/worldgen/template_pool/westerlands_village/barn.json"
del "src/main/resources/data/got/worldgen/template_pool/westerlands_village/buildings_mixed.json"
del "src/main/resources/data/got/worldgen/template_pool/westerlands_village/head.json"

# --- Loose structure file in the root that no pool or code uses ---
del "src/main/resources/data/got/structure/smithy_plus_barn.nbt"

# tidy up any folders that ended up empty
[ $DRY -eq 0 ] && find src/main/resources/data/got/structure src/main/resources/data/got/worldgen/template_pool -type d -empty -delete 2>/dev/null
echo "done: $n file(s) handled, $skipped already gone"
