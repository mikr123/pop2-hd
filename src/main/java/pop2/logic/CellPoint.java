package pop2.logic;

/**
 * A place on the map given by column and row: a cell, or a corner point of the land. Lets a method return both numbers
 * at once.
 *
 * @param x column 0 - 63
 * @param y row 0 - 63
 */
public record CellPoint(int x, int y) {
}
