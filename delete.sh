#!/usr/bin/env bash
# Deletes the leftover Dornishman NPC files. Run it from the project root (the gorble-master folder).
set -e
cd "$(dirname "$0")"

if [ ! -d src/main ]; then
  echo "Run this from the gorble-master folder (src/main not found)." >&2
  exit 1
fi

rm -fv  src/main/java/net/got/event/entity/npc/smallfolk/DornishmanEntity.java
rm -fv  src/main/resources/assets/got/items/dornishman_spawn_egg.json
rm -fv  src/main/resources/assets/got/models/item/dornishman_spawn_egg.json
rm -fv  src/main/resources/assets/got/textures/item/dornishman_spawn_egg.png
rm -rfv src/main/resources/assets/got/textures/entity/npc/smallfolk/dornishman
rm -fv  src/main/resources/data/got/loot_table/entities/dornishman.json
rm -fv  src/main/resources/data/got/npc_names/dornishman_male.json
rm -fv  src/main/resources/data/got/npc_names/dornishman_female.json

echo "Done."
