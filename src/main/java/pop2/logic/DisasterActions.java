package pop2.logic;

/**
 * What the other parts of the game may ask to be done to the victims of the effects. Implemented by {@link Disasters}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface DisasterActions {

  /**
   * A house catches fire (unless it burns or is a ruin already).
   */
  void burnHouse(Figure house);
}
