# Artefact models

Put real models here to replace the built-in stand-ins. Name each file after its mesh key, for example `brooch.glb`. The game looks for `.glb`, then `.gltf`, then `.j3o`, and picks up changes the next time it starts.

Scale and origin don't matter: models are centred and resized automatically. Flat objects such as coins should face +Z, and tall ones should stand along +Y.

The soil on an uncleaned find is grown over the model itself, so new models need no extra textures or UVs for the restoration bench.

If a file can't be loaded, the game logs a warning and uses the stand-in.

| Mesh key | Used for |
| --- | --- |
| `coin` | All coins, from the Claudian as to the Victorian penny |
| `hobnail` | Boot hobnail |
| `nail` | Roman nail, fencing nail |
| `brooch` | Trumpet brooch |
| `strap` | Armour strap fitting |
| `potsherd` | Mended samian sherd |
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

Finds that share a key share a model. To give one its own, change its mesh key in `ArtefactCatalog`, for example from `coin` to `coin_aureus`.
