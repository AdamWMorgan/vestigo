package game.people;

import com.jme3.math.Vector2f;
import game.artefact.ArtefactCatalog;
import game.artefact.BuriedArtefact;
import game.artefact.ConditionGrade;
import game.artefact.FindLog;
import game.artefact.FindSpot;
import game.artefact.Specimen;
import game.world.Obstacles;
import game.world.Valley;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** What has been left in this meadow on purpose. It belongs to the land and not to a season, so no winter moves it. */
public final class Keepsakes {
    /** Whole seasons that must pass before the detector hears one. */
    public static final int SILENT = 3;
    /** After this many the ground has had a second go at it. */
    private static final int LONG_AGO = 8;
    private static final float DEPTH = 0.16f;

    private final List<Keepsake> all = new ArrayList<>();

    /** @param seed decides where the first writer left theirs: at the foot of the old field wall, where M. sat */
    public Keepsakes(Valley valley, Obstacles obstacles, ArtefactCatalog catalog, long seed) {
        SplittableRandom rnd = new SplittableRandom(seed ^ 0x4D2E4D2E4D2EL);
        Specimen tin = new Specimen(catalog.byId(ArtefactCatalog.FLAT_TIN), ConditionGrade.CORRODED, rnd.nextInt());
        Vector2f at = footOfWall(valley, obstacles, rnd);
        all.add(new Keepsake(tin, FindSpot.OLD_WALL, at.x, at.y, DEPTH, 0, Keepsake.FIRST_WRITER));
    }

    private static Vector2f footOfWall(Valley valley, Obstacles obstacles, SplittableRandom rnd) {
        while (true) {
            Vector2f[] run = Valley.WALL[rnd.nextInt(2)];
            int s = rnd.nextInt(run.length - 1);
            Vector2f p = new Vector2f().interpolateLocal(run[s], run[s + 1], (float) rnd.nextDouble()).addLocal(0, 1.5f);
            if (p.distance(Valley.BENCH) > 4 && !obstacles.blockedFromTheStart(p.x, p.y, 0.5f) && valley.trackDistance(p.x, p.y) > 1.5f
                    && valley.streamDistance(p.x, p.y) > valley.streamHalfWidth(p.y) + 2) {
                return p;
            }
        }
    }

    /** Which part of the valley's story this spot belongs to. */
    public static FindSpot spot(Valley valley, float x, float z) {
        if (valley.wallDistance(x, z) < 5) {
            return FindSpot.OLD_WALL;
        }
        if (Math.abs(z - Valley.FORD_Z) < 10 && valley.streamDistance(x, z) < valley.streamHalfWidth(z) + 6) {
            return FindSpot.FORD;
        }
        if (valley.southLimit(x) - z < 7) {
            return FindSpot.BOUNDARY;
        }
        return valley.fortDistance(x, z) < 3 ? FindSpot.EARTHWORK : FindSpot.MEADOW;
    }

    /** One of the player's own things, as it is on the day they leave it. */
    public static Specimen own(ArtefactCatalog catalog, String id, long seed, long season) {
        return new Specimen(catalog.byId(id), ConditionGrade.WORN, new SplittableRandom(seed + season * 7919 + id.hashCode()).nextInt());
    }

    public void leave(Specimen specimen, FindSpot spot, float x, float z, long season, int by) {
        all.add(new Keepsake(specimen, spot, x, z, DEPTH, season, by));
    }

    public Keepsake get(int index) {
        return all.get(index);
    }

    public List<Keepsake> all() {
        return Collections.unmodifiableList(all);
    }

    /** Puts them back where an earlier visit had them. Nothing saved means the first writer's is where it always was. */
    public void restore(List<Keepsake> saved) {
        if (!saved.isEmpty()) {
            all.clear();
            all.addAll(saved);
        }
    }

    /**
     * What the detector can hear of them by now.
     *
     * @param remembered whether the old notebook has given up its last page: the answer never comes before the question
     */
    public List<BuriedArtefact> audible(long season, boolean remembered, FindLog finds) {
        List<BuriedArtefact> ringing = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            Keepsake k = all.get(i);
            int index = i;
            boolean first = k.by() == Keepsake.FIRST_WRITER;
            if ((first ? remembered : season > k.left() + SILENT) && finds.entries().stream().noneMatch(e -> e.keepsake() == index)) {
                int times = first ? 0 : season > k.left() + LONG_AGO ? 2 : 1;
                ringing.add(new BuriedArtefact(k.specimen().aged(times), k.spot(), k.x(), k.z(), k.depth(), i));
            }
        }
        return ringing;
    }
}
