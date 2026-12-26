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
Artefact models: 1 loaded from assets/models (roman_coin), 20 procedural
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

Finds that share a name share a model. To give a find its own, change its mesh key in `ArtefactCatalog`, for example from `roman_coin` to `aureus`. For each name the game tries `.glb`, then `.gltf`, then `.j3o`.
