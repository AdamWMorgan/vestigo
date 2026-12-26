package game.save;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import game.artefact.ArtefactCatalog;
import game.artefact.BuriedArtefact;
import game.artefact.ConditionGrade;
import game.artefact.FindSpot;
import game.land.LandPlan;
import game.people.Keepsake;
import game.people.People;
import game.people.Voice;
import game.player.Kit;
import game.trench.Layer;
import game.world.TrenchWorks;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The one save file, {@code .vestigo/save.json} in the player's home folder. Old saves are only ever
 * moved aside, never deleted, and nothing is written over a file that could not be moved.
 */
public final class SaveSlot {
    private static final Logger LOG = Logger.getLogger(SaveSlot.class.getName());
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

    private final Path file;
    private SaveGame saved;
    private String notice;
    private boolean writable = true;

    private SaveSlot(Path file) {
        this.file = file;
    }

    /** @param fresh put any existing save aside as a backup and start again */
    public static SaveSlot open(boolean fresh) {
        SaveSlot slot = new SaveSlot(Path.of(System.getProperty("user.home"), ".vestigo", "save.json"));
        slot.load(fresh);
        return slot;
    }

    private void load(boolean fresh) {
        if (!Files.exists(file)) {
            LOG.info(() -> "No save at " + file + ", starting new land");
        } else if (fresh) {
            setAside("save-backup-");
        } else {
            try {
                saved = read(Files.readString(file));
                LOG.info(() -> "Resuming " + file);
            } catch (IOException | RuntimeException e) { // damage can surprise the parser in many ways
                LOG.warning(() -> "The save could not be read, starting new land. Reason: " + e);
                notice = "Your save couldn't be read, but nothing is lost: it is kept safe. This is new land";
                setAside("save-damaged-");
            }
        }
    }

    private void setAside(String prefix) {
        Path aside = file.resolveSibling(prefix + LocalDateTime.now().format(STAMP) + ".json");
        try {
            Files.move(file, aside); // refuses to replace anything already there
            LOG.info(() -> "The old save is kept as " + aside);
        } catch (IOException e) {
            writable = false;
            notice = "Your old save couldn't be moved aside, so this visit won't be saved";
            LOG.log(Level.WARNING, "Could not move the old save to " + aside + ", so nothing will be saved this time", e);
        }
    }

