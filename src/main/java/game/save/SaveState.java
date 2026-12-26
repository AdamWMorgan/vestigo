package game.save;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import game.GameSession;
import game.artefact.ArtefactCatalog;
import game.artefact.BuriedArtefact;
import game.artefact.ConditionGrade;
import game.artefact.Era;
import game.artefact.Feature;
import game.artefact.FindLog;
import game.artefact.FindSpot;
import game.artefact.Specimen;
import game.land.LandPlan;
import game.land.Part;
import game.mystery.Casebook;
import game.mystery.Clue;
import game.mystery.Tales;
import game.people.Keepsake;
import game.people.Person;
import game.people.Voice;
import game.player.Kit;
import game.player.PlayerState;
import game.trench.Layer;
import game.trench.Trench;
import game.ui.HudState;
import game.world.Excavations;
import game.world.TrenchSite;
import game.world.TrenchWorks;
import game.world.WorldState;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Puts a saved season back as it was, without any fuss, and keeps the save up to date from then on:
 * after each find, each cleaning, each refill, each sale, each find laid back, each upgrade, each step of a
 * trench, each page of the notebook, each change of mind, each new season, and when the game closes.
 * Attached last, once everything it restores is there.
 */
public final class SaveState extends BaseAppState {
    private static final Logger LOG = Logger.getLogger(SaveState.class.getName());
    /** Metres within which a buried thing counts as the one in the save. */
    private static final float SAME_PLACE = 0.05f;

    private final SaveSlot slot;
    /** Entries this version cannot name, carried along untouched so that a later one still can. */
    private final List<SaveGame.Find> strangers = new ArrayList<>();
    private final List<SaveGame.Discovery> oddities = new ArrayList<>();
    /** Pages about questions this version does not ask, or not there. */
    private final List<SaveGame.Mystery> riddles = new ArrayList<>();
    private GameSession session;
    private PlayerState player;
    private Excavations excavations;
    private boolean warned;

    public SaveState(SaveSlot slot) {
        this.slot = slot;
    }

    @Override
    protected void initialize(Application app) {
        session = getState(GameSession.class);
        player = getState(PlayerState.class);
        excavations = getState(WorldState.class).excavations();
        if (slot.saved() != null) {
            restore(slot.saved());
        }
        if (slot.notice() != null) {
            getState(HudState.class).hint(slot.notice(), 12);
        }
        session.finds().onFind(e -> save());
        session.finds().onClean(e -> save());
        session.finds().onSale(this::save);
        session.finds().onReturn(this::save);
        session.finds().onDiscovery(this::save);
        session.trenches().onChange(this::save);
        session.kit().onChange(this::save);
        session.notebook().onChange(this::save);
        session.casebook().onChange(this::save);
        excavations.onRefill(this::save);
        session.onSeason(this::save);
    }

