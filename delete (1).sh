#!/usr/bin/env bash
# Removes everything for cardamom, hemp and licorice: wild plants, crops, seeds,
# harvested items and leftover plant/potted files.
# Run from the project root:  bash delete.sh
set -euo pipefail

[ -d src/main/resources/assets/got ] || { echo "Run this from the project root."; exit 1; }

J=src/main/java/net/got

# every asset and data file named after these plants
find src/main/resources/assets/got src/main/resources/data/got -type f \
  \( -name '*cardamom*' -o -name '*hemp*' -o -name '*licorice*' \) -print -delete

# registrations, creative tab entries and flower pots
for f in "$J/init/ModBlocks.java" "$J/init/ModItems.java" "$J/init/ModTabs.java" "$J/GotMod.java"; do
  sed -i.bak -E '/CARDAMOM|HEMP|LICORICE/d' "$f" && rm "$f.bak"
done

# lang keys
f=src/main/resources/assets/got/lang/en_us.json
sed -i.bak -E '/"(block|item)\.got\.(potted_)?(wild_)?(cardamom|hemp|licorice)(_seeds|_crop)?"/d' "$f" && rm "$f.bak"

echo "Done."
