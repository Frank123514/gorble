#!/usr/bin/env python3
"""Run from the project root: python scimitar_textures.py  (safe to run twice)."""
import base64, json
from pathlib import Path

ASSETS = Path("src/main/resources/assets/got")
if not ASSETS.is_dir():
    raise SystemExit("Run this from the project root (the folder with build.gradle).")

TEXTURES = {
    "bronze_scimitar": "iVBORw0KGgoAAAANSUhEUgAAABQAAAAUCAYAAACNiR0NAAABKElEQVR4nK3TsUuEUADH8e+LQ2gJCcWGoMGpsUWqqVVoqrXBP+Foa253bSyIVtcaG244uKVROCKQIxAMvI7jSKjXpKjdcT7tt/l4ft7vPZ+Cjumf7srys+gKnR8ZxdjV/Zs6WIdG4xmWrnHz9M4gnIqeKlaHgmECwCCcClDYco6NxjOASqvyvEZgGcuhcqtyNpo2rGcZ1ghc1m4V1qlhK1C13VqwTQrQ92zpe3bxG7VpB1C52Jau4Xu2jJIv2mBQu4e+Z0tL14jTrFhABfsDAriOKS+ODeI0IxgmShjUPorrmHJvZ5PrIMLSNc4OjVXvrQddx5QnB9s8v3wQRnMRp1lxpspg3uz2cUIYzQXA5d2ryM9SJeKhvy8ni58K1iW9z8U3W/AvGMAvtU+goEfFBcwAAAAASUVORK5CYII=",
    "bronze_scimitar_gui": "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAABCElEQVR4nKXQMUjDQBSA4f9EAt2CJKRDoUOg4OgS1Mk10ElXh2xdg5uze9aMCuLaVUcHB6GLY6CIEEQIVIiUDmZ5ThcS0V6qbzoOvv+4B/8ctSmIxwP5U0DDkwOnvju/fukWiMcD0XA2X+LZFundGw/ZhzIGNJ7NlwAtbPxCE2sI1Bhgq8sXmtPEawM/vf4d14Ek8iWJfNkUA2zrg2dbJJEv+eKTrhgaS0wiXzzboiirOmjCrQBAGLhyeuhQlBXTx4URQ2OJYeDKsN/jYprj2RbH+8461w6EgStHezvcP72T5StVlFW9E2PgJt6VYb/H5e0rWb5SAGdXz0rvwjjpZCTpZGR86bf5AtfkgbDzFzLuAAAAAElFTkSuQmCC",
    "iron_scimitar": "iVBORw0KGgoAAAANSUhEUgAAABQAAAAUCAYAAACNiR0NAAABJklEQVR4nLWSsUrEQBRF74iNCCkMAZlCu1XsJJBOtA3zBdPY2gyBkK8Q8gGmskxhNzDY+gmWS8BmkdfZJGz9bEzYuLvCJPi6N1wOZ2auwMwxxvDmLuaCsiwbzvI89wf+BllrsVgsUFUVnHPCC2iM4V0gAHDOCcDjyj3MWgsAIysfqQHWNA2XZcnWWlZKsVKKd2UPvOk/M8lsn91f+cmGk8bXDvhPQ601a60Hgyl2AHC4uUgpobXmMAzRd863b6OQ1pqllCAixHE8qbxbwTSJ+OrmHkSEtm29+zb6lDSJ+Pz0CO7lCVJKBEHgwxoD0yTiu+sTvL1/YblaCyIa3tQb2Js9v35iuVoLAKjrWhCRtyGKouDHhwu+PDv2Mtlr2HUdPvh2MJs73/dsqpaYfO9BAAAAAElFTkSuQmCC",
    "iron_scimitar_gui": "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAABCklEQVR4nKVSMWrEMBAch2uucRFjMGquc5EuGNwFUsb4BWryAiEw/oYfkLsmpYp0ApM2T0hpVJqwXRqbqzeVfLnisHKZSmh3dmZHAv6J6K8EpRRfNcATtdbLXdM04WTnHDvnuOs6ttZyXdcc5EApxVprWGsBAHmeY7/fo+/7dfde+beqV/a4CVvihCDlS+oXm6WULKXka8gbfxBCQErJSZLAhxYS2FKQUrIQAkSEoiiC0z4rVmXKdw/PICJM0xQU2PIKVZnyLtuif3uBEAJxHK9xTwOqMuXH+1t8fH5jGI8RES2ZrA5o25Z32Rav718YxmMEAMaYiIiCHGzmeQayJwzj4WxfY0zQh/kBDoGVBogAT80AAAAASUVORK5CYII=",
    "steel_scimitar": "iVBORw0KGgoAAAANSUhEUgAAABQAAAAUCAYAAACNiR0NAAABNUlEQVR4nLWSv0sDQRCF34qNBCzUA9lCG6OSTpDrRJsgR/6CaawCFgZ/cHUqKws7izSi3QlWiRwG0tjYB6uA2AQZLLTxSD023pmLiTB3ON0sj49vd59BzqnW6jK8m7ygw6OD5Mw/PtEDR0HNVhvF1SIuGxfohIFRAau1uowDAUAnDAyguHIMa7baAJCy0kglsKfnNzk9v5abu0cpV0jKFZJx2Sk1/XsymU2y+yuf2TDTaO2A/zQkIiH6MchiBwDTw4u1FkQkhfkVxJ3T9i0VIiKx1oKZUdrczVTeX0HPdaS0tQdmxvunvm+pT/FcR5YXZxDeNmCtxcKsBjUC9FxHdjbm8ND9QK8/MMycvKkaGJtd3b+i1x8YAAiCwDCzXtH3fTnbX5P1pYLKZKJhFEV4ke3ELO98ASwnqldPthwuAAAAAElFTkSuQmCC",
    "steel_scimitar_gui": "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAABM0lEQVR4nKWSvUvDUBTFT6RLERdLoLylS9OhmyDZBBelQf+B6+DUraVVMndydlOogl+LKThpLX4tLt2lU6BbkEuXTqHzdZAkLRLy1Ds93nu/c8697wH/LOO3QL3ZkT8JRGCr3Yj33INDfXg0nshoPJGj42vp9YeytUOilaDe7Eir3cD9wzMAwKpYuOie4G3gZaePnOddI+eolvSaSErLOc099TIRCVFyIYFvpNcfyvbuXiqcixZKKRCRLBfK+B7aC6xKGZdnp3h9vE2NHR8QkSilwMyorte04AUBAHBsU6ob+2BmTEMjEwbmXsGxTSkV8xjcdaGUQmElfWY/BBzblM21Vbx/TOEHM4OZ45lkCriuK6ViHldPn/CDmQEAnucZzKyVIBeGIVCswQ/OF/r1PL0P8wXikpXPZfwvpgAAAABJRU5ErkJggg==",
    "bronze_scimitar_blade": "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAtElEQVR4nGNgoBAwkqqhwEfmP1kGwDQGW4rAxSoX3yfOgAIfmf8wjadvf2YQF2BjmL7jGcORGx8ZCRoA03z69mcGBgYGFM0EvYCsGaaRgYEBrpmBgYGBiRgvIANkzXgNwGY7umacBhCrGasBpGjGMIBUzQwMDAwsyJwzdz4zqEtzEa2ZgQEpGm00+P8HWYgwrDvxhoGBATO08QIbDf7/fQnK/200+P8TVk1NzTADyNbMwMAAAFGBao/8mHtBAAAAAElFTkSuQmCC",
    "iron_scimitar_blade": "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAlUlEQVR4nNWTyw3EIAxEJymGZhCdIEv0QQO0YUQzvtEI3suS/UirNckpc0Q8nhkEcDHbKhBj1FMHTJCIjrWUkh0WERURzTkrM6v3Xk0TxBiViMDMAADnHEopaK39n36a363TPLPbLvGKyfzLbrbcC/4osfcOZl56qmNDCEGdcxARjDHMbW/fcK116X/sV2Dg2cFZGAAeHFWO7ELMiqkAAAAASUVORK5CYII=",
    "steel_scimitar_blade": "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAw0lEQVR4nGNgoBAwkqohJaf2P1kGwDTm5WfDxYoLConXfOn2i/+Xbr/439y74P+KzUf/u3pH/ifKBSk5tf/z8rMZNm7awcDAwMCgqqbKMHfGFIbdW5cTdj3MZmRbYTbDABNxnkAAomzGZTvRtgwtzSzInOdP7jIcOnKUQV1DlWH21D6G3dvWEgwwuALvgKj/Dq6eDAd2b2f49esnUZrhwDsg6n/31MX/vQOiiPcvVTQzQBPSgd3bGbZuWEZyzmRgYGAAAJnZjy/rMXUhAAAAAElFTkSuQmCC",
}
for name, data in TEXTURES.items():
    (ASSETS / "textures/item" / f"{name}.png").write_bytes(base64.b64decode(data))

# hold it the same way as the longsword, so the hilt sits in the hand
for metal in ("bronze", "iron", "steel"):
    models = ASSETS / "models/item"
    longsword = json.loads((models / f"{metal}_longsword_crossguard_pommel.json").read_text(encoding="utf-8"))
    path = models / f"{metal}_scimitar.json"
    model = json.loads(path.read_text(encoding="utf-8"))
    model["display"] = longsword["display"]
    path.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")
print("done")
