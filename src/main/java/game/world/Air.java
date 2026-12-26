package game.world;

import com.jme3.math.ColorRGBA;

/**
 * The light and weather of another age. {@link Daylight} is today's.
 *
 * @param mist      colour of far-off things
 * @param glow      the same, looking towards the sun
 * @param thickness how quickly the distance fades; today it is {@link HazeFilter#CLEAR}
 * @param lying     how much mist lies along the ground, 0 to 1
 * @param colour    how strong colours are; today it is {@link GradeFilter#STORYBOOK}
 */
public record Air(ColorRGBA sun, ColorRGBA sky, ColorRGBA ground, ColorRGBA mist, ColorRGBA glow, float thickness, float lying, float colour) {
}
