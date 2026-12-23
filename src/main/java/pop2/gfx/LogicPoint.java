package pop2.gfx;

/**
 * A point on the close-up in the original's units, which are twice as coarse as the points of the 640 x 400 screen.
 *
 * @param x logic pixels to the right
 * @param y logic pixels down
 */
public record LogicPoint(int x, int y) {
}
