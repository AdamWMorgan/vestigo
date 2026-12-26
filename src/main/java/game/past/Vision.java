package game.past;

import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import game.artefact.FindLog;
import game.audio.Echo;
import game.land.LandPlan;
import game.land.Part;
import game.mystery.Answer;
import game.mystery.Casebook;
import game.trench.Trenches;
import game.world.Heightfield;
import game.world.PropBuilder;
import game.world.TrenchSite;
import game.world.Valley;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What of an age can be seen, worked out afresh from the journal: which models stand where, and how firmly.
 * It starts from the discoveries and cleaned finds and looks up only those in the plan of the land. Anything
 * else buried is never even read, so it cannot show, and no gap can give it away. Nothing is drawn here.
 */
public final class Vision {
    /** Seen this well, a thing carries a roof, a lit fire and a sound. */
    private static final float FIRM = 0.45f;
    /** A round roof covers the whole ring at once, so it waits until about half the wall is known. */
    private static final float MOSTLY = 0.85f;
    private static final float NARROWEST_ROOF = 1.8f;
    private static final float WIDEST_ROOF = 11.5f;
    private static final float EAVES = 0.42f;
    /** Two things of one sort nearer than this are one thing. */
    private static final float APART = 2.6f;
    private static final float HEARTHSIDE = 9;
    /** Near enough for two of the same thing to look like a mistake, in metres. */
    private static final float NEARBY = 5;
    /** Anything deeper than this from front to back has to mind the slope across it as well. */
    private static final float BROAD = 0.6f;

    /**
     * One model in its place.
     *
     * @param cause the part of the plan or the find that earned it
     * @param at    the middle of its foot
     * @param scale beyond its own size
     * @param from  where along its length it starts to show, 0 to 1, or less than 0 for all of it; {@code to} likewise
     * @param solid 0 for a breath of mist, 1 for the thing itself
     */
    public record Standing(Piece piece, String cause, Vector3f at, Quaternion turn, Vector3f scale, float from, float to, float solid) {
    }

    /** Ground that feet kept bare, and how firmly that is known. */
    public record Worn(TrenchSite area, float solid) {
    }

    /** Something to be heard, and where it comes from. */
    public record Sound(Echo echo, Vector3f at) {
    }

    private final Age age;
    private final Heightfield ground;
    private final Valley valley;
    private final List<Standing> standing = new ArrayList<>();
    private final List<Worn> trodden = new ArrayList<>();
    private final List<Sound> sounds = new ArrayList<>();
    private final List<Vector3f> haunts = new ArrayList<>();
    private final Map<Seen, Raising> raised = new LinkedHashMap<>();
    /** For each building, the average height of the ground under it, and the lowest. */
    private final Map<String, float[]> levels = new HashMap<>();

    public Vision(Age age, LandPlan plan, Trenches trenches, FindLog finds, Casebook casebook, Heightfield ground, Valley valley) {
        this.age = age;
        this.ground = ground;
        this.valley = valley;
        for (FindLog.Discovery d : finds.discoveries()) {
            Part part = plan.part(d.part());
            if (part == null || part.era() != age.era()) {
                continue;
            }
            String name = part.id().substring(part.id().lastIndexOf('/') + 1);
            age.raisings().stream().filter(r -> r.feature() == part.feature() && r.name().matcher(name).matches()).findFirst()
                    .ifPresent(r -> raised.put(new Seen(part, d.seen(), trenches.sites(d.trenches())), r));
        }
        level();
        raised.forEach((seen, r) -> {
            switch (r.lay()) {
                case ALONG -> along(seen, r);
                case SPREAD -> spread(seen, r);
                case WHOLE -> whole(seen, r);
            }
        });
        roofs();
        List<Vector2f> taken = touches(finds);
        casebook.cases().stream().filter(c -> c.answer() != null).forEach(c -> imagine(c.answer(), casebook.scene(c), taken));
    }

    // --- buildings -------------------------------------------------------------------------------

    /** Each building stands on the average of the ground under what is known of its walls. */
    private void level() {
        Map<String, List<Float>> heights = new HashMap<>();
        raised.forEach((seen, r) -> {
            for (float s = 0.25f; r.level() && s < seen.length; s += 0.5f) {
                if (seen.covers(s)) {
                    Vector2f p = seen.at(s);
                    heights.computeIfAbsent(building(seen.part), k -> new ArrayList<>()).add(ground.height(p.x, p.y));
                }
            }
        });
        heights.forEach((k, all) -> levels.put(k, new float[] {(float) all.stream().mapToDouble(h -> h).average().orElse(0), all.stream().min(Float::compare).orElse(0f)}));
    }

