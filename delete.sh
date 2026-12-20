#!/usr/bin/env bash
# Removes Wheatgrass from the mod: block, item, models, textures, loot table,
# worldgen features, biome references, tags, lang entries and the Java registrations.
# Run from the project root (the folder containing src/). Safe to run more than once.
set -e

RES=src/main/resources
ASSETS=$RES/assets/got
DATA=$RES/data/got
JAVA=src/main/java/net/got

# GNU vs BSD (macOS) sed -i
sedi() { if sed --version >/dev/null 2>&1; then sed -i "$@"; else sed -i '' "$@"; fi; }

echo "== Asset / data files =="
rm -fv $ASSETS/blockstates/wheatgrass.json
rm -fv $ASSETS/items/wheatgrass.json
rm -fv $ASSETS/models/block/wheatgrass.json
rm -fv $ASSETS/models/item/wheatgrass.json
rm -fv $ASSETS/textures/block/wheatgrass.png
rm -fv $ASSETS/textures/block/wheatgrass_overlay.png
rm -fv $ASSETS/textures/item/wheatgrass.png
rm -fv $DATA/loot_table/blocks/wheatgrass.json
rm -fv $DATA/worldgen/configured_feature/wheatgrass.json
rm -fv $DATA/worldgen/placed_feature/wheatgrass.json

echo "== Language entries =="
sedi '/"block\.got\.wheatgrass"/d; /"item\.got\.wheatgrass"/d' $ASSETS/lang/en_us.json

echo "== Replaceable plants tag =="
sedi '/"got:wheatgrass"/d' $RES/data/minecraft/tags/block/replaceable_plants.json

echo "== Biome feature lists =="
for f in \
  $DATA/worldgen/biome/north.json \
  $DATA/worldgen/biome/north_forest.json \
  $DATA/worldgen/biome/wolfswood.json \
  $DATA/worldgen/biome/subbiome/beech_maple_forest.json \
  $DATA/worldgen/biome/subbiome/oak_forest.json
do
  sedi '/"got:wheatgrass"/d' "$f"
done

echo "== Java registrations =="
# ModBlocks: 3-line registerBlock("wheatgrass", PlantBlock::new, properties)
sedi '/registerBlock("wheatgrass"/,+2d' $JAVA/init/ModBlocks.java
sedi '/DeferredItem<Item> WHEATGRASS /d'  $JAVA/init/ModItems.java
sedi '/ModBlocks\.WHEATGRASS\.get()/d'    $JAVA/init/ModTabs.java
sedi '/ModBlocks\.WHEATGRASS\.get()/d'    $JAVA/client/color/SeasonFoliageColorProvider.java

echo "== Leftover references (should be empty) =="
grep -rIil "wheatgrass" src || echo "none"

echo "Done."
