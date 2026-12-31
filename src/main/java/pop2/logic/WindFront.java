package pop2.logic;

/**
 * Which part of the map a wind blows over, and where to.
 *
 * @param stepX its direction along the map's x axis: -1, 0 or 1
 * @param stepY the same along the y axis
 * @param start it blows over all places with stepX * x + stepY * y &gt;= start (cells)
 */
public record WindFront(int stepX, int stepY, int start) {
}
