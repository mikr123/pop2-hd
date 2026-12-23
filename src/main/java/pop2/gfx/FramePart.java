package pop2.gfx;

/**
 * One part of a figure's picture. An animation frame can consist of several sprites, for example a body and a flag;
 * this says which sprite, and where it lies relative to the anchor of the figure.
 *
 * @param dx logic pixels to the right of the anchor
 * @param dy logic pixels below the anchor
 * @param sprite the sprite number
 */
public record FramePart(int dx, int dy, int sprite) {
}
