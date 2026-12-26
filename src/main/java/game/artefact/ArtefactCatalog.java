package game.artefact;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

import static game.artefact.FindSpot.BOUNDARY;
import static game.artefact.FindSpot.EARTHWORK;
import static game.artefact.FindSpot.FORD;
import static game.artefact.FindSpot.MEADOW;
import static game.artefact.FindSpot.OLD_WALL;
import static game.artefact.MaterialClass.BRONZE;
import static game.artefact.MaterialClass.GOLD;
import static game.artefact.MaterialClass.IRON;
import static game.artefact.MaterialClass.LEAD;
import static game.artefact.MaterialClass.SILVER;
import static game.artefact.Rarity.COMMON;
import static game.artefact.Rarity.RARE;
import static game.artefact.Rarity.TREASURE;
import static game.artefact.Rarity.UNCOMMON;

/** The pool of losses for a river meadow below a legionary fortress much like Isca (Caerleon). */
public final class ArtefactCatalog {
    /** Finds that look unlike what the detector hears: a lead rivet in a red pot, a tin-bright ring-pull. */
    private static final Map<String, Surface> LOOKS = Map.of("samian_rivet", Surface.CERAMIC, "ring_pull", Surface.ALUMINIUM,
            "kept_cup", Surface.ALUMINIUM, "flat_tin", Surface.ALUMINIUM);

    /** What somebody might leave of their own, in the order they are offered. */
    public static final List<String> OWN = List.of("kept_ring", "kept_knife", "kept_tin", "kept_cup");
    /** What the first writer of the notebook left. */
    public static final String FLAT_TIN = "flat_tin";

    /** Nobody's treasure, but the scrap dealer takes it. */
    private static final Set<String> SCRAP = Set.of("fence_nail", "tractor_pin", "ring_pull");

    private final List<ArtefactDefinition> all = new ArrayList<>();
    private final List<Vessel> vessels = new ArrayList<>();
    /** Kept apart from everything else: nothing here is ever drawn for the season's burials. */
    private final List<ArtefactDefinition> sherds = new ArrayList<>();
    /** People's own things, only ever in the ground because somebody put them there. */
    private final List<ArtefactDefinition> keepsakes = new ArrayList<>();

