package pop2.logic;

/**
 * The part of the map that has changed (both edges included). The overview map draws only this part again instead of
 * the whole land.
 *
 * @param left first column
 * @param top first row
 * @param right last column
 * @param bottom last row
 */
public record LandRect(int left, int top, int right, int bottom) {
}
