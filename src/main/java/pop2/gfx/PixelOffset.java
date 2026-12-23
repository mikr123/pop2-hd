package pop2.gfx;

/**
 * A shift in points of the screen, for example of a figure that is drawn between two ticks (smooth movement).
 *
 * @param dx pixels to the right
 * @param dy pixels down
 */
public record PixelOffset(int dx, int dy) {
}
