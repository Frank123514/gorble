# Cross-platform version. Put the patch2 folder inside your project (next to build.gradle), then:
#   python patch2/apply.py
import os, shutil, sys
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.dirname(here)
if not os.path.isdir(os.path.join(root, "src", "main")):
    sys.exit(f"ERROR: {root} has no src/main. Put the patch2 folder inside your project root (next to build.gradle).")
os.chdir(root)
print("== Copying files ==")
n = 0
for r, _, files in os.walk(os.path.join(here, "src")):
    for f in files:
        srcp = os.path.join(r, f)
        rel = os.path.relpath(srcp, here)
        os.makedirs(os.path.dirname(rel), exist_ok=True)
        shutil.copy2(srcp, rel); n += 1
print(f"copied {n} files")
print("== Deleting removed files ==")
d = 0
for line in open(os.path.join(here, "DELETE_THESE.txt"), encoding="utf-8"):
    p = line.strip()
    if p and os.path.isfile(p):
        os.remove(p); d += 1
for r, dirs, files in os.walk("src", topdown=False):
    if not dirs and not files:
        os.rmdir(r)
print(f"deleted {d} files\nDONE")