    public ArtefactCatalog() {
        // Roman
        add("hobnail", "Hobnail from a Soldier's Boot", "Rusty Stud?", "stud", 4, Era.ROMAN, IRON, 14, COMMON, 2,
                "Army boots were studded with dozens of these, and they worked loose on every march. A scatter of them "
                        + "can trace a vanished road. Perhaps somebody came home with a click missing from their step.",
                "hobnail", 0.03f, EARTHWORK, OLD_WALL);
        add("roman_nail", "Hand-forged Roman Nail", "Bent Iron Spike?", "spike", 12, Era.ROMAN, IRON, 11, COMMON, 1,
                "A smith hammered this square shank by hand, then reached for the next one. Timber barracks swallowed "
                        + "them by the thousand. The bend may be from somebody levering it out again, or from somebody who missed.",
                "iron_nail", 0.07f, EARTHWORK, MEADOW);
        add("claudian_as", "Copper As of Claudius", "Encrusted Coin?", "disc", 9, Era.ROMAN, BRONZE, 66, COMMON, 18,
                "Small change, and many in Britain are local copies. Writing on a tavern wall in Pompeii offers a drink "
                        + "for one as, and a better one for two. Perhaps somebody here reached for theirs and went thirsty.",
                "claudius_as", 0.036f, EARTHWORK, OLD_WALL, FORD, MEADOW);
        add("sestertius", "Sestertius of Hadrian", "Heavy Green Disc?", "disc", 24, Era.ROMAN, BRONZE, 74, UNCOMMON, 60,
                "Hadrian came to Britain in AD 122, and people still talk about his Wall. Nobody talks about whoever "
                        + "dropped this. It is a big, heavy coin, though, so perhaps they noticed before the day was out.",
                "hadrian_sestertius", 0.046f, EARTHWORK, MEADOW);
        add("radiate", "Radiate of the Gallic Empire", "Tiny Crusty Coin?", "disc", 3, Era.ROMAN, BRONZE, 58, COMMON, 9,
                "From the troubled 270s, when Britain answered to breakaway emperors in Gaul and the silver in the coins "
                        + "had all but vanished. Whoever dropped this one may have watched it roll away and not bothered to bend "
                        + "down.",
                "tetricus_radiate", 0.030f, EARTHWORK, OLD_WALL, MEADOW);
        add("follis", "Follis of Constantine", "Small Brown Disc?", "disc", 4, Era.ROMAN, BRONZE, 60, COMMON, 14,
                "The army hailed Constantine emperor at York in AD 306, and soon his face was in purses everywhere. "
                        + "Perhaps whoever lost this one was thinking less about emperors than about supper.",
                "constantine_follis", 0.034f, EARTHWORK, OLD_WALL, FORD);
        add("bronze_ring", "Bronze Finger Ring", "Small Green Hoop?", "small hoop", 5, Era.ROMAN, BRONZE, 57, COMMON, 22,
                "Gold rings were for the well-to-do. Everyone else wore bronze, and put up with a green finger. Somebody "
                        + "put up with it for this one, perhaps because of who had given it to them.",
                "bronze_ring", 0.035f, EARTHWORK, OLD_WALL, FORD, MEADOW);
        add("trumpet_brooch", "Trumpet Brooch", "Curved Bronze Pin?", "curved pin", 14, Era.ROMAN, BRONZE, 63, UNCOMMON, 85,
                "This pinned a heavy cloak at the shoulder, and the trumpet-headed style turns up often in Wales. Perhaps "
                        + "somebody set out wrapped up warm, and walked home holding the cloak shut by hand. In the rain, very "
                        + "likely.",
                "bow_brooch", 0.08f, EARTHWORK, OLD_WALL, MEADOW);
        add("armour_hinge", "Armour Strap Fitting", "Bent Bronze Strap?", "bent strap", 10, Era.ROMAN, BRONZE, 61, UNCOMMON, 45,
                "Part of a legionary's plate armour. These thin fittings snapped so often that they turn up on nearly "
                        + "every army site. Perhaps one soldier stood very still at the next inspection, held together with string.",
                "strap", 0.07f, EARTHWORK);
        add("samian_rivet", "Mended Samian Sherd", "Red Pottery, Grey Lump?", "lump on a sherd", 35, Era.ROMAN, LEAD, 55, UNCOMMON, 20,
                "Glossy red tableware from Gaul. Pottery is silent to a detector, but somebody loved this bowl enough to "
                        + "mend it with a lead rivet.",
                "samian_sherd", 0.10f, EARTHWORK, OLD_WALL, MEADOW);
        add("ring_key", "Bronze Ring-key", "Odd Knobbly Ring?", "knobbly ring", 11, Era.ROMAN, BRONZE, 68, UNCOMMON, 70,
                "With no pockets to keep it in, the key to a strongbox was worn on the finger. Perhaps somebody stood "
                        + "over the box that evening, considering the hammer.",
                "key", 0.045f, EARTHWORK, OLD_WALL);
        add("cochlear", "Roman Spoon", "Thin Bronze Handle?", "thin rod", 16, Era.ROMAN, BRONZE, 64, UNCOMMON, 55,
                "A cochlear, from the word for a snail. The pointed end was good for winkling out shellfish. Perhaps "
                        + "somebody had to finish their supper with their fingers, and enjoyed it more.",
                "spoon", 0.13f, EARTHWORK, FORD);
        add("spearhead", "Iron Spearhead", "Long Rusty Blade?", "long blade", 140, Era.ROMAN, IRON, 22, RARE, 120,
                "Leaf-shaped, with a socket for an ash shaft. Soldiers paid for their own weapons out of their wages. "
                        + "Perhaps somebody searched for this until dark, then walked back slowly, working out what to say.",
                "spearhead", 0.20f, EARTHWORK, FORD);
        add("denarius", "Denarius of Vespasian", "Bright Grey Disc?", "disc", 3, Era.ROMAN, SILVER, 86, RARE, 140,
                "More than a day's pay, from the years when the Second Augustan Legion was building its fortress at "
                        + "Caerleon. Perhaps somebody dug ditches from dawn to dusk for this, and never got to spend it.",
                "vespasian_coin", 0.032f, EARTHWORK, FORD);
        add("aureus", "Gold Aureus of Vespasian", "Something Golden?", "disc", 7, Era.ROMAN, GOLD, 72, TREASURE, 6500,
                "More than a month's pay in one small coin. Perhaps it slipped from a purse at the crossing. Or perhaps "
                        + "somebody stood here, afraid of the road ahead, and gave the river the best thing they had.",
                "vespasian_coin", 0.034f, FORD);
        add("intaglio_ring", "Gold Ring with Engraved Gem", "Heavy Yellow Ring?", "ring", 12, Era.ROMAN, GOLD, 52, TREASURE, 4800,
                "Pressed into wax, the gem was a signature. Dozens of loose ones were found in the drain of Caerleon's "
                        + "fortress baths, perhaps because steam softened the glue. This ring kept hold of its gem, and lost its "
                        + "owner instead.",
                "gem_ring", 0.036f, FORD);
        add("eagle_mount", "Silver Eagle Mount", "Winged Silver Lump?", "winged lump", 48, Era.ROMAN, SILVER, 91, TREASURE, 3200,
                "The eagle was Jupiter's bird, and every legion marched behind one. This little one probably decorated an "
                        + "officer's box or harness. Perhaps its owner was too proud to be seen on hands and knees in the grass.",
                "eagle", 0.09f, EARTHWORK);

        // Medieval
        add("cut_penny", "Long Cross Penny of Henry III", "Thin Silver Disc?", "disc", 1, Era.MEDIEVAL, SILVER, 83, UNCOMMON, 40,
                "The cross on the back doubled as a guide for cutting, if you wanted halfpennies and farthings. Nobody "
                        + "ever cut this one. Perhaps it was being saved for something.",
                "long_cross_penny", 0.031f, OLD_WALL, FORD, MEADOW);
        add("med_buckle", "Medieval Belt Buckle", "Lopsided Metal Loop?", "loop", 15, Era.MEDIEVAL, BRONZE, 62, COMMON, 25,
                "Cast in copper alloy, once gilded. A belt carried purse, knife and keys, and did its bit for dignity "
                        + "too. Perhaps somebody walked home with one hand busy.",
                "buckle", 0.05f, OLD_WALL, MEADOW, FORD);
        add("spindle_whorl", "Lead Spindle Whorl", "Holed Grey Weight?", "holed weight", 32, Era.MEDIEVAL, LEAD, 59, COMMON, 15,
                "A little flywheel for spinning wool by hand, while walking or minding the flock. There was always more "
                        + "wool. Perhaps whoever lost this had sat down for once, with nothing in their hands.",
                "whorl", 0.036f, OLD_WALL, MEADOW);

        // Post-medieval
        add("musket_ball", "Lead Musket Ball", "Heavy Grey Marble?", "ball", 30, Era.POST_MEDIEVAL, LEAD, 60, COMMON, 6,
                "Never fired, by the look of it. Perhaps somebody carried it a long way, ready for trouble, and got home "
                        + "without meeting any. A hole in the pouch would explain the rest.",
                "ball", 0.03f, MEADOW, FORD, BOUNDARY);
        add("crotal_bell", "Crotal Bell", "Rattling Bronze Ball?", "hollow ball", 55, Era.POST_MEDIEVAL, BRONZE, 70, UNCOMMON, 50,
                "It jingled on a horse's harness to warn others in narrow lanes. Perhaps it was a mile or two before "
                        + "anyone noticed the quiet. Give it a shake: the iron pea is often still inside.",
                "bell", 0.045f, MEADOW, BOUNDARY);
        add("thimble", "Brass Thimble", "Dimpled Little Cup?", "little cup", 5, Era.POST_MEDIEVAL, BRONZE, 65, COMMON, 8,
                "Sewing in the sunshine beat sewing by candlelight, so thimbles went missing out of doors. Perhaps "
                        + "somebody finished the hem without it, and said a few things to the hedge.",
                "thimble", 0.03f, MEADOW, BOUNDARY, OLD_WALL);

        // Modern
        add("horseshoe", "Worn Horseshoe", "Big Curved Iron?", "curved bar", 520, Era.MODERN, IRON, 24, COMMON, 5,
                "Cast by a plough horse, not so long ago. It surely had a name, Captain perhaps, or Blossom, and somebody "
                        + "who stopped work to look at its foot. Hang it points-up, so the luck stays in.",
                "horseshoe", 0.15f, BOUNDARY, MEADOW);
        add("fence_nail", "Fencing Nail", "Rusty Nail?", "spike", 9, Era.MODERN, IRON, 9, COMMON, 1,
                "Straight off the fence. Perhaps somebody had a mouthful of these, and then thought of something they "
                        + "wanted to say. Every detectorist has a jar of them in the shed.",
                "iron_nail", 0.06f, BOUNDARY, MEADOW);
        add("tractor_pin", "Tractor Linchpin", "Chunky Iron Bolt?", "bolt", 190, Era.MODERN, IRON, 18, COMMON, 4,
                "Some farmer probably spent a whole afternoon looking for this. Perhaps they used a bent nail instead, "
                        + "just until the weekend. Perhaps it is still in there.",
                "linchpin", 0.10f, BOUNDARY, MEADOW);
        add("ring_pull", "Ring-pull", "Shiny Little Loop?", "loop", 1, Era.MODERN, BRONZE, 48, COMMON, 2,
                "Aluminium, vintage 1978 or thereabouts. Somebody had a nice picnic. Perhaps somebody else was told to "
                        + "make sure they'd picked everything up.",
                "ringpull", 0.035f, BOUNDARY, FORD, MEADOW);
        add("bun_penny", "Victorian Bun Penny", "Large Brown Coin?", "disc", 9, Era.MODERN, BRONZE, 78, COMMON, 4,
                "Named for the young Queen's hair, tied up in a bun. Pennies went on showing it until 1894, when she was "
                        + "seventy-five. This one might have bought a child some sweets, so perhaps there were tears.",
                "bun_penny", 0.042f, BOUNDARY, MEADOW, OLD_WALL);

        // Pottery: silent to a detector, so only trenches yield it
        pot(new Vessel("samian_bowl", "Samian Bowl", Era.ROMAN, Surface.CERAMIC, 11,
                        "Best tableware, shipped from Gaul by the crate. The pattern came from a mould, so somewhere there may be "
                                + "a twin. Perhaps it was used every day, or perhaps it stayed on the shelf while they ate from something "
                                + "plainer."),
                "Curved Red Sherd?", "Samian Bowl Sherd", 45, 4, 0.10f,
                "Glossy red tableware from Gaul, thin and hard. The broken edges are still sharp enough to fit together. "
                        + "Perhaps somebody carried the pieces out here in a fold of their tunic, and hoped nobody would count the "
                        + "bowls.");
        pot(new Vessel("cooking_jar", "Black-burnished Cooking Jar", Era.ROMAN, Surface.BLACKWARE, 18,
                        "The everyday saucepan of Roman Britain. Somebody rubbed on that criss-cross with a smooth pebble before "
                                + "firing, though soot would soon hide it. Perhaps they simply liked to do a thing properly."),
                "Dark Curved Sherd?", "Cooking Jar Sherd", 60, 2, 0.11f,
                "Black, gritty and made for the fire. Its broken edges look fresh, as if the rest never went far. Perhaps "
                        + "supper was late that night.");
        pot(new Vessel("green_jug", "Green-glazed Jug", Era.MEDIEVAL, Surface.GLAZE, 28,
                        "For ale, most likely. The potter dribbled the glaze over the top half and let it run where it liked. "
                                + "Perhaps it went round the table until it was empty, and that is how it came to be dropped."),
                "Shiny Green Sherd?", "Green-glazed Jug Sherd", 70, 3, 0.12f,
                "A splash of green lead glaze on buff clay. Jugs have been dropped on the way back from the well since "
                        + "there were wells. Perhaps somebody was trying to carry two.");
        pot(new Vessel("slipware_dish", "Slipware Dish", Era.POST_MEDIEVAL, Surface.GLAZE, 6,
                        "Trailed with liquid clay like icing on a cake, then glazed honey-yellow. Cheerful, cheap, and brought "
                                + "out for pies. Somebody cut the last one in it, perhaps, and had no idea it was the last."),
                "Yellow Stripy Sherd?", "Slipware Dish Sherd", 50, 2, 0.11f,
                "Brown lines trailed on yellow. Broken dishes went on the midden, and the midden went on the field. "
                        + "Perhaps somebody's worst moment at the sink helped the barley along.");

        // Left on purpose
        keep("kept_ring", "Somebody's Ring", "Plain Little Hoop?", "hoop", 4, SILVER, 84,
                "Worn thin on the palm side, so whoever had it worked with their hands. It wasn't dropped. It was set down "
                        + "flat, and covered over carefully.",
                "plain_ring", 0.032f);
        keep("kept_knife", "Somebody's Pocket Knife", "Folded Lump of Rust?", "lump", 62, IRON, 20,
                "One blade has been sharpened until there's hardly any left. The other looks as good as new. Perhaps they "
                        + "were saving it.",
                "pocket_knife", 0.085f);
        keep("kept_tin", "Somebody's Tobacco Tin", "Flat Rusty Box?", "box", 70, IRON, 26,
                "Inside are a bent pin, a button and an inch of pencil. Somebody once knew exactly where each of them was.",
                "tobacco_tin", 0.095f);
        keep("kept_cup", "The Cup off a Flask", "Dented Metal Cup?", "cup", 48, BRONZE, 58,
                "Dented on one side, where it was always put down too hard. It must have been good tea, or good company.",
                "flask_cup", 0.085f);
        keep(FLAT_TIN, "A Flat Tin", "Not Quite Anything?", "box", 40, BRONZE, 30,
                "Inside is a ring-pull, wrapped in a page from a notebook. There are two people's writing on it.",
                "flat_tin", 0.09f);
    }

