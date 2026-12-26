# Vestigo

A cosy first-person metal-detecting game set in a Welsh river meadow, below an earthwork inspired by Roman Caerleon. Sweep, listen and dig, then clean what you find at the restoration bench to fill your field journal. Sell what you can part with, then spend it on a finer detector or on a trench, drawn wherever you think something lies under the turf. When you are ready, shut the farm gate and let the year turn: the land stays yours, and the ground has something new to say.

Built with Java 21, [jMonkeyEngine](https://jmonkeyengine.org) 3.9 and Gradle. Every model, sound and texture is generated in code at start-up.

## Run

You need a JDK 21. Then:

| Windows | macOS / Linux |
| --- | --- |
| `.\gradlew.bat run` | `./gradlew run` |

Options go through `--args`:

```
.\gradlew.bat run --args="--fullscreen --no-headbob"
```

| Option | What it does |
| --- | --- |
| `--new` | Leaves your saved land behind and starts again somewhere new. The old save is kept as a backup |
| `--no-headbob` | Starts with a steady view |
| `--fullscreen` | Fills the screen |
| `--seed=1234` | Test run. The same land every time: hidden sites, clusters and what people there tended to lose. The log prints the seed of every run |
| `--season=2` | Test run. Another year on that land: the hidden sites stay put, but the ploughing turns up different finds, and everything standing there is that much older. Season 1 if left out |
| `--last-season` | Test run. This is the detectorist's last season, so the farm gate offers the handover straight away. Works with `--season` and `--seed` |
| `--show-finds` | Test run. An arrow over everything still buried, in the meadow and on the map, coloured by metal. The map also shows the whole plan of the buried land: walls red, floors yellow, roads grey, ditches blue, mosaics pink, hearths orange, kilns purple, ramparts green with a dark red stone front, fallen stones pale, and dots for small things in the topsoil (green), medieval (teal) and Roman (black) layers. `F3` hides and shows it all |

Test runs never load your save and never write to it.

## Saving

The game picks up where you left off. It saves after each find, each finished cleaning, each refill, each sale, each find you lay back, each page of the old notebook, each upgrade, each trench you pay for or fill in, each layer you finish, each thing you uncover in one, each time you make up your mind about a place and each new season, and when you quit. There is one save, `save.json` in a `.vestigo` folder in your home folder. It is plain text, and nothing in it is ever deleted:

- `--new` renames it to `save-backup-` and the time.
- If it is damaged, the game renames it to `save-damaged-` and the time, logs why, and starts new land.

To go back to an older save, close the game and rename that file to `save.json`.

Saves from earlier versions of the game load as they are, with their finds, purse, trenches and discoveries, and any upgrades you had. Trenches from before you could draw your own stay where they were, 4 x 3 m, and an unfinished one carries on with what the plan of the land holds there. An upgrade and its price are saved together, so you are never charged without getting it. A new season is written all at once, so quitting while the year turns leaves you in the old season or the new one, never between them. Handing on works the same way: until you have chosen who comes next, nothing has happened, and quitting puts you back in your last season with everything still in your satchel.

A save from before anyone grew old carries on as the first detectorist's life, with at least three more seasons after the one you are in.

A save from before the land had stories in it gains them. Things you had already cleaned or uncovered count as clues and are written up when it loads. Nothing new appears in soil you had already dug, so if you had dug a place out, whatever its story would have left there is not to be had.

Soil brushed off a find that isn't finished yet is not saved. Nor is a half-dug layer of a trench, though anything you took out of it is.

## Controls

| Input | Action |
| --- | --- |
| `W` `A` `S` `D`, mouse | Walk and look |
| `Shift` | Walk faster |
| Right mouse or `F` (hold) | Pinpoint: narrow the search and slow down |
| Left click or `E` | Dig |
| `R` | Refill the open hole or trench you are looking at |
| `V` (hold) | Let the present slip away, and see the valley as it was. Let go to come back |
| `B` | Head-bob on or off |
| `Tab` or `J` | Field journal, where you also sell your finds or lay them back |
| `Left` and `Right`, `A` and `D`, or a click on the paper | Turn the pages of the old notebook in the journal, or of the page about a place |
| `M` | Estate map (`M` or `Esc` closes it) |
| `L` on the map | Switch between ink and aerial survey |
| Mouse wheel, or right mouse (drag) on the map | Look closer, or slide the map |
| Left mouse (drag) on the aerial survey | Draw a trench. A click lays out one the size of the last |
| Drag a drawn trench, or its brass knob | Move it, or turn it (`Q` and `E` turn it too) |
| `E` at a trench | Start or carry on digging it |
| `E` at the bench | Sit down to clean your finds or improve your detector |
| `E` at the farm gate | End the season, if you say so when asked |
| `E` with something in your hands | Bury it where you are looking, or change your mind at the gate |
| Letters, `Backspace`, `Enter` | Write the last line in the notebook |
| `Esc` | Pause and free the mouse (`Q` then quits) |

At the restoration bench:

| Input | Action |
| --- | --- |
| Left mouse (hold and drag) | Brush the soil away |
| Right mouse (drag), or hold `Q` or `E` | Turn the find over |
| Mouse wheel | Look closer or further away |
| Click a row in the satchel | Put that find on the mat |
| Click **Your Detector** | See what can be fitted, and what it costs |
| `Space` or `Enter` | Next find, once this one is clean |
| `Esc` or `Tab` | Back to the field |

At a trench:

| Input | Action |
| --- | --- |
| Left mouse (hold and drag) | Trowel the soil away |
| `Esc` or `Tab` | Back to the field |

Finds come out of the ground caked in soil, and the journal only holds a first impression. At 90% clean the last of the soil drops off, and the journal gains the find's name, era, condition, value and history. You can leave a find half cleaned and come back to it.

Once a find is clean you can sell it from its page in the journal. Treasures ask twice. Fencing nails, linchpins and ring-pulls are scrap, and **Sell all scrap** clears every cleaned piece at once. A sold find keeps its journal page, its pin on the map and whatever it revealed about a site; only the thing itself is gone. The purse is at the foot of the journal, next to what your unsold finds are worth.

You can also give a find back. **Lay it back** on its page returns a clean, unsold find to the ground where it lay. The game asks first, because it is for good: nobody pays you, and it can't be sold or dug up again. Its page and its pin stay, marked as returned, and it still counts towards everything it told you.

When one of the rarest finds comes clean, listen. The birds stop for a few seconds.

A low buzz is iron, a warm chime is bronze or lead, and a bright ping is silver or gold. Centre the coil in pinpoint mode before you dig for a small, neat hole.

The ring on the ground under the coil brightens with the signal and takes the metal's colour: rust for iron, brass for bronze and lead, pale gold for silver and gold.

## Your detector

At the bench, **Your Detector** shows two parts you can improve. Each has two steps, fitted in order and bought once. The game asks before it takes your money, and what you fit stays with you from season to season.

| Part | First step | Second step | What it does |
| --- | --- | --- | --- |
| Coil | £140 | £240 | Hears finds from further off as you sweep: about 1.2 m from the coil, then 1.4 m, instead of 1.1 m |
| Pinpointer | £110 | £190 | Pinpointing tightens closer in. While you sweep, depth reads to 2 cm, then 1 cm, instead of 5 cm |

You can see each step on the detector: a broader coil, then a second brass ring; a depth gauge on the shaft, then a larger one with sights on the coil.

Upgrades only change what you hear and read. You dig from the same distance as before, and nothing in the ground needs one.

## The old notebook

There is a notebook in the bag with the detector, left by whoever had it before you. It sits at the top of the journal. The pages have been wet and stick together, so they come loose one at a time, always in the same order: the first time you do certain things, and each new season. A small red dot marks a page you haven't read.

After those pages come other people's. See [Handing on](#handing-on).

## Where to look

The seed decides how rich the land is, where things gather and what people there tended to lose. The season decides what has turned up this year. Any season may lack its treasures.

Most of the meadow is open field: stray losses and modern scrap. Older things gather where something once stood. Some of those places are plain to see: the cobbled gate road, the earthwork ditch, the barrack footings and the old field wall. One to three more lie hidden in the meadow, and only the turf gives them away. Grass grows paler over buried stone and greener over a filled-in ditch.

The estate map helps you piece them together. The aerial survey shows every bump in the ground, with marks where something might lie: sharp over shallow stone, soft and broken over anything deep or slight. Each find is pinned where you dug it up once you have cleaned it. Pins close to an old site begin to ink in its outline, and enough of them give it a name. Rest the cursor on a pin to see what it was.

## Trenches

On the aerial survey, drag out a trench wherever you like, from 1 x 1 m to 5 x 4 m. Its size and price show as you draw. Move it and turn it until it looks right, then pay and confirm, and pegs and string mark it in the meadow. A trench costs £30 and another £10 for every square metre, so 4 x 3 m comes to £150.

Some ground can't be dug: too near the stream, the bench, the gate, the fence, a tree or the standing wall, too steep, or within half a metre of a trench that is still open. The map says which. Anywhere else is allowed, open field included, where there may be nothing at all.

What lies there was settled long ago: the land has one plan of buried walls, floors, roads and ditches, the same every season. The survey's marks are a blurred view of that plan, within 30 cm of the real thing, and a trench is a small window cut into it. If a bump, a stone or a mark in the grass comes from something old, that something is under it. Stand at the edge and dig down through topsoil, a medieval layer and a Roman layer. The plough has mixed the topsoil, so an old thing turns up there now and then. Below it, deeper is older. Finds go into your satchel for cleaning like any others.

Some things turn up nowhere else:

- **Broken pots.** Pottery is silent to the detector, so only a trench can find it. A layer may hold several sherds of one pot. Finish the layer, clean every piece you found there, and the mended pot gets a page of its own in the journal. A few pieces may lie beyond the edge of the trench. Sherds can be sold like any find, and the pot's page stays.
- **Things left in place.** There may be part of a wall, a floor, a road or an old ditch, a mosaic, a hearth or a kiln, or the turf rampart of the fort with its stone front. Each comes into view as soon as you trowel down to its top, and stands while you dig round it. The plainer it shows on the surface, the sooner you reach it: footings that lift the turf start 10 to 20 cm down. Floors and hearths lie at the foot of their walls, and ditches are cut down from the old ground. A buried building has walls that meet at corners and rooms between them, a farmstead has a ditch around a roundhouse, and some trenches hold only clay. Whatever runs on past the edge of the trench does so in your drawing too. Dig next door and the same page shows both trenches together, and so does the map. Uncovering something adds that drawing to your journal and its shape to the map. It stays in the ground and can't be sold.

Small things gather by hearths, in ditches, along roads and at the gate. Hardly any lie inside a wall or under a floor. A ditch filled from the bottom up, Roman things first.

The journal shows how deep each trench find lay, on a small drawing of the trench's side with any wall, road or ditch it lay beside.

Anything already buried under a trench comes up at the depth it lay, so the detector stays quiet there. Open holes right beside a new trench are filled in for you.

Press `R` at the edge to fill a trench in, whenever you like. If it isn't finished the game asks first, and wants a second `R`. The soil you left stays as it was, and you can pay to dig there again, but what you took out is gone for good. Pegs you haven't dug between can be taken up the same way, and the money comes back. A finished trench can stay open to admire until the season ends.

## Seasons

A season lasts as long as you like. To end it, walk to the farm gate at the south end of the path, look over it and press `E`. The game asks first, and nothing happens until you agree. You can't go back to a season afterwards.

You get a page to look back on, then the plough, winter and spring go by, and you are back at the gate of the same meadow. A click or `Space` moves things along.

- **What stays:** your purse, journal, satchel, map, mended pots and everything you uncovered. The hidden sites are where they were.
- **What changes:** the ground holds new finds, and your old holes have grown over. What you didn't find last season is gone.
- **Finished trenches** are filled in. They leave a faint mark in the grass, and the detector works there again.
- **Unfinished trenches** stay open as you left them. Anything new under one comes up as you dig.

The journal shows the season on every page and keeps the page for each past season in which you found something. That page is written from your finds, so cleaning an old one later can still change it.

## Wondering about a place

Three places in every land have a question to them: the barracks, the fort gate, and one of the hidden places. Something happened there once, to ordinary people. The seed settles what, for good, and the game never tells you.

What they left is in the ground with everything else, mostly in the Roman layer: a line of boot nails by a door, a bowl broken in the middle of a room, a wall where there should be a way through. Where a thing lay and what lay beside it can matter more than what it is. There is more than anyone needs, and always something that seems to belong to another story.

- **A page appears** near the top of the journal once you have cleaned or uncovered something that raises the question. It has a drawing of the place as far as you know it, and a note for each clue in the order you came to it. A clue counts for good, even if you sell the find or lay it back.
- **When there is enough to go on**, the page asks what you think happened. You can think again whenever you like. Nothing marks an answer right or wrong, but a later clue may sit well with it, or badly.
- **Your answer stays with the place**: a line on the estate map in your handwriting, and something standing there when you hold `V`. It is what you believe, not what was so.

## Handing on

Nobody keeps the detector for ever. The years begin to tell in small ways, none of which make finding or cleaning things any harder. Then one year the light stays low and long, and the meadow is quieter.

That season lasts as long as you like, too. When you go to the farm gate, you are asked what you would like to leave:

1. **Choose one thing.** It can be a clean find you still have, or something of your own. Pottery isn't offered, because the detector could never find it again.
2. **Walk out and bury it** wherever feels right. Back at the gate you can choose again, or put it back and stay a while.
3. **Write one last line** in the notebook, or leave it blank.
4. **Choose who comes next.**

The new person starts the next season with everything you had: purse, journal, satchel, map, sites, detector parts and unfinished trenches. A find you left keeps its page and its pin, marked as left behind. The notebook gains a page about you, in your own handwriting, made from things that really happened.

Pages about places are handed on as well, in the handwriting of whoever wrote each note. If you never made up your mind, the next person can. If you did, they can leave your answer alone or think again.

What was left stays in the ground, whatever the seasons do. The detector stays quiet over it for a few years, then rings like it would for anything else. Its page says who left it, and what they wrote. It can be kept, laid back, or left again when your own time comes, but never sold.

The first writer left something too.

## The valley grows old

The land changes as well, too slowly to notice from one week to the next.

- **Trees.** Every few seasons an old one stands bare for a year, and then it is down. One lies where it fell at the edge of the farm; the others are sawn up beside their stumps. New shoots grow from the stump and become a tree again. Saplings come up along the hedges and through the bushes.
- **The field wall** sinks where it was weakest, and some of its stones stay in the grass. The hedge grows taller and thicker.
- **What people mend.** The farmer hangs a new gate now and then. The bench turns silver, and gains new planks, new legs and a patch or two.
- **The estate map** yellows and picks up creases. Each detectorist marks their finds in their own ink. On the aerial survey, a trench that has been filled in is only a faint mark.

None of it moves anything in the ground, and nothing new grows where you could have dug, over a hidden site, or across the paths. When a tree has gone, you can dig closer to where it stood. The past you see with `V` never ages.

Nothing here is saved. The game works it out from the seed and the season, so it is the same each time you come back.

## Seeing the past

Hold `V` in the meadow and the present slips away: the fence, the walls, the bench and your trenches fade, the mist comes down, and the valley is as it was in Roman times. Let go to return. You can walk about while you look, but not detect, dig or sit at the bench. The ground is today's ground, and what stands on it now, such as the field wall, still gets in your way.

It is built from what you have uncovered, and from nothing else:

- **Walls, floors, roads, ramparts, mosaics, hearths and kilns** rise exactly where a trench found them. A little of a wall seen is a pale, broken outline. See more of it, and it stands. A roof needs the walls on both sides of it, and a fire burns once its hearth is well known.
- **Cleaned Roman finds** leave something near where they lay. A hobnail brings back a strip of worn road, and a coin a table.
- **Sounds** come from the buildings that earned them: a fire, hammering, a distant horn.
- **What you think happened** at a place adds a thing or two beside the first clue that suggested it.

Until then there is only mist, older trees and wind. The vision never shows where something is still hidden, nor whether you guessed right, not even as a gap or a mark in the grass.

Now and then somebody may be standing at the edge of sight.

None of this is saved. The game works it out afresh from your finds, your discoveries and your answers.

## Tuning

| What | Where |
| --- | --- |
| Volumes: master, breeze, stream, birds, footsteps, digging, detector, brush, trowel, chimes, coins | Constants at the top of `game.audio.AudioState` |
| Volumes long ago: wind, fire, hammering, horn | `OLD_WIND`, `FIRESIDE`, `HAMMERS` and `HORNS` in `game.audio.AudioState` |
| How loud a rare find's memory is, and how long the birds stay quiet for it | `REMEMBERED`, `HUSH_SECONDS` and `BEFORE_MEMORY` in `game.audio.AudioState` |
| Which find remembers what | `game.audio.Memory` |
| The words in the old notebook, and how many blank leaves follow | `PAGES` and `BLANKS` in `game.notebook.Notebook` |
| How long between one loose page and the next | `BETWEEN` and `SETTLING` in `game.ui.NotebookState` |
| The questions, stories and clues about places, which story each clue goes with, and how everyone writes about them | `game.mystery.Tales` |
| How many clues it takes before the page asks what you think | `ENOUGH` in `game.mystery.Casebook` |
| What each story left behind, and where | `game.land.Traces`. This changes what is buried in existing land too |
| Light, mist and colour long ago, what rises from what, and what each find brings back | `AGE` in `game.past.RomanAge` |
| How long the past takes to come and go | `SLIPPING` and `RETURNING` in `game.past.VisionState` |
| How much must be seen before something stands firm | `solid` in `game.past.Seen`, `FIRM` and `MOSTLY` in `game.past.Vision` |
| How often somebody is there, how far off, and how faint | Constants at the top of `game.past.Glimpse` |
| How many seasons somebody has, and how early age may show | `FEWEST`, `MOST` and `EARLIEST_SIGN` in `game.people.People` |
| What age does to a brisk walk and to kneeling | `AGED` in `game.player.PlayerState`, `DOWN` and `UP` in `game.player.ExcavationState` |
| The light of a last season, and how quiet it is | `EVENING_DIR`, `EVENING_SUN`, `EVENING_SKY` and `EVENING_GROUND` in `game.world.Daylight`, `QUIET_BIRDS` and `QUIET_BREEZE` in `game.audio.AudioState` |
| How long a keepsake stays silent, and when it comes up more worn | `SILENT` and `LONG_AGO` in `game.people.Keepsakes` |
| What each detectorist may write about their time | `game.people.Voice` |
| Handwriting and ink | `game.ui.Hand` |
| How often a tree comes down, how long it lies, how fast new ones grow, and how many | `FIRST_FALL`, `BETWEEN_FALLS`, `LEFT_LYING`, `GROWING`, `BETWEEN_SAPLINGS`, `MOST_AT_EDGES` and `MOST_IN_BUSHES` in `game.world.Years` |
| How often the gate and the bench are mended, and how far the wall sinks | `FIRST_GATE`, `GATE_LASTS`, `FIRST_MEND`, `BETWEEN_MENDS`, `WALL_SINKS` and `WALL_HALF_LIFE` in `game.world.Years` |
| How quickly the hedge grows and the map yellows and creases | `overgrown`, `yellowed` and `creases` in `game.world.Years` |
| Head-bob strength | `HEAD_BOB` in `game.player.PlayerState` |
| Ground ring brightness | `RING_FAINT` and `RING_BRIGHT` in `game.player.DetectorState` |
| How long the turning of the year takes, and how near the gate to stand | `PICTURE`, `YEAR` and `REACH` in `game.season.SeasonState` |
| Cleaning pace | `BRUSH_RADIUS`, `BRUSH_STRENGTH` and `CLEAN_ENOUGH` in `game.bench.BenchState` |
| What each find is worth, and what counts as scrap | The entries and `SCRAP` in `game.artefact.ArtefactCatalog` |
| What each detector upgrade costs and does | `Part`, `SWEEP_REACH`, `COIL_RADIUS`, `FOCUS` and `DEPTH_STEP` in `game.player.Kit` |
| What a trench costs | `FEE` and `PER_SQUARE_METRE` in `game.trench.Trenches` |
| How small and large a trench may be, how steep the ground, and how near another | `SMALLEST`, `LONGEST`, `WIDEST`, `RISE`, `RISE_PER_METRE` and `BAULK` in `game.world.TrenchSites` |
| How fine the soil of a trench is | `CELL`, `FEWEST` and `MOST` in `game.world.TrenchWorks` |
| How thickly small finds lie in each layer | `FIND_GRID` in `game.land.Planner` |
| How often layers hold a broken pot, how many sherds, and how far they spread | `POT_GRID`, `POTTERY_CHANCE`, `FEWEST_SHERDS`, `MOST_SHERDS` and `STREWN` in `game.land.Planner` |
| How often places have floors, mosaics, hearths, kilns and paving | The chances at the top of `game.land.Planner`. This changes what is buried in existing land too; anything already uncovered stays |
| How deep each kind of thing lies | The depths in `game.land.Planner`, from `OLD_GROUND` down |
| How finds gather, and how many old things the plough drags up | `GATHERS`, `WITHIN_REACH`, `DRAGGED_UP` and `DRAGGED_FROM_ROME` in `game.land.Planner` |
| How strongly and how softly buried things show on the aerial survey | `strength` and `softness` in `game.ui.EstateMap` |
| The pots, and what a sherd is worth | The `pot` entries in `game.artefact.ArtefactCatalog` |
| Size, height and story of what stays in the ground | `game.artefact.Feature` |
| Trowelling pace | `TROWEL_RADIUS`, `TROWEL_STRENGTH` and `CLEAR_ENOUGH` in `game.trench.TrenchState` |
| Which eras belong to each layer | `game.trench.Layer` |
| Soil colours and how deep each layer goes | `STRATA` and `LAYER_DEPTH` in `game.world.TrenchWorks` |
| How each condition looks and what it does to the price | `game.artefact.ConditionGrade` |
| Colours of verdigris, rust and tarnish, and how often each condition turns up | `game.artefact.Surface` |
| How much is buried, how often treasures occur, how far each zone leans old or modern | `usualDensity`, `ANOMALY_DENSITY`, `TREASURE_CHANCE` and `ageBias` in `game.artefact.BurialField` |
| How close a find must be to count towards a site, and how many name it | `NEARBY` and `NAMED_AT` in `game.ui.EstateMap` |
| Kinds and sizes of hidden site | `Kind` in `game.world.Anomaly` |
| How strongly hidden sites show in the turf | `zones.trace` in `height`, `grassHeight` and `grassTint` in `game.world.Valley` |
| Where the bench stands | `BENCH` and `BENCH_YAW` in `game.world.Valley` |

## Adding real 3D models

Drop a `.glb` into `assets/models/`, named after its mesh key, such as `bow_brooch.glb`. No code changes are needed: size, soil, condition and the cleaning view fit themselves to whatever model is there. See [assets/models/README.md](assets/models/README.md) for the names and export settings.

## Code map

| Package | What lives there |
| --- | --- |
| `game` | Entry point, start-up order, pause, journal, map, trench and season modes, the current session (`GameSession.nextSeason` turns the year), testing arrows |
| `game.world` | `Valley` (the shape of the land), `SurveyZones` (open field or anomaly, by position), terrain, grass, trees, props, the workbench, water, sky, light, craters, `TrenchSite` (where a trench lies and how large it is), `TrenchSites` (where the ground allows one, and why not), `TrenchWorks` (its pegs, sides and soil, and what stands in it), `Years` (what the seed and season have done to trees, wall, hedge, gate and bench; `PropBuilder` and `Workbench` build it), `Clip` (keeps what is laid bare inside its own trench), and for the past `Air` (its light and mist), `Trodden` (ground worn bare then) and `OldTurf` (grass that gives nothing away) |
| `game.player` | Walking, the detector rig and its signal model, `Kit` (upgrades: prices, effects, what is fitted), digging |
| `game.artefact` | Artefact definitions and catalogue, `BurialField` (what the seed and season bury, and where), find log and purse, `AssetRegistry`, condition and patina, `Vessel` (pots that come in pieces), `Feature` (what stays in the ground), `Pots` and `Footings` (their stand-in models) |
| `game.bench` | The restoration bench: its camera, brushing, how much soil is left, and buying upgrades |
| `game.land` | `LandPlan` (everything buried in this land for good, by seed: where, how deep and how old, with nothing about how it looks), `Planner` (lays it out), `Traces` (picks the true story of three places and buries what it left, after everything else and without moving any of it), `Part` (a wall, floor, road, ditch, rampart or hearth) and `Deposit` (a small find or sherd) |
| `game.trench` | `Trenches` (the price, who owns what lies in one, what has come out or been seen, which pots are whole), `Layer`, and `TrenchState` (the digging view) |
| `game.season` | `SeasonState`: the farm gate, and the steps from one season to the next. `HandoverState`: a last season, from choosing what to leave to choosing who comes next. Nothing changes until its final step, `GameSession.handOn` |
| `game.people` | `People` (everyone who has had the detector, how long each has, and how age shows as a `Sign`), `Person`, `Voice` (how each kind of person writes), `Keepsakes` (what was left in the ground on purpose, apart from the season's burials, and when the detector can hear it) and `Keepsake` |
| `game.past` | Seeing the past. `Vision` decides what stands where, from discoveries and cleaned finds alone. `RomanAge` holds everything that is Roman about it, as data: another era is another `Age`. `PastScene` draws it, `StandIns` are its built-in models, `Glimpse` is the figure, and `VisionState` listens for `V` |
| `game.mystery` | Wondering about a place. `Tales` holds every question, answer and clue as data (`Riddle`, `Answer`, `Clue`), and `Casebook` keeps the pages: which clues have turned up, who noted them, and what somebody thinks. It never looks up which story is true |
| `game.notebook` | `Notebook`: the old notebook's words, which pages are loose, and what loosens them |
| `game.audio` | Sound synthesis and playback, and `Memory` (what the rarest finds sound like) |
| `game.save` | The save file: its contents (`SaveGame`), safe writing and backups (`SaveSlot`), restoring and saving a visit (`SaveState`) |
| `game.ui` | HUD, find cards, field journal, estate map (`MapState` opens it and lets you draw trenches on it, `EstateMap` draws it), `FeatureSketch` (drawings of what stays in the ground, from above and in the trench's side), `SeasonPage` (looking back on a season), `SeasonArt` (the three pictures), the old notebook (`NotebookState` picks the moment for a page, `NotebookPage` draws it, `Hand` is whose writing it is in), `MysteryPage` (the page about a place), `Memoir` (picks what a detectorist writes about their time) and `PlainWords` (what they call things), bench, trench, season and handover panels |

Shaders are in `src/main/resources/Shaders`. To add a new kind of find, add one entry to `ArtefactCatalog`.
