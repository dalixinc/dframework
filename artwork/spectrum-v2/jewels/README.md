# DFramework Spectrum Jewels v2

Original artwork by Erin, Artistic Director, Image 7 Synthetics. Created for DFramework.

## Contents

34 identities (22 original, 12 new), four glass colours, six native PNG sizes (48, 64, 96, 128, 256, 512). Every colour has an editable standalone SVG. The 34 plain filenames are aliases of their home colours. All 22 v1 plain SVGs and PNGs are byte-identical to the originals. Original artwork folders are untouched.

New modules: port-watch, certificate-inspector, d-server, os-commander, hacking-tools, applet-builder, settings, backup, log-call, open-call, my-calls, time-sheet. Applet Builder was refined after the priority delivery to distinguish it more clearly from Showcase; use the final v2 assets in preference to the priority pack.

## Naming and integration

- `png/48/dns-dig-ruby.png`, `svg/dns-dig-ruby.svg` (colour suffix always last).
- `png/48/dns-dig.png` is the home-colour alias. All 34 IDs have plain aliases at every size and in SVG.
- Palette: cyan #22C9E8, amber #F5C542, emerald #48C774, ruby #F04450.
- The original rim, bevel, radial gradient and curved reflection are retained. The original symbol group and its side gradient are identical across all four colours for a given identity, including the multicolour brand symbols. The symbol's home-colour ink remains fixed; only the surrounding jewel changes.
- For the Outlook bar, use the 48 px files; optionally package 96/128 for HiDPI. Keep the large artwork library outside the runtime if desired.
- Copy the desired assets into the existing DFramework resource layout. The jewel and flat directories must remain separate (they share IDs). No Java source was changed; DIcons/SwingIcons/FxIcons integration is for Claudelet.
- `manifest.json` includes all identities, home colour, colours and state. `validation.json` records checks.

## Review

`previews/colour-matrix-light.png` and `colour-matrix-dark.png`: all 34 identities, one row each, four colours. `outlook-48-light.png` and `outlook-48-dark.png`: all 136 variants at actual 48 px. `home-colours.png`: all 22 original and 12 new identities together. `colour-sampler.png`: compact sample.

## Rebuild

Python 3, CairoSVG, Pillow. Run `python build_jewels.py` from any directory. The builder includes the original vector geometry and v2 additions, and generates all SVG/PNG files and the manifest in this directory. PNG byte encoding may vary with Cairo version. Previews are generated separately by `make_spectrum_v2_previews.py` in the combined delivery.

## Further utility apps (Part D, suggestions only)

Not included as production assets or manifest entries pending Dale's approval: release-runner (Release Runner), log-viewer (Log Lens), service-health (Service Health), data-explorer (Data Explorer), runbook-browser (Runbook Browser), deployment (Deployment), startup-manager (Startup Manager), disk-map (Disk Map), package-desk (Package Desk), jvm-inspector (JVM Inspector), plugin-manager (Plugin Manager). Recommended first tranche: Log Lens, Service Health, JVM Inspector and Package Desk.

All art is original. No external assets, embedded images, fonts or network dependencies in SVGs. No live DFramework integration was tested in this delivery.