    private void keep(String id, String name, String provisional, String shape, int grams, MaterialClass material, int vdi, String note,
                      String meshKey, float size) {
        Surface surface = LOOKS.getOrDefault(id, Surface.valueOf(material.name()));
        keepsakes.add(new ArtefactDefinition(id, name, provisional, shape, grams, Era.MODERN, material, surface, vdi, COMMON, 0, false, note,
                meshKey, size, Set.of(), ""));
    }

    private void pot(Vessel vessel, String provisional, String name, int grams, int value, float size, String note) {
        vessels.add(vessel);
        for (int piece = 0; piece < Vessel.PIECES; piece++) {
            sherds.add(new ArtefactDefinition(vessel.id() + "." + piece, name, provisional, "sherd", grams, vessel.era(), MaterialClass.POTTERY,
                    vessel.surface(), 0, COMMON, value, false, note, vessel.sherdKey(piece), size, Set.of(), vessel.id()));
        }
    }

    private void add(String id, String name, String provisional, String shape, int grams, Era era, MaterialClass material, int vdi,
                     Rarity rarity, int value, String note, String meshKey, float size, FindSpot... spots) {
        Surface surface = LOOKS.getOrDefault(id, Surface.valueOf(material.name()));
        all.add(new ArtefactDefinition(id, name, provisional, shape, grams, era, material, surface, vdi, rarity, value,
                SCRAP.contains(id), note, meshKey, size, Set.of(spots), ""));
    }