    /** e.g. "Hidden 1/barn" for all four walls of the barn. */
    private static String building(Part part) {
        return part.id().replaceFirst("\\.[^./]*$", "");
    }

    private void along(Seen seen, Raising r) {
        float usual = r.run().get(0).length();
        int bays = Math.max(1, Math.round(seen.length / usual));
        float bay = seen.length / bays;
        Vector3f heart = new Vector3f();
        int count = 0;
        for (int i = 0; i < bays; i++) {
            Seen.Stretch bare = seen.within(i * bay, (i + 1) * bay);
            if (bare == null) {
                continue;
            }
            Piece piece = r.run().get(i % r.run().size());
            Vector2f a = seen.at(i * bay);
            Vector2f b = seen.at((i + 1) * bay);
            Vector2f mid = a.add(b).multLocal(0.5f);
            float low = Math.min(ground.height(mid.x, mid.y), Math.min(ground.height(a.x, a.y), ground.height(b.x, b.y))) - 0.10f;
            float turn = FastMath.atan2(a.y - b.y, b.x - a.x);
            for (int side = -1; piece.depth() > BROAD && side <= 1; side += 2) { // the ground may fall away under one side of it
                float out = side * piece.depth() / 2;
                low = Math.min(low, ground.height(mid.x + out * FastMath.sin(turn), mid.y + out * FastMath.cos(turn)) - 0.10f);
            }
            float top = piece.height() + ground.height(mid.x, mid.y);
            if (r.level()) {
                float[] level = levels.get(building(seen.part));
                low = level[1] - 0.12f; // the same for every bay, or the paint on them would not line up
                top = piece.height() + level[0];
            }
            Vector3f at = new Vector3f(mid.x, low, mid.y);
            standing.add(new Standing(piece, seen.part.id(), at, yaw(FastMath.atan2(a.y - b.y, b.x - a.x)),
                    new Vector3f(a.distance(b) * 1.015f / piece.length(), (top - low) / piece.height(), 1),
                    share(bare.from(), i * bay, bay), share(bare.to(), i * bay, bay), seen.solid));
            Vector2f from = seen.at(Math.max(i * bay, bare.from()));
            Vector2f to = seen.at(Math.min((i + 1) * bay, bare.to()));
            Vector2f shown = from.add(to).multLocal(0.5f);
            trodden.add(new Worn(new TrenchSite("", shown.x, shown.y, FastMath.atan2(a.y - b.y, b.x - a.x), Math.max(0.05f, from.distance(to) / 2 - 0.2f),
                    Math.max(0.05f, seen.part.half() * 0.8f)), seen.solid));
            heart.addLocal(at);
            count++;
            haunts.add(new Vector3f(shown.x, 0, shown.y));
        }
        if (count > 0) {
            hear(seen, r, heart.divideLocal(count).addLocal(0, 1.2f, 0));
        }
        if (r.crown() != null && seen.solid >= MOSTLY) {
            Vector2f middle = new Vector2f();
            List<Vector2f> line = seen.part.line();
            line.forEach(middle::addLocal);
            middle.divideLocal(line.size());
            float across = 2 * middle.distance(line.get(0)) + 2 * EAVES;
            Piece c = r.crown();
            standing.add(new Standing(c, seen.part.id(), new Vector3f(middle.x, levels.get(building(seen.part))[0] + r.run().get(0).height() - 0.22f, middle.y),
                    Quaternion.IDENTITY.clone(), new Vector3f(across / c.length(), across / c.length(), across / c.depth()), -1, 2, seen.solid));
        }
    }

    private static float share(float s, float start, float bay) {
        return Float.isInfinite(s) ? s < 0 ? -9 : 10 : (s - start) / bay;
    }

