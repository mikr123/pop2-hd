package pop2.ui;

/**
 * The corner point of the land under the mouse and where the original draws its cross.
 *
 * @param x column of the point
 * @param y row of the point
 * @param screenX lo-res screen x of the point (mouse x + 8; 0xB374)
 * @param screenY lo-res screen y of the point with its height (0xB376)
 */
record PickedPoint(int x, int y, int screenX, int screenY) {
}