    /** Everything a detector could find. Pottery is in {@link #sherds}. */
    public List<ArtefactDefinition> all() {
        return List.copyOf(all);
    }

    public List<ArtefactDefinition> sherds() {
        return List.copyOf(sherds);
    }

    public List<ArtefactDefinition> keepsakes() {
        return List.copyOf(keepsakes);
    }

    public List<Vessel> vessels() {
        return List.copyOf(vessels);
    }

    public ArtefactDefinition byId(String id) {
        return Stream.of(all, sherds, keepsakes).flatMap(List::stream).filter(d -> d.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No artefact called " + id));
    }

    public Vessel vessel(String id) {
        return vessels.stream().filter(v -> v.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No vessel called " + id));
    }

    /** @param piece 0 to {@link Vessel#PIECES} - 1 */
    public ArtefactDefinition sherd(Vessel vessel, int piece) {
        return byId(vessel.id() + "." + piece);
    }

    /** Draws something plausible for this spot, weighted by rarity and by {@code favour}. */
    public ArtefactDefinition draw(FindSpot spot, ToDoubleFunction<ArtefactDefinition> favour, Random rnd) {
        return pick(all.stream().filter(d -> d.spots().contains(spot) && d.rarity().weight > 0).toList(), favour, rnd);
    }

    /** Draws something ordinary from these times, weighted by rarity, wherever it is usually lost. */
    public ArtefactDefinition draw(Set<Era> eras, Random rnd) {
        return pick(all.stream().filter(d -> eras.contains(d.era()) && d.rarity().weight > 0).toList(), d -> 1, rnd);
    }

    private static ArtefactDefinition pick(List<ArtefactDefinition> pool, ToDoubleFunction<ArtefactDefinition> favour, Random rnd) {
        double total = pool.stream().mapToDouble(d -> d.rarity().weight * favour.applyAsDouble(d)).sum();
        double pick = rnd.nextDouble() * total;
        for (ArtefactDefinition d : pool) {
            pick -= d.rarity().weight * favour.applyAsDouble(d);
            if (pick < 0) {
                return d;
            }
        }
        return pool.get(pool.size() - 1);
    }
}