    private void restore(SaveGame saved) {
        ArtefactCatalog catalog = new ArtefactCatalog();
        session.people().restore(saved.people.stream()
                .map(p -> new Person(Voice.valueOf(p.voice), p.came, p.seasons, p.lines, p.last)).toList());
        session.keepsakes().restore(saved.keepsakes.stream().map(k -> new Keepsake(
                new Specimen(catalog.byId(k.id), ConditionGrade.valueOf(k.condition), k.grain), FindSpot.valueOf(k.spot), k.x, k.z, k.depth,
                k.left, k.by)).toList());
        int moved = 0;
        for (SaveGame.Find f : saved.finds) {
            FindLog.Entry entry;
            try {
                Specimen specimen = new Specimen(catalog.byId(f.id), ConditionGrade.valueOf(f.condition), f.grain);
                String layer = f.layer.isEmpty() ? "" : Layer.valueOf(f.layer).name();
                entry = new FindLog.Entry(specimen, FindSpot.valueOf(f.spot), f.x, f.z, f.depthCm, f.tidy, f.trench, layer, f.source,
                        f.season, f.keepsake);
            } catch (IllegalArgumentException e) {
                LOG.warning(() -> "Leaving a find out of the journal, but keeping it in the save: " + e.getMessage());
                strangers.add(f);
                continue;
            }
            session.finds().restore(entry, f.cleaned, f.sold, f.soldFor, f.returned, f.left);
            if (!f.trench.isEmpty() || f.season != saved.season || entry.isKeepsake()) {
                continue; // a trench remembers what came out of it, other seasons buried other things, and keepsakes belong to none
            }
            BuriedArtefact buried = stillBuried(f.id, f.x, f.z);
            if (buried != null) {
                buried.markRecovered();
            } else {
                moved++;
            }
        }
        for (SaveGame.Discovery d : saved.discoveries) { // before the trenches, which look for them here
            try {
                FindLog.Discovery known = new FindLog.Discovery(d.part, Feature.valueOf(d.feature), d.trenches, d.seen,
                        FindSpot.valueOf(d.spot), d.x, d.z, d.yaw, d.depthCm, d.after, d.season);
                session.finds().restore(known);
                if (session.plan().part(d.part) == null) {
                    session.plan().keep(asFound(known));
                }
            } catch (IllegalArgumentException e) {
                LOG.warning(() -> "Leaving a discovery out of the journal, but keeping it in the save: " + e.getMessage());
                oddities.add(d);
            }
        }
        session.trenches().restoreTaken(saved.taken);
        session.finds().restorePurse(saved.purse);
        session.notebook().restore(saved.notebook.noticed, saved.notebook.loose, saved.notebook.read, saved.notebook.moments,
                saved.notebook.chapters);
        session.gather();
        session.kit().restore(Kit.Part.COIL, saved.detector.coil);
        session.kit().restore(Kit.Part.POINTER, saved.detector.pointer);
        for (SaveGame.Hole h : saved.holes) {
            excavations.restore(h.x, h.z, h.radius, h.spoilAngle, h.shape, h.refilled);
        }
        for (SaveGame.Trench t : saved.trenches) { // all of them before the first is opened
            session.trenches().disturb(site(t), t.layers);
        }
        for (SaveGame.Trench t : saved.trenches) { // after the holes, which they may have swallowed
            session.trenches().restore(site(t), t.paid, t.begun, t.layers, t.filled);
        }
        saved.mysteries.forEach(this::restore);
        session.casebook().catchUp();
        if (!saved.finds.isEmpty() || !saved.trenches.isEmpty()) {
            getState(HudState.class).hint("", 0); // no need to explain walking again
        }
        player.place(saved.player.x, saved.player.z, saved.player.yaw, saved.player.pitch);
        int finds = session.finds().entries().size();
        int elsewhere = moved;
        LOG.info(() -> "Restored " + finds + " finds and " + saved.holes.size() + " holes and " + saved.trenches.size() + " trenches"
                + (elsewhere == 0 ? "" : "; " + elsewhere + " finds no longer match anything in the ground, and stay in the journal"));
    }

    private static TrenchSite site(SaveGame.Trench t) {
        return new TrenchSite(t.name, t.x, t.z, t.yaw, t.length / 2, t.width / 2);
    }

    private void restore(SaveGame.Mystery m) {
        LandPlan.Story story = session.plan().stories().get(m.place);
        if (story == null || !story.riddle().equals(m.riddle)) {
            LOG.warning(() -> "Leaving a page out of the journal, but keeping it in the save: nobody asks that about " + m.place);
            riddles.add(m);
            return;
        }
        List<Casebook.Note> notes = new ArrayList<>();
        int after = m.after;
        for (int i = 0; i < m.notes.size(); i++) {
            Clue clue = Tales.riddle(m.riddle).clue(m.notes.get(i).clue);
            if (clue != null) {
                notes.add(new Casebook.Note(clue, m.notes.get(i).by));
            } else if (i < m.after) {
                after--;
            }
        }
        session.casebook().restore(m.place, m.riddle, notes, m.answer, m.by, after, m.again);
    }

    /**
     * Something the land's own plan knows nothing of: it was uncovered before there was one, or the plan has
     * been tuned since. Where it lay is known, but for a floor, a road or a ditch the size is a guess.
     */
    private static Part asFound(FindLog.Discovery d) {
        TrenchSite axes = new TrenchSite("", d.x(), d.z(), d.yaw());
        float halfX = Math.max(d.feature().halfX, 0.68f);
        float halfZ = Math.max(d.feature().halfZ, 0.36f);
        return new Part(d.part(), d.trenches().get(0), d.feature(), Era.ROMAN, d.depthCm(), TrenchWorks.CLAY,
                List.of(axes.toWorld(-halfX, 0), axes.toWorld(halfX, 0)), halfZ);
    }

    /** By kind and place, because the burial order changes whenever burials are tuned. */
    private BuriedArtefact stillBuried(String id, float x, float z) {
        for (BuriedArtefact b : session.burials().all()) {
            if (!b.isRecovered() && b.definition.id().equals(id) && Math.hypot(b.x - x, b.z - z) <= SAME_PLACE) {
                return b;
            }
        }
        return null;
    }

    private void save() {
        if (!slot.write(capture()) && !warned) {
            warned = true;
            getState(HudState.class).hint("Couldn't save just now. The log says why", 8);
        }
    }

