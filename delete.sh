#!/usr/bin/env bash
# Removes the bronze and steel armor sets (helmet, chestplate, leggings, boots).
# Run from the project root (the folder containing src/).
# Bronze/steel armor plates, ingots, tools and weapons are NOT touched.
set -e
RES=src/main/resources
ASSETS=$RES/assets/got
DATA=$RES/data/got

for metal in bronze steel; do
  # equipment (worn armor) asset + worn textures
  rm -fv $ASSETS/equipment/$metal.json
  rm -fv $ASSETS/textures/entity/equipment/humanoid/$metal.png
  rm -fv $ASSETS/textures/entity/equipment/humanoid_leggings/$metal.png

  for piece in helmet chestplate leggings boots; do
    # item definition, item model, inventory icon
    rm -fv $ASSETS/items/${metal}_${piece}.json
    rm -fv $ASSETS/models/item/${metal}_${piece}.json
    rm -fv $ASSETS/textures/item/${metal}_${piece}.png
    # crafting recipes (both duplicate variants) + recipe advancements
    rm -fv $DATA/recipe/${metal}_${piece}.json
    rm -fv $DATA/recipe/${metal}_${piece}_recipe.json
    rm -fv $DATA/advancement/recipes/combat/${metal}_${piece}.json
    # language entries
    sed -i "/\"item\.got\.${metal}_${piece}\"/d" $ASSETS/lang/en_us.json
  done
done

echo "Done. Also make sure the Java changes (ModItems, ModTabs, ModArmorMaterials) are applied."
