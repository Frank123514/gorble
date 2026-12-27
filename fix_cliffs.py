#!/usr/bin/env python3
"""Craggier sea cliffs, irregular rock, no rock speckle on the clifftops. Run from the gorble project root."""
import sys
from pathlib import Path

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent
path = root / "src/main/java/net/got/worldgen/GotChunkGenerator.java"
if not path.is_file():
    sys.exit(f"Can't find {path}. Put this script in the project root, or pass the root as an argument.")

raw = path.read_bytes().decode("utf-8")
crlf = "\r\n" in raw
text = raw.replace("\r\n", "\n")
if "craggyRise(" in text:
    sys.exit("Already applied.")

def swap(old, new):
    global text
    if text.count(old) != 1:
        sys.exit(f"Code doesn't match, nothing changed. Missing: {old.strip()[:60]}")
    text = text.replace(old, new)

# 1. shape: buttresses, gullies and a broken ledge instead of one sheer wall
swap("""        float y = Mth.lerp(rise, footY, ground);
""", """        if (rocky > 0.001f) rise = Mth.lerp(rocky, rise, craggyRise(worldX, worldZ, inland - shelf));
        float y = Mth.lerp(rise, footY, ground);
""")
swap("""    /** Distance to the nearest water pixel""", """    /** Cliff profile: a wandering face, climbed in two steps with a ledge of changing width between them. */
    private static float craggyRise(int x, int z, float inland) {
        float jut = (float) computeTerrainNoiseAtWorldPos(x * 9.0, z * 9.0) * 0.05f
                + (float) computeTerrainNoiseAtWorldPos(x * 27.0, z * 27.0) * 0.015f;
        float d = inland + jut;
        float ledge = Mth.clamp((float) computeTerrainNoiseAtWorldPos(x * 5.0 + 4000, z * 5.0) * 0.25f, 0f, 0.12f);
        float split = 0.55f + (float) computeTerrainNoiseAtWorldPos(x * 4.0, z * 4.0 + 4000) * 0.2f;
        return split * smooth(d / 0.06f) + (1f - split) * smooth((d - 0.03f - ledge) / 0.08f);
    }

    /** Distance to the nearest water pixel""")

# 2. rock only on real faces, not on every 1-block step
swap("""                    double patch = computeTerrainNoiseAtWorldPos(x * 11.0, z * 11.0);
                    if (drop >= 2 || (drop >= 1 && patch > 0.1)) {
""", """                    if (drop >= 3) {
""")

# 3. thicker, tilted, broken strata instead of even 3-block stripes
swap("""        int wobble = (int) Math.round(computeTerrainNoiseAtWorldPos(x * 6.0, z * 6.0) * 3.0);
        int index = Math.floorMod(Math.floorDiv(y + wobble, COAST_BAND_HEIGHT), cliffs.rock().size());
""", """        int wobble = (int) Math.round(computeTerrainNoiseAtWorldPos(x * 3.0, z * 3.0) * 9.0);
        int blotch = (int) Math.round(computeTerrainNoiseAtWorldPos(x * 12.0 + y * 29.0, z * 12.0 - y * 23.0) * 1.6);
        int index = Math.floorMod(Math.floorDiv(y + wobble, COAST_BAND_HEIGHT) + blotch, cliffs.rock().size());
""")
swap("COAST_BAND_HEIGHT     = 3;", "COAST_BAND_HEIGHT     = 6;")

if crlf:
    text = text.replace("\n", "\r\n")
path.write_bytes(text.encode("utf-8"))
print("Cliffs patched.")
