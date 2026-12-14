#!/usr/bin/env bash
# Removes every culture NPC except Northman and the Free Folk clans (Skagossi is removed too).
# Put it in the project root (the gorble-master folder) and run: bash delete.sh
set -e
cd "$(dirname "$0")"

if [ ! -d src/main ]; then
  echo "Run this from the gorble-master folder (src/main not found)." >&2
  exit 1
fi

J=src/main/java/net/got
A=src/main/resources/assets/got
D=src/main/resources/data/got

NPCS="crownlander stormlorder reachman riverlander westerman ironborn valeman skagossi"
UP="(CROWNLANDER|STORMLORDER|REACHMAN|RIVERLANDER|WESTERMAN|IRONBORN|VALEMAN|SKAGOSSI)"
CAP="(Crownlander|Stormlorder|Reachman|Riverlander|Westerman|Ironborn|Valeman|Skagossi)"
LOW="(crownlander|stormlorder|reachman|riverlander|westerman|ironborn|valeman|skagossi)"

# ── Files ────────────────────────────────────────────────────────────────
for n in $NPCS; do
  if [ "$n" = skagossi ]; then
    rm -fv  "$J/event/entity/npc/smallfolk/freefolk/SkagossiEntity.java"
    rm -rfv "$A/textures/entity/npc/smallfolk/freefolk/skagossi"
  else
    Name="$(printf '%s' "$n" | cut -c1 | tr a-z A-Z)$(printf '%s' "$n" | cut -c2-)"
    rm -fv  "$J/event/entity/npc/smallfolk/${Name}Entity.java"
    rm -rfv "$A/textures/entity/npc/smallfolk/$n"
  fi
  rm -fv "$A/items/${n}_spawn_egg.json" \
         "$A/models/item/${n}_spawn_egg.json" \
         "$A/textures/item/${n}_spawn_egg.png" \
         "$D/loot_table/entities/$n.json" \
         "$D/npc_names/${n}_male.json" \
         "$D/npc_names/${n}_female.json"
done

# Leftover Vale Knight files (no entity uses them)
rm -fv "$A/textures/item/vale_knight_spawn_egg.png" "$D/loot_table/entities/vale_knight.json"

# ── Code and data references ─────────────────────────────────────────────
edit() {  # edit <file> <sed script>
  sed -E -i.bak "$2" "$1"
  rm -f "$1.bak"
}

edit "$J/init/ModEntities.java"   "/${CAP}Entity/d; /\/\*\* Skagossi/d"
edit "$J/init/ModItems.java"      "/${UP}_SPAWN_EGG = REGISTRY/{N;d;}"
edit "$J/init/ModTabs.java"       "/ModItems\.${UP}_SPAWN_EGG/d"
edit "$J/client/ClientSetup.java"        "/${CAP}Entity/d"
edit "$J/event/entity/EntityEvents.java" "/${CAP}Entity/d"
edit "$J/event/entity/npc/data/name/NpcNames.java" "/NameGenerator ${UP} /d"
edit "$J/event/entity/npc/smallfolk/freefolk/FreefolkClan.java" '/^[[:space:]]*SKAGOSSI\(/{N;d;}'
edit "$J/item/FreefolkSpawnEggItem.java" '/Skagossi are NOT in the pool/d'
edit "$A/lang/en_us.json" "/\"(item\.got\.${LOW}_spawn_egg|entity\.got\.${LOW})\"/d"

# Take Skagossi out of the Always Winter spawn list (and the comma before it)
perl -0pi -e 's/,\s*\{\s*"type":\s*"got:skagossi"[^}]*\}//' "$D/worldgen/biome/always_winter.json"

echo "Done."
