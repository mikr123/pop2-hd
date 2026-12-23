package pop2.logic;

/**
 * One of the four openings in the crater of a volcano: as long as its cell holds lava, it throws out volcanic bombs.
 *
 * @param cellDx its cell, columns from the middle of the volcano
 * @param cellDy its cell, rows from the middle of the volcano
 * @param bombDx where its bombs start, columns from the middle of the volcano
 * @param bombDy where its bombs start, rows from the middle of the volcano
 */
record VolcanoVent(int cellDx, int cellDy, int bombDx, int bombDy) {
}
