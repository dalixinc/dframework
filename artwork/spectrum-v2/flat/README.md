# DFramework Spectrum Collection v2

Original artwork by Erin, Artistic Director, Image 7 Synthetics. Created for DFramework.

## Contents

93 identities (51 original, 42 new), each in four accent colours, two themes and seven PNG sizes (16, 24, 32, 48, 64, 96, 128). 11 new module icons plus 31 generic utility icons. Settings already existed and is retained. All 51 v1 plain SVGs and PNGs are byte-identical to the originals.

Dale's addendum supersedes the original brief's flat-colour restriction. This is a complete standalone superset, not just a delta. Each identity also has an unsuffixed default in both themes, using the original Spectrum palette rather than forcing a single accent. All original plain IDs continue to work. New plain IDs use their original multicolour/default artwork. The four suffixed variants change the accent hue, preserving neutral theme colours and geometry. Where an icon used several colours, secondary accents are lighter/darker shades of the chosen hue to preserve distinctions. The dark theme uses the brighter original v1 accent equivalents for contrast.

## Naming and integration

- `png/dark/16/save-ruby.png`, `svg/light/os-commander-emerald.svg`.
- `png/dark/16/save.png` remains the original default, not necessarily an alias of one single-colour version.
- `cyan`, `amber`, `emerald`, `ruby` are the only suffixes. The light-theme palette is cyan #22C9E8, amber #F5C542, emerald #48C774, ruby #F04450.
- For menus/command palette, use 16 px; use 32/48 etc for larger/HiDPI controls. Choose theme explicitly. The framework can append the colour suffix to an existing ID, or omit it for the default. Keep flat and jewel resources in separate folders.
- `manifest.json` contains all 93 identities and their states, not just the new ones, because all now have colour variants. The original 32-unit geometry and nominal two-unit stroke are retained. Existing exceptions to stroke width remain; small details may use thinner lines.
- For semantic status indicators, prefer conventional default colours (success green, warning amber, error red) or retain labels/shape cues. Colour variants are optional styling, not a replacement for meaning.
- Applet Builder was refined after the priority delivery; use final v2 files in preference to the priority pack.
- No changes to DFramework source code. Actual DIcons/SwingIcons/FxIcons integration and theme switching remain for Claudelet to test.

## Review

`previews/new-icons-32-light.png` and `new-icons-32-dark.png`: 42 new identities grouped by category, all four colours at 32 px. `all-icons-16-light.png` and `all-icons-16-dark.png`: all 93 identities in four colours at native 16 px. `new-utility-overview.png`: compact default-colour overview.

## Rebuild

Python 3, CairoSVG, Pillow. Run `python build_icons.py` from any directory. The builder contains the original geometry and all v2 additions and renders the SVGs/PNGs and manifest. PNG byte encoding may vary with Cairo version. Previews are generated separately by `make_spectrum_v2_previews.py` in the combined delivery.

All art is original. SVGs are standalone and contain no external assets, embedded images or fonts. `validation.json` records the checks. The Part D future utilities are suggestions only (see jewel README); no unapproved icons have been added.
