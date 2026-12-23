package pop2.logic;

/**
 * What the other parts of the object simulation may ask of the walkers: decide where to go, pay their upkeep, take a
 * step towards a goal, join each other. Implemented by {@link Walkers}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface WalkerActions {

  /**
   * State DECIDE: where the walker goes next (settle, join, fight, go to the magnet).
   */
  StateResult decide(Figure walker);

  /**
   * Pays the owner's upkeep from the walker's people; false when the walker died of it.
   */
  boolean payUpkeep(Figure walker);

  /**
   * (01BA:C36F) One step towards a cell, around water, rocks and walls; returns the steps of the move.
   */
  int aimAroundObstacles(Figure walker, int targetX, int targetY);

  /**
   * A walker moves into another walker or house of its deity.
   */
  void join(Figure source, Figure target);
}