    private static SaveGame read(String text) {
        JsonElement root = JsonParser.parseString(text);
        if (!root.isJsonObject()) {
            throw new JsonParseException("the file is empty or not a save");
        }
        JsonObject json = root.getAsJsonObject();
        if (!json.has("version")) {
            throw new JsonParseException("it has no version");
        }
        int version = json.get("version").getAsInt();
        if (version < 1 || version > SaveGame.VERSION) {
            throw new JsonParseException("it is version " + version + ", and this game reads up to version " + SaveGame.VERSION);
        }
        for (; version < SaveGame.VERSION; version++) {
            upgrade(json, version);
        }
        json.addProperty("version", version);
        whole(json, SaveGame.class, "the save");
        whole(json.get("player"), SaveGame.Player.class, "the player");
        whole(json.get("detector"), SaveGame.Detector.class, "the detector");
        whole(json.get("notebook"), SaveGame.Notebook.class, "the notebook");
        json.getAsJsonArray("people").forEach(p -> whole(p, SaveGame.Person.class, "somebody"));
        json.getAsJsonArray("keepsakes").forEach(k -> whole(k, SaveGame.Keepsake.class, "a keepsake"));
        json.getAsJsonArray("finds").forEach(f -> whole(f, SaveGame.Find.class, "a find"));
        json.getAsJsonArray("holes").forEach(h -> whole(h, SaveGame.Hole.class, "a hole"));
        json.getAsJsonArray("trenches").forEach(t -> whole(t, SaveGame.Trench.class, "a trench"));
        json.getAsJsonArray("discoveries").forEach(d -> whole(d, SaveGame.Discovery.class, "a discovery"));
        json.getAsJsonArray("mysteries").forEach(m -> {
            whole(m, SaveGame.Mystery.class, "a mystery");
            m.getAsJsonObject().getAsJsonArray("notes").forEach(n -> whole(n, SaveGame.Jotting.class, "a note"));
        });

        SaveGame game = GSON.fromJson(json, SaveGame.class);
        if (game.purse < 0) {
            throw new JsonParseException("the purse holds less than nothing: " + game.purse);
        }
        fits(Kit.Part.COIL, game.detector.coil);
        fits(Kit.Part.POINTER, game.detector.pointer);
        sound(game.player.x, game.player.z, game.player.yaw, game.player.pitch);
        game.finds.forEach(f -> sound(f.x, f.z));
        for (SaveGame.Hole h : game.holes) {
            sound(h.x, h.z, h.radius, h.spoilAngle);
            if (h.radius <= 0 || h.radius > 1) {
                throw new JsonParseException("a hole has an impossible size: " + h.radius);
            }
        }
        for (SaveGame.Discovery d : game.discoveries) {
            sound(d.x, d.z, d.yaw, d.seen);
            if (d.trenches.isEmpty() || d.trenches.contains(null)) {
                throw new JsonParseException("a discovery lies in no trench at all");
            }
        }
        if (game.people.isEmpty()) {
            throw new JsonParseException("nobody has the detector");
        }
        for (SaveGame.Person p : game.people) {
            Voice.valueOf(p.voice);
            if (p.came < 1 || p.seasons < 1 || p.lines.contains(null)) {
                throw new JsonParseException("somebody has an impossible life: " + p.seasons + " seasons from season " + p.came);
            }
        }
        if (game.people.get(game.people.size() - 1).came > game.season) {
            throw new JsonParseException("whoever has the detector has not come yet");
        }
        ArtefactCatalog catalog = new ArtefactCatalog();
        for (SaveGame.Keepsake k : game.keepsakes) {
            sound(k.x, k.z, k.depth);
            catalog.byId(k.id); // these three refuse a name they don't know
            ConditionGrade.valueOf(k.condition);
            FindSpot.valueOf(k.spot);
            if (k.by < Keepsake.FIRST_WRITER || k.by >= game.people.size()) {
                throw new JsonParseException("a keepsake was left by nobody");
            }
        }
        if (game.finds.stream().anyMatch(f -> f.keepsake < BuriedArtefact.LOST || f.keepsake >= game.keepsakes.size())) {
            throw new JsonParseException("a find is a keepsake nobody left");
        }
        if (game.notebook.moments.contains(null)) {
            throw new JsonParseException("the notebook remembers something that has no name");
        }
        if (game.taken.contains(null)) {
            throw new JsonParseException("something was taken that has no name");
        }
        for (SaveGame.Mystery m : game.mysteries) {
            if (m.by < 0 || m.by >= game.people.size() || m.notes.stream().anyMatch(n -> n.by < 0 || n.by >= game.people.size())) {
                throw new JsonParseException("somebody unheard of has been wondering about " + m.place);
            }
            if (m.after < 0 || m.after > m.notes.size()) {
                throw new JsonParseException("somebody made up their mind about " + m.place + " after notes nobody wrote");
            }
            if (game.mysteries.stream().filter(o -> m.place.equals(o.place)).count() > 1) {
                throw new JsonParseException("two pages are about " + m.place);
            }
        }
        for (SaveGame.Trench t : game.trenches) {
            sound(t.x, t.z, t.yaw, t.length, t.width);
            if (t.width < 0.5f || t.length < t.width || t.length > 10) {
                throw new JsonParseException("a trench has an impossible size: " + t.length + " x " + t.width);
            }
            if (t.filled < 0 || t.filled > game.season) {
                throw new JsonParseException("a trench was filled in during a season that has not come yet: " + t.filled);
            }
            if (game.trenches.stream().filter(o -> t.name.equals(o.name)).count() > 1) {
                throw new JsonParseException("two trenches share the name " + t.name);
            }
            if (t.layers < 0 || t.layers > TrenchWorks.LAYERS) {
                throw new JsonParseException("a trench has an impossible number of layers dug: " + t.layers);
            }
        }
        return game;
    }

