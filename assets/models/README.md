# Artefact models

Drop a `.glb` in this folder with the right name, start the game, and it replaces the built-in stand-in. No code changes are needed. To change a model that is already here, replace the file.

## Finds

All of these are here except `key`.

| Name | Used for | Which way it should face |
| --- | --- | --- |
| `claudius_as`, `hadrian_sestertius`, `tetricus_radiate`, `constantine_follis` | The bronze Roman coins | Standing on its edge, portrait to the front |
| `vespasian_coin` | His silver denarius and gold aureus | The same |
| `long_cross_penny`, `bun_penny` | The medieval and Victorian pennies | The same |
| `hobnail` | Boot hobnail | Upright, head at the top |
| `iron_nail` | Roman and fencing nails | Upright, head at the top |
| `bronze_ring` | Plain finger ring | Upright, bezel at the top, looking through the hole from the front |
| `bow_brooch` | Trumpet brooch | Upright, head at the top, bow to the front |
| `strap` | Armour strap fitting | Upright, best side to the front |
| `samian_sherd` | Mended sherd | Upright, decorated side to the front |
| `key` | Ring-key | Upright, looking through the ring from the front |
| `spoon` | Roman spoon | Upright, bowl at the top |
| `spearhead` | Iron spearhead | Upright, point at the top |
| `gem_ring` | Gold ring with engraved gem | Upright, gem to the front |
| `eagle` | Silver eagle mount | Upright, facing the front |
| `buckle` | Medieval buckle | Upright, best side to the front |
| `whorl` | Lead spindle whorl | On its edge, looking through the hole from the front |
| `ball`, `bell`, `thimble` | Musket ball, crotal bell, thimble | Upright |
| `horseshoe`, `linchpin`, `ringpull` | Horseshoe, tractor linchpin, ring-pull | Upright, best side to the front |

"Front" is the side you see in Tripo's front view: +Z in the file, with +Y up. If one comes out facing the wrong way, turn it in Blender and export it again. A wrong angle does no harm in the game, because the player can turn the find on the bench.

## Exporting from Tripo

1. Choose **Smart Mesh** or another low-poly option. Aim for 5,000 to 20,000 triangles.
2. Keep the PBR textures on. 1K or 2K is plenty.
3. Export as **GLB**, not GLTF, so the textures travel inside the file.
4. Rename the file exactly as in the table, in lower case, and put it here.

Model things clean and in good condition. The game adds soil, verdigris, rust and wear itself, and a texture that is already corroded will look corroded twice.

## What the game does for you

- **Size and centre:** any scale and any origin will do. Each model is centred and resized to its real-world size.
- **Condition:** each find is pristine, worn, corroded or heavily encrusted, and its surface shows it. One model gives many different finds.
- **Metal:** `vespasian_coin` is used for a silver coin and a gold one. The game keeps the light and dark of your texture and recolours it for each metal.
- **Parts made of something else:** a part ages by the end of its name. `rivet` is lead, `fittings` is bronze and `pea` is iron. `gem` and `horn` don't age. Every other part ages like the find itself.
- **Missing pieces:** models without a material, normals or texture coordinates still work. Lights, cameras and animation are ignored.
- **Broken files:** the game logs why it skipped the file and uses the stand-in.

## Checking that it worked

The game logs one line as it starts:

```
Artefact models: 33 loaded from assets/models (ball, bell, bow_brooch, ...), 64 procedural
```

A file with a name the game doesn't know is listed in a warning.

## Things people leave behind

Each detectorist leaves one thing in the ground on purpose. These are the ones that aren't finds. All five are here.

| Name | Used for |
| --- | --- |
| `plain_ring` | A plain ring, worn thin on one side |
| `pocket_knife` | A folding knife with two blades, closed |
| `tobacco_tin` | A hinged tobacco tin, closed |
| `flask_cup` | The cup from the top of a flask |
| `flat_tin` | The flat tin the notebook's first writer left, closed |

## Pottery

Each pot has one model for the whole vessel and one for each of its eight pieces: `_sherd_0` is the base, `1` to `3` the body and `4` to `7` the rim.