    private SaveGame capture() {
        SaveGame game = new SaveGame();
        game.seed = session.seed();
        game.season = session.season();
        game.purse = session.finds().purse();
        game.detector.coil = session.kit().fitted(Kit.Part.COIL);
        game.detector.pointer = session.kit().fitted(Kit.Part.POINTER);
        game.notebook.noticed = session.notebook().isNoticed();
        game.notebook.loose = session.notebook().loose();
        game.notebook.read = session.notebook().pagesRead();
        game.notebook.moments = List.copyOf(session.notebook().moments());
        game.notebook.chapters = session.notebook().chaptersRead();
        for (Person p : session.people().all()) {
            SaveGame.Person s = new SaveGame.Person();
            s.voice = p.voice().name();
            s.came = p.came();
            s.seasons = p.seasons();
            s.lines = p.lines();
            s.last = p.last();
            game.people.add(s);
        }
        for (Keepsake k : session.keepsakes().all()) {
            SaveGame.Keepsake s = new SaveGame.Keepsake();
            s.id = k.specimen().definition().id();
            s.condition = k.specimen().condition().name();
            s.grain = k.specimen().grain();
            s.spot = k.spot().name();
            s.x = k.x();
            s.z = k.z();
            s.depth = k.depth();
            s.left = k.left();
            s.by = k.by();
            game.keepsakes.add(s);
        }
        game.player.x = player.feet().x;
        game.player.z = player.feet().z;
        game.player.yaw = player.yaw();
        game.player.pitch = player.pitch();
        for (FindLog.Entry e : session.finds().entries()) {
            SaveGame.Find f = new SaveGame.Find();
            f.id = e.definition().id();
            f.condition = e.specimen().condition().name();
            f.grain = e.specimen().grain();
            f.spot = e.spot().name();
            f.x = e.x();
            f.z = e.z();
            f.depthCm = e.depthCm();
            f.tidy = e.tidy();
            f.cleaned = e.isCleaned();
            f.sold = e.isSold();
            f.soldFor = e.soldFor();
            f.returned = e.isReturned();
            f.left = e.isLeft();
            f.keepsake = e.keepsake();
            f.trench = e.trench();
            f.layer = e.layer();
            f.source = e.source();
            f.season = e.season();
            game.finds.add(f);
        }
        game.finds.addAll(strangers);
        for (FindLog.Discovery d : session.finds().discoveries()) {
            SaveGame.Discovery s = new SaveGame.Discovery();
            s.part = d.part();
            s.feature = d.feature().name();
            s.trenches = d.trenches();
            s.seen = d.seen();
            s.spot = d.spot().name();
            s.x = d.x();
            s.z = d.z();
            s.yaw = d.yaw();
            s.depthCm = d.depthCm();
            s.after = d.after();
            s.season = d.season();
            game.discoveries.add(s);
        }
        game.discoveries.addAll(oddities);
        game.taken = session.trenches().taken();
        for (Casebook.Case c : session.casebook().cases()) {
            SaveGame.Mystery m = new SaveGame.Mystery();
            m.place = c.place();
            m.riddle = c.riddle().id();
            for (Casebook.Note n : c.notes()) {
                SaveGame.Jotting j = new SaveGame.Jotting();
                j.clue = n.clue().id();
                j.by = n.by();
                m.notes.add(j);
            }
            m.answer = c.answer() == null ? "" : c.answer().id();
            m.by = c.by();
            m.after = c.after();
            m.again = c.again();
            game.mysteries.add(m);
        }
        riddles.stream().filter(r -> game.mysteries.stream().noneMatch(m -> m.place.equals(r.place))).toList().forEach(game.mysteries::add);
        for (Excavations.Pit pit : excavations.dug()) {
            if (game.finds.stream().noneMatch(f -> f.season == game.season && Math.hypot(f.x - pit.x(), f.z - pit.z()) <= SAME_PLACE)) {
                continue; // closing the game mid-dig: the find stays put, so the turf does too
            }
            SaveGame.Hole h = new SaveGame.Hole();
            h.x = pit.x();
            h.z = pit.z();
            h.radius = pit.radius();
            h.spoilAngle = pit.spoilAngle();
            h.shape = pit.shape();
            h.refilled = pit.isRefilled();
            game.holes.add(h);
        }
        for (Trench trench : session.trenches().all()) {
            SaveGame.Trench t = new SaveGame.Trench();
            t.name = trench.site().name();
            t.x = trench.site().x();
            t.z = trench.site().z();
            t.yaw = trench.site().yaw();
            t.length = 2 * trench.site().halfX();
            t.width = 2 * trench.site().halfZ();
            t.paid = trench.paid();
            t.begun = trench.isBegun();
            t.layers = trench.layers();
            t.filled = trench.filled();
            game.trenches.add(t);
        }
        return game;
    }

    @Override
    protected void cleanup(Application app) {
        slot.write(capture());
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
