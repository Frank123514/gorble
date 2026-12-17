#!/usr/bin/env bash
# Run from your project root (next to build.gradle), with this patch2 folder placed inside it.
set -e
cp -r patch2/src/. src/
while read -r f; do [ -n "$f" ] && rm -f "$f"; done < patch2/DELETE_THESE.txt
find src/main/java/net/got/event/entity/npc/smallfolk -type d -empty -delete 2>/dev/null || true
find src/main/resources/assets/got/textures/entity/npc/smallfolk -type d -empty -delete 2>/dev/null || true
echo done