| Whole pot | Pieces |
| --- | --- |
| `samian_bowl` | `samian_bowl_sherd_0` to `samian_bowl_sherd_7` |
| `cooking_jar` | `cooking_jar_sherd_0` to `cooking_jar_sherd_7` |
| `green_jug` | `green_jug_sherd_0` to `green_jug_sherd_7` |
| `slipware_dish` | `slipware_dish_sherd_0` to `slipware_dish_sherd_7` |

The built-in pots are mended from the very pieces you found, with plaster in the gaps. A model of your own for the whole pot replaces that and always looks complete.

## Things that stay in the ground

Model these lying flat as they would in the ground, with +Y up and the long side along X. The game never soils or ages them. `mosaic`, `hearth` and `kiln` are here.

| Name | Used for | Real size |
| --- | --- | --- |
| `mosaic` | Mosaic panel | 2.2 x 1.7 m |
| `hearth` | Tiled hearth | 1.4 x 1.2 m |
| `kiln` | Keyhole kiln, flue towards +X | 2.0 x 1.2 m |
| `wall_footing` | Foot of a wall, laid end to end | 3.7 x 0.7 m |
| `floor` | One square of stone floor, laid side by side | 1 x 1 m |
| `road` | One square of cobbled road, laid side by side | 1 x 1 m |
| `rampart_facing` | Stone front of the rampart, laid end to end | 1.8 x 0.72 m |

The last four are repeated to fill walls, floors and roads of any size, stretched a little to fit, so keep their edges plain and straight.

## The valley long ago

These stand in the vision you see while holding `V`. Model them upright, with +Y up, the foot at the bottom and the length along X. The game sets the size and centre, and fades them in and out itself.

Pieces of a building are laid end to end and stretched to fit exactly, so keep their ends plain and straight:

| Name | Used for | Length x height x depth |
| --- | --- | --- |
| `roman_wall`, `roman_window`, `roman_doorway` | One bay of a limewashed wall | 1.25 x 2.5 x 0.56 m |
| `roman_gable` | The triangle at the end of a tiled roof, ridge along X | 0.34 x 2.4 x 9 m |
| `roman_tile_roof` | One bay of roof, both slopes, ridge along X | 1.25 x 2.5 x 9.4 m |
| `roman_wattle_wall` | One bay of a timber and daub wall | 1.1 x 1.8 x 0.3 m |
| `roman_wattle_gable` | The triangle at the end of a thatched roof | 0.2 x 2.2 x 3.6 m |
| `roman_thatch_roof` | One bay of thatch, both slopes, ridge along X | 1.1 x 2.4 x 4.2 m |
| `roman_thatch_cone` | The whole roof of a roundhouse | 7.6 x 3.9 x 7.6 m |
| `roman_tower_wall` | One bay of a gate tower | 1.2 x 4.6 x 0.72 m |
| `roman_field_wall` | One length of drystone wall | 1.3 x 1.05 x 0.58 m |
| `roman_hurdle` | One woven hurdle | 1.4 x 1.05 x 0.12 m |
| `roman_rampart_face` | One length of the rampart's stone front | 1.9 x 3.1 x 0.72 m |
| `roman_rampart` | One length of the turf bank behind it | 1.9 x 1.75 x 3.3 m |

The rest stand alone and keep their proportions:

| Name | Used for | Longest side |
| --- | --- | --- |
| `roman_hearth` | Hearth with a pot over it. The game adds the flames | 1.4 m |
| `roman_kiln` | Kiln, mouth towards +X. The game adds the flames | 2.1 m |
| `roman_cloak` | Cloak on a peg | 1.75 m |
| `roman_table` | Table | 1.3 m |
| `roman_bowl` | Bowl | 0.46 m |
| `roman_chest` | Chest | 0.85 m |
| `roman_spears` | Spears and a shield, stacked | 2.1 m |
| `roman_timber` | Timber being worked | 1.9 m |
| `roman_figure` | Somebody in a hooded cloak, with no face | 1.7 m |

Mosaics, floors and roads use the models in the section above.

## Sharing models

Finds that share a name share a model. To give a find its own, change its mesh key in `ArtefactCatalog`, for example from `roman_coin` to `sestertius`. For each name the game tries `.glb`, then `.gltf`, then `.j3o`.