    private void spread(Seen seen, Raising r) {
        Piece piece = r.run().get(0);
        TrenchSite axes = seen.part.frame();
        int n = Math.max(1, Math.round(seen.length / piece.length()));
        int m = Math.max(1, Math.round(2 * seen.part.half() / piece.depth()));
        float sx = seen.length / n;
        float sz = 2 * seen.part.half() / m;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < m; j++) {
                float a = (i + 0.5f) * sx - seen.length / 2;
                float b = (j + 0.5f) * sz - seen.part.half();
                int bare = 0;
                for (int k = 0; k < 9; k++) {
                    Vector2f p = axes.toWorld(a + (k % 3 - 1) * 0.36f * sx, b + (k / 3 - 1) * 0.36f * sz);
                    bare += seen.isBare(p.x, p.y) ? 1 : 0;
                }
                if (bare >= 5) {
                    Vector2f p = axes.toWorld(a, b);
                    flat(piece, seen.part.id(), p, axes.yaw(), 0.012f, new Vector3f(sx / piece.length(), 1, sz / piece.depth()), seen.solid);
                    trodden.add(new Worn(new TrenchSite("", p.x, p.y, axes.yaw(), sx / 2, sz / 2), seen.solid));
                }
            }
        }
    }

    private void whole(Seen seen, Raising r) {
        TrenchSite axes = seen.part.frame();
        Piece piece = r.run().get(0);
        flat(piece, seen.part.id(), new Vector2f(axes.x(), axes.z()), axes.yaw(), 0.035f, new Vector3f(1, 1, 1), seen.solid);
        trodden.add(new Worn(new TrenchSite("", axes.x(), axes.z(), axes.yaw(), piece.length() / 2 + 0.15f, piece.depth() / 2 + 0.15f), seen.solid));
        haunts.add(new Vector3f(axes.x(), 0, axes.z()));
        hear(seen, r, new Vector3f(axes.x(), ground.height(axes.x(), axes.z()) + 0.3f, axes.z()));
    }

    /** Lays something along the slope of the ground. */
    private void flat(Piece piece, String cause, Vector2f p, float yaw, float lift, Vector3f scale, float solid) {
        lay(piece, cause, p, yaw, lift, scale, solid, 1);
    }

    /** @param slope 1 to lie with the ground, 0 to stand upright on it */
    private void lay(Piece piece, String cause, Vector2f p, float yaw, float lift, Vector3f scale, float solid, float slope) {
        Quaternion lie = new Quaternion();
        Vector3f up = ground.normal(p.x, p.y);
        float lean = FastMath.acos(Math.min(1, up.y)) * slope;
        if (lean > 0.001f) {
            lie.fromAngleAxis(lean, Vector3f.UNIT_Y.cross(up).normalizeLocal());
        }
        standing.add(new Standing(piece, cause, new Vector3f(p.x, ground.height(p.x, p.y) + lift, p.y), lie.multLocal(yaw(yaw)), scale, -9, 10, solid));
    }

    private void hear(Seen seen, Raising r, Vector3f at) {
        if (r.echo() != null && seen.solid >= FIRM) {
            sounds.add(new Sound(r.echo(), at));
        }
    }

    // --- roofs -----------------------------------------------------------------------------------

    /** Where two facing walls have both mostly been seen, a roof goes across, just as far as both are known. */
    private void roofs() {
        Map<String, List<Seen>> buildings = new LinkedHashMap<>();
        raised.forEach((seen, r) -> {
            if (r.roof() != null && seen.solid >= FIRM) {
                buildings.computeIfAbsent(building(seen.part) + "/" + r.roof().meshKey(), k -> new ArrayList<>()).add(seen);
            }
        });
        for (List<Seen> walls : buildings.values()) {
            roof(walls);
        }
    }

    private void roof(List<Seen> walls) {
        Raising r = raised.get(walls.get(0));
        Piece piece = r.roof();
        TrenchSite axes = walls.get(0).part.frame();
        float reach = walls.stream().map(w -> w.length).max(Float::compare).orElse(0f) / 2;
        int bays = Math.max(1, Math.round(2 * reach / piece.length()));
        float bay = 2 * reach / bays;
        float top = levels.get(building(walls.get(0).part))[0] + r.run().get(0).height();
        float[][] spans = new float[bays][];
        for (int i = 0; i < bays; i++) {
            spans[i] = span(walls, axes, (i + 0.5f) * bay - reach);
        }
        for (int i = 0; i < bays; i++) {
            if (spans[i] == null) {
                continue;
            }
            float across = spans[i][1] - spans[i][0];
            Vector2f p = axes.toWorld((i + 0.5f) * bay - reach, (spans[i][0] + spans[i][1]) / 2);
            float wide = (across + 2 * EAVES) / piece.depth();
            float overhang = 2 * piece.height() / piece.depth() * EAVES;
            // It frays where it stops short of the end of the building.
            standing.add(new Standing(piece, walls.get(0).part.id(), new Vector3f(p.x, top - overhang + 0.03f, p.y), yaw(axes.yaw()),
                    new Vector3f(bay * 1.004f / piece.length(), wide, wide),
                    i == 0 || spans[i - 1] != null ? -9 : 0, i == bays - 1 || spans[i + 1] != null ? 10 : 1, spans[i][2]));
        }
        gables(walls, axes, spans, bay, reach, top);
    }

    /** From the outermost known wall on one side to that on the other, and how firm the fainter of them is; or null. */
    private float[] span(List<Seen> walls, TrenchSite axes, float along) {
        float[] span = null;
        for (Seen w : walls) {
            TrenchSite own = w.part.frame();
            Vector2f mid = axes.toLocal(own.x(), own.z());
            // They all run the same way, give or take a half turn.
            float s = (along - mid.x) * Math.signum(FastMath.cos(own.yaw() - axes.yaw())) + w.length / 2;
            if (s < 0 || s > w.length || !w.covers(s)) {
                continue;
            }
            if (span == null) {
                span = new float[] {mid.y, mid.y, w.solid};
            } else {
                span[0] = Math.min(span[0], mid.y);
                span[1] = Math.max(span[1], mid.y);
                span[2] = Math.min(span[2], w.solid);
            }
        }
        return span == null || span[1] - span[0] < NARROWEST_ROOF || span[1] - span[0] > WIDEST_ROOF ? null : span;
    }

    private void gables(List<Seen> walls, TrenchSite axes, float[][] spans, float bay, float reach, float top) {
        Piece roof = raised.get(walls.get(0)).roof();
        raised.forEach((seen, r) -> {
            if (r.gable() == null || seen.solid < FIRM || !building(seen.part).equals(building(walls.get(0).part))) {
                return;
            }
            TrenchSite own = seen.part.frame();
            Vector2f at = axes.toLocal(own.x(), own.z());
            int i = Math.clamp((int) Math.floor((at.x + reach) / bay), 0, spans.length - 1);
            if (spans[i] == null) {
                return;
            }
            float across = spans[i][1] - spans[i][0];
            Vector2f p = axes.toWorld(at.x, (spans[i][0] + spans[i][1]) / 2);
            float rise = roof.height() * across / roof.depth();
            standing.add(new Standing(r.gable(), seen.part.id(), new Vector3f(p.x, top - 0.05f, p.y), yaw(axes.yaw()),
                    new Vector3f(1, rise / r.gable().height(), across / r.gable().depth()), -9, 10, Math.min(seen.solid, spans[i][2])));
        });
    }

    // --- small things ----------------------------------------------------------------------------

    /** @return where they all stand */
    private List<Vector2f> touches(FindLog finds) {
        Map<String, List<Vector2f>> taken = new HashMap<>();
        List<Vector2f> all = new ArrayList<>();
        for (int i = 0; i < finds.entries().size(); i++) {
            FindLog.Entry e = finds.entries().get(i);
            if (!e.isCleaned() || e.isKeepsake() || e.definition().era() != age.era()) {
                continue;
            }
            Touch touch = age.touches().stream().filter(t -> t.finds().contains(e.definition().id()) || t.finds().contains(e.definition().vessel()))
                    .findFirst().orElse(null);
            if (touch == null) {
                continue;
            }
            List<Vector2f> alike = taken.computeIfAbsent(touch.piece().meshKey(), k -> new ArrayList<>());
            if (alike.stream().anyMatch(o -> o.distance(new Vector2f(e.x(), e.z())) < APART)) {
                continue;
            }
            float turn = (e.specimen().grain() & 1023) / 1023f * FastMath.TWO_PI;
            Vector2f spot = room(home(touch, e), all, turn);
            if (spot != null) {
                alike.add(spot);
                all.add(spot);
                place(touch, "find " + i, spot, turn);
            }
        }
        return all;
    }

    /**
     * What somebody thinks happened here, as a thing or two standing about where the first clue to it lay. It is there because
     * they believe it, whether or not it was so. Whatever the finds have put there already is not put there twice, unless
     * there would be nothing to show for it.
     */
    private void imagine(Answer answer, Vector2f scene, List<Vector2f> taken) {
        List<String> missing = scene == null ? List.of() : answer.pieces().stream().filter(k -> standing.stream().noneMatch(s ->
                s.piece().meshKey().equals(k) && new Vector2f(s.at().x, s.at().z).distance(scene) < NEARBY)).toList();
        for (String key : scene != null && missing.isEmpty() ? answer.pieces().subList(0, 1) : missing) {
            float turn = ((answer.id() + key).hashCode() & 1023) / 1023f * FastMath.TWO_PI;
            Vector2f spot = room(scene, taken, turn);
            Touch touch = age.touches().stream().filter(t -> t.piece().meshKey().equals(key)).findFirst().orElse(null);
            if (spot != null && touch != null) {
                taken.add(spot);
                place(touch, "answer " + answer.id(), spot, turn);
            }
        }
    }

    private void place(Touch touch, String cause, Vector2f spot, float turn) {
        Piece piece = touch.piece();
        TrenchSite axes = new TrenchSite("", spot.x, spot.y, turn);
        for (int k = 0; k < touch.repeat(); k++) {
            Vector2f p = axes.toWorld((k - (touch.repeat() - 1) / 2f) * piece.length(), 0);
            boolean road = touch.repeat() > 1;
            lay(piece, cause, p, turn, road ? 0.012f : -0.03f, new Vector3f(1, 1, 1), road ? 0.52f : 0.92f, road ? 1 : 0.2f);
            trodden.add(new Worn(new TrenchSite("", p.x, p.y, turn, piece.length() / 2 + 0.1f, piece.depth() / 2 + 0.1f), 1));
        }
    }

    /** Where it belongs: by a hearth that has been uncovered, or just where it was found. */
    private Vector2f home(Touch touch, FindLog.Entry e) {
        Vector2f found = new Vector2f(e.x(), e.z());
        Vector2f best = found;
        float nearest = HEARTHSIDE;
        for (Standing s : touch.byHearth() ? standing : List.<Standing>of()) {
            Vector2f fire = new Vector2f(s.at.x, s.at.z);
            if (s.piece.fire() != null && fire.distance(found) < nearest) {
                nearest = fire.distance(found);
                best = fire;
            }
        }
        return best;
    }

    /** The nearest dry spot clear of trees and of whatever else stands in the vision. */
    private Vector2f room(Vector2f wanted, List<Vector2f> others, float turn) {
        for (int i = 0; i < 40; i++) {
            float r = 0.55f * FastMath.sqrt(i);
            float a = turn + i * 2.4f;
            Vector2f p = new Vector2f(wanted.x + r * FastMath.cos(a), wanted.y + r * FastMath.sin(a));
            if (ground.height(p.x, p.y) > Valley.WATER_LEVEL + 0.15f && others.stream().noneMatch(o -> o.distance(p) < 1.3f) && isClear(p)) {
                return p;
            }
        }
        return null;
    }

    private boolean isClear(Vector2f p) {
        for (float[] t : PropBuilder.TREES) {
            if (p.distance(new Vector2f(t[0], t[1])) < 1.6f) {
                return false;
            }
        }
        // Only what shows counts: stepping round the hidden rest of a wall would give it away.
        return haunts.stream().allMatch(h -> FastMath.sqr(h.x - p.x) + FastMath.sqr(h.z - p.y) > 1.1f);
    }

    private static Quaternion yaw(float radians) {
        return new Quaternion().fromAngleAxis(radians, Vector3f.UNIT_Y);
    }

    // --- what came of it ---------------------------------------------------------------------------

    public List<Standing> standing() {
        return standing;
    }

    /** Where feet kept the grass down. */
    public List<Worn> trodden() {
        return trodden;
    }

    public List<Sound> sounds() {
        return sounds;
    }

    /** Spots by something that has been uncovered, where somebody might be seen. The height is left at 0. */
    public List<Vector3f> haunts() {
        return haunts;
    }

    /** Whether nothing that stands here is tall enough to hide the one place from the other. */
    boolean canSee(Vector3f from, Vector3f to) {
        for (Standing s : standing) {
            if (s.piece().height() * s.scale().y < 1.2f) {
                continue;
            }
            Quaternion back = s.turn().inverse();
            Vector3f a = back.mult(from.subtract(s.at()));
            Vector3f b = back.mult(to.subtract(s.at()));
            float x = s.piece().length() * s.scale().x / 2 + 0.3f;
            float z = s.piece().depth() * s.scale().z / 2 + 0.3f;
            for (int i = 0; i <= 80; i++) {
                float t = i / 80f;
                if (Math.abs(FastMath.interpolateLinear(t, a.x, b.x)) < x && Math.abs(FastMath.interpolateLinear(t, a.z, b.z)) < z) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Dry land, out of the stream. */
    boolean isDry(float x, float z) {
        return ground.height(x, z) > Valley.WATER_LEVEL + 0.15f && valley.streamDistance(x, z) > valley.streamHalfWidth(z) + 0.5f;
    }
}
