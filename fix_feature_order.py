#!/usr/bin/env python3
"""Give every biome the same global feature order so Minecraft's
'Feature order cycle found' check can never trigger.
Run from the repo root:  python3 fix_feature_order.py
"""
import json, glob, os, collections

ROOT = "src/main/resources/data/got/worldgen/biome"
files = sorted(glob.glob(os.path.join(ROOT, "**/*.json"), recursive=True))
data = {f: json.load(open(f)) for f in files}

# Global rank per step = order of first appearance across all biomes (files sorted).
rank = collections.defaultdict(dict)
for f in files:
    for s, step in enumerate(data[f].get("features", [])):
        for feat in step:
            rank[s].setdefault(feat, len(rank[s]))

changed = 0
for f in files:
    d = data[f]
    new = [sorted(step, key=lambda x, s=s: rank[s][x]) for s, step in enumerate(d.get("features", []))]
    if new != d.get("features"):
        d["features"] = new
        with open(f, "w") as fh:
            json.dump(d, fh, indent=2)
            fh.write("\n")
        changed += 1
        print("fixed", os.path.relpath(f, ROOT))
print(f"{changed} of {len(files)} biome files reordered")

# Verify: no cycles in the combined constraint graph.
g = collections.defaultdict(set)
for f in files:
    for s, step in enumerate(json.load(open(f)).get("features", [])):
        for a, b in zip(step, step[1:]):
            g[(s, a)].add((s, b))
state = {}
def has_cycle(n):
    state[n] = 1
    for m in g[n]:
        if state.get(m) == 1 or (m not in state and has_cycle(m)):
            return True
    state[n] = 2
    return False
print("cycles remaining:", any(n not in state and has_cycle(n) for n in list(g)))
