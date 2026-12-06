#!/usr/bin/env bash
# Run from project root (next to build.gradle) after copying src/ over your project.
A=src/main/resources/assets/got
for n in thenn hornfoot ice_river_clan frozen_shore nightrunner cave_dweller spearwife haunted_forest_clan milkwater_clan; do
  rm -f $A/items/${n}_spawn_egg.json $A/models/item/${n}_spawn_egg.json $A/textures/item/${n}_spawn_egg.png
done
echo done
