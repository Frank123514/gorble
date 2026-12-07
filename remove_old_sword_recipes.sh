#!/bin/bash
# Run from the repo root. Deletes the 18 old crafting-grid sword recipes,
# which the Smithing Bench now replaces (see data/got/recipe/smithing_bench/).
cd "$(dirname "$0")/src/main/resources/data/got/recipe" || exit 1
rm -fv *_crossguard_pommel.json
