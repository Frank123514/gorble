#!/usr/bin/env python3
"""Makes the diagonal hamlet field follow the ground. Run from the gorble project root, after hamlet_variety.py."""
import sys
from pathlib import Path

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent
pool = root / "src/main/resources/data/got/worldgen/template_pool/hamlet/diagonal_field.json"
if not pool.is_file():
    sys.exit(f"Can't find {pool}. Run hamlet_variety.py first, from the project root.")

text = pool.read_text(encoding="utf-8")
pool.write_text(text.replace('"rigid"', '"terrain_matching"'), encoding="utf-8")
print("Field now follows the terrain.")
