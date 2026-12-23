package pop2.logic;

/**
 * What the other parts of the object simulation may ask of the settlements, for example to found one or to give up its
 * land. Implemented by {@link Settlements}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface SettlementActions {

  /**
   * A walker settles: it becomes a house of size 0; false when the land does not hold one.
   */
  boolean found(Figure walker);

  /**
   * A house stops being a house: its walls and outbuildings go, its farmland becomes this tile.
   */
  void releaseLand(Figure house, int tileValue);

  /**
   * State SETTLEMENT: count the size, the statistics of the deity and the tick of the house.
   */
  StateResult tickHouse(Figure house);
}
