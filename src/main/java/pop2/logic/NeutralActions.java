package pop2.logic;

/**
 * What the other parts of the game may ask of the neutral creatures. Implemented by {@link NeutralCreatures}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface NeutralActions {

  /**
   * (01BA:6F79) A walker moved into object slot 200 or 280: at most every 100 ticks a creature appears.
   */
  void appearIfCrowded(Figure walker);

  /**
   * (01BA:88FC) A creature of this type at a cell; false when the object table is full.
   */
  boolean create(int x, int y, NeutralType type);
}
