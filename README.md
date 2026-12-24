# Vestigo

A cosy first-person metal-detecting game set in a Welsh river meadow, below an earthwork inspired by Roman Caerleon. Sweep, listen, dig, and fill your field journal with 40 finds.

Built with Java 21, [jMonkeyEngine](https://jmonkeyengine.org) 3.9 and Gradle. Every model, sound and texture is generated in code at start-up.

## Run

You need a JDK 21. Then:

| Windows | macOS / Linux |
| --- | --- |
| `.\gradlew.bat run` | `./gradlew run` |

Options go through `--args`:

```
.\gradlew.bat run --args="--fullscreen --seed=1234"
```

`--seed` buries the same finds in the same places every time. Without it, each run is different. `--no-headbob` starts with a steady view.

## Controls

| Input | Action |
| --- | --- |
| `W` `A` `S` `D`, mouse | Walk and look |
| `Shift` | Walk faster |
| Right mouse or `F` (hold) | Pinpoint: narrow the search and slow down |
| Left click or `E` | Dig |
| `R` | Refill the open hole you are looking at |
| `B` | Head-bob on or off |
| `Tab` or `J` | Field journal |
| `Esc` | Pause and free the mouse (`Q` then quits) |

A low buzz is iron, a warm chime is bronze or lead, and a bright ping is silver or gold. Centre the coil in pinpoint mode before you dig for a small, neat hole.

The ring on the ground under the coil brightens with the signal and takes the metal's colour: rust for iron, brass for bronze and lead, pale gold for silver and gold.

## Tuning

| What | Where |
| --- | --- |
| Volumes: master, breeze, stream, birds, footsteps, digging, detector | Constants at the top of `game.audio.AudioState` |
| Head-bob strength | `HEAD_BOB` in `game.player.PlayerState` |
| Ground ring brightness | `RING_FAINT` and `RING_BRIGHT` in `game.player.DetectorState` |

## Adding real 3D models

Drop a file into `assets/models/`, named after its mesh key. No code changes are needed. See [assets/models/README.md](assets/models/README.md) for the keys.

## Code map

| Package | What lives there |
| --- | --- |
| `game` | Entry point, start-up order, pause and journal modes, the current session |
| `game.world` | `Valley` (the shape of the land), terrain, grass, trees, props, water, sky, light, craters |
| `game.player` | Walking, the detector rig and its signal model, digging |
| `game.artefact` | Artefact definitions and catalogue, burial clusters, find log, `AssetRegistry` |
| `game.audio` | Sound synthesis and playback |
| `game.ui` | HUD, find cards, field journal |

Shaders are in `src/main/resources/Shaders`. To add a new kind of find, add one entry to `ArtefactCatalog`.
