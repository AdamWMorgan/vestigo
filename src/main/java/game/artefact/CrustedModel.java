package game.artefact;

import com.jme3.material.Material;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;

import java.util.List;

/**
 * A find still wearing the field: the clean model, a coat of soil hugging it, and loose clods.
 *
 * @param node  everything, in unit size (longest side = 1)
 * @param coat  the soil; its mesh lies in {@code node}'s own space
 * @param clods lumps on top, positioned in {@code node}'s space
 * @param soils the materials of coat and clods (Shaders/Crust.j3md), unique to this copy
 */
public record CrustedModel(Node node, Geometry coat, List<Geometry> clods, List<Material> soils) {
}
