#!/usr/bin/env bash
# Run from project root (next to build.gradle) after copying src/ over your project.
R=src/main/resources/data/got
for v in reach riverlands westerlands; do
  rm -rf $R/structure/${v}_village $R/worldgen/template_pool/${v}_village
  rm -f $R/worldgen/structure/${v}_village.json $R/tags/worldgen/biome/has_structure/${v}_village.json
done
echo done
