# Artefact models

Drop a `.glb` in this folder with the right name, start the game, and it replaces the built-in stand-in. No code changes are needed.

## The first five

| File name | What to model | Which way it should face |
| --- | --- | --- |
| `roman_coin.glb` | A Roman coin, such as a denarius or bronze follis | Standing on its edge, portrait to the front |
| `bow_brooch.glb` | A Celtic or Roman cloak pin | Upright, head at the top, bow to the front |
| `bronze_ring.glb` | A plain, weathered finger ring | Upright, bezel at the top, looking through the hole from the front |
| `iron_nail.glb` | A rusted, square-shanked nail | Upright, head at the top |
| `samian_sherd.glb` | A decorated shard of red pottery | Upright, decorated side to the front |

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
- **Metal:** `roman_coin` is used for bronze, silver and gold coins. The game keeps the light and dark of your texture and recolours it for each metal.
- **Missing pieces:** models without a material, normals or texture coordinates still work. Lights, cameras and animation are ignored.
- **Broken files:** the game logs why it skipped the file and uses the stand-in.

## Checking that it worked

The game logs one line as it starts:

```
Artefact models: 1 loaded from assets/models (roman_coin), 60 procedural
```

A file with a name the game doesn't know is listed in a warning.

## Every other name

These work the same way.

| Name | Used for |
| --- | --- |
| `coin` | Medieval and Victorian pennies |
| `hobnail` | Boot hobnail |
| `strap` | Armour strap fitting |
| `key` | Ring-key |
| `spoon` | Roman spoon |
| `spearhead` | Iron spearhead |
| `gem_ring` | Gold ring with engraved gem |
| `eagle` | Silver eagle mount |
| `buckle` | Medieval buckle |
| `whorl` | Lead spindle whorl |
| `ball` | Musket ball |
| `bell` | Crotal bell |
| `thimble` | Thimble |
| `horseshoe` | Horseshoe |
| `linchpin` | Tractor linchpin |
| `ringpull` | Ring-pull |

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

Model these lying flat as they would in the ground, with +Y up and the long side along X. The game never soils or ages them.

| Name | Used for | Real size |
| --- | --- | --- |
| `mosaic` | Mosaic panel | 2.2 x 1.7 m |
| `hearth` | Tiled hearth | 1.4 x 1.2 m |
| `kiln` | Keyhole kiln, flue towards +X | 2.0 x 1.2 m |
| `wall_footing` | Foot of a wall, laid end to end | 3.7 x 0.7 m |
| `floor` | One square of stone floor, laid side by side | 1 x 1 m |
| `road` | One square of cobbled road, laid side by side | 1 x 1 m |

The last three are repeated to fill walls, floors and roads of any size, stretched a little to fit, so keep their edges plain and straight.

## Sharing models

Finds that share a name share a model. To give a find its own, change its mesh key in `ArtefactCatalog`, for example from `roman_coin` to `aureus`. For each name the game tries `.glb`, then `.gltf`, then `.j3o`.
