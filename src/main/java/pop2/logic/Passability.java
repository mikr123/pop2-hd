package pop2.logic;

/**
 * The answer to the question whether a walker can step onto a cell, and if not, why: the reason decides what he does
 * next.
 */
enum Passability {

  /**
   * The cell can be entered.
   */
  FREE,
  /**
   * The cell lies outside the 64 x 64 map.
   */
  OFF_MAP,
  /**
   * Water, or ground that Perseus avoids (fungus, crack, font, swamp, lava crater).
   */
  WATER,
  /**
   * A rock or an enemy wall that holds.
   */
  BLOCKED;

  /**
   * True for {@link #FREE}.
   */
  boolean isFree() {
    return this == FREE;
  }
}
