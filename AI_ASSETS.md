# AI-generated art assets

Every texture, model, icon, sound or other art asset in this repository that was made or changed with AI. Add an entry in the same commit as the asset. When an asset is replaced with hand-made art, keep the entry and fill in "Replaced".

## Record

| Asset | What it is | Made by | Date | Commit | How it was made | Replaced |
|---|---|---|---|---|---|---|
| `src/main/resources/assets/bakersbounty/textures/item/water_bowl_overlay.png` | The water in the Bowl of Water icon (16x16) | Claude Opus 5.6 | 2026-12-25 | `a733248` | Pixels placed by a script written by Claude, shaped to fit the vanilla bowl. No image generator was used. | No |
| `src/main/resources/assets/bakersbounty/models/item/water_bowl.json` | Item model for the Bowl of Water | Claude Opus 5.6 | 2026-12-25 | `a733248` | Written by Claude. Draws the overlay above on top of Minecraft's own bowl texture, which is not copied into this repository. | No |

## Origin not confirmed

These were added in commit `6e51493` (2026-05-31), which credits Claude Sonnet 4.6 as co-author. The history doesn't say whether that covers the art or only the code. Move each one to the record above, or delete it from this list, once someone who knows has confirmed it.

- `src/main/resources/assets/bakersbounty/textures/item/`: `sickle.png`, `wheat_sheaf.png`, `einkorn_sheaf.png`, `dry_wheat_sheaf.png`, `dry_einkorn_sheaf.png`
- `src/main/resources/assets/bakersbounty/textures/block/`: `wheat_stook.png`, `einkorn_stook.png`
- `src/main/resources/assets/bakersbounty/models/block/`: `wheat_stook.json`, `einkorn_stook.json` (both marked "Made with Blockbench")
- `RawAssetFiles/einkorn_stook.bbmodel`

The short item model files from that commit and from `90eb3ab` (same co-author) only point at a texture or block model, so they are not listed one by one.

## Everything else

As of 2026-12-25, the commits that added the remaining art carry no AI credit. That is all the history shows. It does not prove how the art was made.
