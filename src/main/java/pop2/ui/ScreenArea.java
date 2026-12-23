package pop2.ui;

/**
 * A rectangle on the screen in points, for example the area in which a text is drawn.
 *
 * @param x left edge
 * @param y top edge
 * @param width pixels across
 * @param height pixels down
 */
public record ScreenArea(int x, int y, int width, int height) {
}
