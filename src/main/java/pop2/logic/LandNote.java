package pop2.logic;

/**
 * A changed cell of the land, noted while a level is played; the progress picture after a won level replays these
 * changes.
 *
 * @param x column
 * @param y row
 * @param tile the tile at that time
 */
public record LandNote(int x, int y, int tile) {
}