    /** Brings a save up by one version, so an old one takes every step in turn. */
    private static void upgrade(JsonObject json, int from) {
        switch (from) {
            case 1 -> { // from before anything could be sold
                json.addProperty("purse", 0);
                json.getAsJsonArray("finds").forEach(f -> {
                    f.getAsJsonObject().addProperty("sold", false);
                    f.getAsJsonObject().addProperty("soldFor", 0);
                });
            }
            case 2 -> { // from before trenches
                json.add("trenches", new JsonArray());
                json.getAsJsonArray("finds").forEach(f -> f.getAsJsonObject().addProperty("trench", ""));
            }
            case 3 -> { // from before layers were written down; for a trench's own finds the depth tells
                json.add("discoveries", new JsonArray());
                json.getAsJsonArray("finds").forEach(f -> {
                    JsonObject find = f.getAsJsonObject();
                    int layer = (int) ((find.get("depthCm").getAsInt() - 3) / (100 * TrenchWorks.LAYER_DEPTH));
                    find.addProperty("layer", find.get("trench").getAsString().isEmpty() ? ""
                            : Layer.values()[Math.max(0, Math.min(layer, TrenchWorks.LAYERS - 1))].name());
                });
            }
            case 4 -> { // from before the year could turn, so everything in it belongs to the season it was saved in
                long season = json.get("season").getAsLong();
                for (String list : new String[] {"finds", "discoveries"}) {
                    json.getAsJsonArray(list).forEach(f -> f.getAsJsonObject().addProperty("season", season));
                }
                json.getAsJsonArray("trenches").forEach(t -> t.getAsJsonObject().addProperty("backfilled", false));
            }
            case 5 -> { // from before the bench sold anything
                JsonObject detector = new JsonObject();
                detector.addProperty("coil", 0);
                detector.addProperty("pointer", 0);
                json.add("detector", detector);
            }
            case 6 -> { // from before the land had a plan; what was found then belongs to it all the same
                JsonArray taken = new JsonArray();
                json.getAsJsonArray("trenches").forEach(t -> {
                    JsonObject trench = t.getAsJsonObject();
                    String anomaly = trench.get("anomaly").getAsString();
                    trench.remove("taken").getAsJsonArray().forEach(k -> taken.add(LandPlan.KEPT + anomaly + "/" + k.getAsString()));
                });
                json.add("taken", taken);
                json.getAsJsonArray("finds").forEach(f -> f.getAsJsonObject().addProperty("source", ""));
                json.getAsJsonArray("discoveries").forEach(d -> {
                    JsonObject discovery = d.getAsJsonObject();
                    String anomaly = discovery.remove("trench").getAsString();
                    JsonArray trenches = new JsonArray();
                    trenches.add(anomaly);
                    discovery.addProperty("part", LandPlan.KEPT + anomaly);
                    discovery.add("trenches", trenches);
                    discovery.addProperty("seen", 1);
                });
            }
            case 7 -> { // from when every trench was the same size, and only winter ever filled one in
                long season = json.get("season").getAsLong();
                json.getAsJsonArray("trenches").forEach(t -> {
                    JsonObject trench = t.getAsJsonObject();
                    trench.add("name", trench.remove("anomaly"));
                    trench.addProperty("length", 4);
                    trench.addProperty("width", 3);
                    trench.addProperty("filled", trench.remove("backfilled").getAsBoolean() ? Math.max(1, season - 1) : 0);
                });
            }
            case 8 -> { // from before the notebook, and before anything could go back in the ground
                JsonObject notebook = new JsonObject();
                notebook.addProperty("noticed", false);
                notebook.addProperty("loose", 0);
                notebook.addProperty("read", 0);
                notebook.add("moments", new JsonArray());
                json.add("notebook", notebook);
                json.getAsJsonArray("finds").forEach(f -> f.getAsJsonObject().addProperty("returned", false));
            }
            case 9 -> { // from before anyone grew old, so all of it was one life, and there is time yet
                JsonObject first = new JsonObject();
                first.addProperty("voice", Voice.FINDER.name());
                first.addProperty("came", 1);
                first.addProperty("seasons", People.spanFor(json.get("seed").getAsLong(), json.get("season").getAsLong()));
                first.add("lines", new JsonArray());
                first.addProperty("last", "");
                JsonArray people = new JsonArray();
                people.add(first);
                json.add("people", people);
                json.add("keepsakes", new JsonArray()); // the first writer's is put where this land always had it
                json.getAsJsonObject("notebook").addProperty("chapters", 0);
                json.getAsJsonArray("finds").forEach(f -> {
                    f.getAsJsonObject().addProperty("left", false);
                    f.getAsJsonObject().addProperty("keepsake", BuriedArtefact.LOST);
                });
            }
            case 10 -> json.add("mysteries", new JsonArray()); // from before anyone wondered; what they had found by then still counts
            default -> throw new JsonParseException("there is no way up from version " + from);
        }
    }

    /** Gson quietly fills gaps with zeroes, which would put the player and the finds in the wrong place. */
    private static void whole(JsonElement json, Class<?> type, String what) {
        for (Field field : type.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())
                    && (!json.isJsonObject() || !json.getAsJsonObject().has(field.getName())
                    || json.getAsJsonObject().get(field.getName()).isJsonNull())) {
                throw new JsonParseException(what + " has no " + field.getName());
            }
        }
    }

    private static void fits(Kit.Part part, int steps) {
        if (steps < 0 || steps > part.steps()) {
            throw new JsonParseException("the detector has an impossible " + part.name().toLowerCase() + ": " + steps);
        }
    }

    private static void sound(float... numbers) {
        for (float n : numbers) {
            if (!Float.isFinite(n)) {
                throw new JsonParseException("it holds a number that makes no sense: " + n);
            }
        }
    }

    /** The season to pick up again, or null for new land. */
    public SaveGame saved() {
        return saved;
    }

    /** Something the player should be told about their save, or null. */
    String notice() {
        return notice;
    }

    /** Writes a new file beside the old one, then swaps it in, so there is a whole save on disk at every moment. */
    boolean write(SaveGame game) {
        if (!writable) {
            return true; // already explained
        }
        Path fresh = file.resolveSibling("save.json.tmp");
        try {
            Files.createDirectories(file.getParent());
            ByteBuffer bytes = ByteBuffer.wrap(GSON.toJson(game).getBytes(StandardCharsets.UTF_8));
            try (FileChannel out = FileChannel.open(fresh, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                while (bytes.hasRemaining()) {
                    out.write(bytes);
                }
                out.force(true);
            }
            try {
                Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | IllegalArgumentException e) {
            LOG.log(Level.WARNING, "Could not save to " + file, e);
            return false;
        }
    }
}
