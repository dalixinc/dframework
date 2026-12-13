#!/usr/bin/env python3
"""Copies Erin's Spectrum v2 artwork into DFramework.

Run it with the folder that Erin's DFramework_Spectrum_v2_Complete.zip unpacks
to (the one holding DFramework_Spectrum_Icons_v2 and
DFramework_Spectrum_Jewels_v2):

    python3 artwork/spectrum-v2/import_spectrum.py ~/Downloads/spectrum-v2

It does two things:

1. Into this folder (artwork/spectrum-v2, kept in the repository but not in any
   jar): the editable SVGs, the manifests, the validation records, Erin's READMEs
   and build scripts. Every PNG, at any size, can be rebuilt from these.
2. Into dframework-core's resources: only the PNG sizes DFramework uses, plus
   the double sizes for HiDPI screens, and the two manifests, which DIcons reads
   as its inventory.

The bundled sizes are the constants below; change them here and in DIcons
together.
"""

import shutil
import sys
from pathlib import Path

JEWEL_SIZES = [48, 64, 96, 128]      # the Outlook bar's 48, the same at 125% and 200% scaling, and big previews
FLAT_SIZES = [16, 24, 32, 48, 64]    # menus, headers and dialogs (16 to 32), and their doubles
THEMES = ["light", "dark"]

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
RESOURCES = REPO / "dframework-core/src/main/resources/com/dframework/core/icons"


def replace_dir(source: Path, target: Path) -> int:
    if target.exists():
        shutil.rmtree(target)
    shutil.copytree(source, target)
    return sum(1 for _ in target.rglob("*") if _.is_file())


def main(delivery: Path) -> None:
    flat = delivery / "DFramework_Spectrum_Icons_v2"
    jewels = delivery / "DFramework_Spectrum_Jewels_v2"
    for folder in (flat, jewels):
        if not (folder / "manifest.json").is_file():
            sys.exit(f"Not Erin's v2 delivery: {folder / 'manifest.json'} is missing")

    # 1. The library: sources only.
    for name, folder, script in (("flat", flat, "build_icons.py"), ("jewels", jewels, "build_jewels.py")):
        target = HERE / name
        target.mkdir(exist_ok=True)
        count = replace_dir(folder / "svg", target / "svg")
        for file in ("manifest.json", "validation.json", "README.md", script):
            shutil.copy2(folder / file, target / file)
        print(f"library {name}: {count} SVGs")
    previews = delivery / "make_spectrum_v2_previews.py"
    if previews.is_file():
        shutil.copy2(previews, HERE / previews.name)

    # 2. The runtime: the sizes DFramework draws, and the inventories.
    if (RESOURCES / "jewels").exists():
        shutil.rmtree(RESOURCES / "jewels")
    if (RESOURCES / "spectrum").exists():
        shutil.rmtree(RESOURCES / "spectrum")
    total = 0
    for size in JEWEL_SIZES:
        total += replace_dir(jewels / "png" / str(size), RESOURCES / "jewels" / str(size))
    for theme in THEMES:
        for size in FLAT_SIZES:
            total += replace_dir(flat / "png" / theme / str(size), RESOURCES / "spectrum" / theme / str(size))
    shutil.copy2(jewels / "manifest.json", RESOURCES / "jewels" / "manifest.json")
    shutil.copy2(flat / "manifest.json", RESOURCES / "spectrum" / "manifest.json")
    print(f"runtime: {total} PNGs into {RESOURCES.relative_to(REPO)}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(Path(sys.argv[1]).expanduser().resolve())
