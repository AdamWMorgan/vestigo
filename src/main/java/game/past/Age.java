package game.past;

import game.artefact.Era;
import game.world.Air;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Everything needed to show one age of the valley. Another age is another one of these: nothing else has to
 * change, unless it wants a shape that {@link Form} does not have yet.
 *
 * @param figure the people of the time, only ever glimpsed
 */
public record Age(Era era, Air air, List<Raising> raisings, List<Touch> touches, Piece figure) {

    /** Every model any age needs, once each. */
    public static List<Piece> pieces() {
        Map<String, Piece> all = new TreeMap<>();
        for (Age age : List.of(RomanAge.AGE)) {
            Stream<Piece> built = age.raisings.stream().flatMap(r -> Stream.concat(r.run().stream(), Stream.of(r.roof(), r.gable(), r.crown()).filter(p -> p != null)));
            Stream.concat(Stream.concat(built, age.touches.stream().map(Touch::piece)), Stream.of(age.figure)).forEach(p -> all.putIfAbsent(p.meshKey(), p));
        }
        return List.copyOf(all.values());
    }
}
