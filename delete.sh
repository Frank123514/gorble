#!/usr/bin/env bash
# Removes the Noisy Block Patch feature from the mod: the feature class, its registry entry,
# the configured/placed feature JSONs, the Java-defined noisy_patch_* features and any biome references.
# Run from the project root (the folder containing src/). Safe to run more than once.
set -e

RES=src/main/resources
DATA=$RES/data/got
JAVA=src/main/java/net/got

echo "== Feature class =="
rm -fv $JAVA/worldgen/biome/placers/NoisyBlockPatchFeature.java

echo "== Configured / placed feature JSONs =="
rm -fv $DATA/worldgen/configured_feature/noisy_patch_*.json
rm -fv $DATA/worldgen/placed_feature/noisy_patch_*.json

echo "== Java registrations and Java-defined features =="
python3 - <<'PY'
import re, glob

def edit(path, fn):
    s = open(path).read()
    t = fn(s)
    if t != s:
        open(path, 'w').write(t)
        print("edited", path)

J = 'src/main/java/net/got/'

# registry: import + NOISY_BLOCK_PATCH holder
def reg(s):
    s = re.sub(r'import net\.got\.worldgen\.biome\.placers\.NoisyBlockPatchFeature;\n', '', s)
    s = re.sub(r'    public static final [^\n]*NoisyBlockPatchFeature> NOISY_BLOCK_PATCH = FEATURES\.register\(\n[^\n]*\n[^\n]*\n\n?', '', s)
    return s
edit(J + 'registry/WorldgenRegistries.java', reg)

# ConfiguredFeatures: key constants + register(...) blocks
def cfs(s):
    s = re.sub(r'[^\n]*ResourceKey<ConfiguredFeature<\?, \?>> NOISY_PATCH_\w+\s*=[^\n]*\n', '', s)
    s = re.sub(r'        register\(ctx, NOISY_PATCH_\w+,.*?false\)\);\n', '', s, flags=re.S)
    return s
edit(J + 'worldgen/biome/ConfiguredFeatures.java', cfs)

# PlacedFeatures: key constants + register(...) blocks
def pfs(s):
    s = re.sub(r'[^\n]*ResourceKey<PlacedFeature> NOISY_PATCH_\w+\s*=[^\n]*\n', '', s)
    s = re.sub(r'        register\(ctx, NOISY_PATCH_\w+, .*?BiomeFilter\.biome\(\)\)\);\n\n?', '', s, flags=re.S)
    return s
edit(J + 'worldgen/biome/PlacedFeatures.java', pfs)

# biome JSONs: drop got:noisy_patch_* entries, fixing trailing commas
for f in glob.glob('src/main/resources/data/got/worldgen/biome/**/*.json', recursive=True):
    def biome(s):
        s = re.sub(r'[ \t]*"got:noisy_patch_\w+",?[ \t]*\n', '', s)
        s = re.sub(r',(\s*\])', r'\1', s)
        return s
    edit(f, biome)
PY

echo "== Leftover references (should be empty) =="
grep -rIil "noisy" src || echo "none"

echo "Done."
