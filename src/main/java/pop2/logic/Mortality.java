package pop2.logic;

/**
 * Dying: lets every part of the object simulation and the effects kill an object in the same proper way. Implemented by
 * {@link ObjectSimulation}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface Mortality {

  /**
   * An object dies: its deity loses popularity, a house gives its land back, heroes forget it; with keep false its
   * record is freed at once.
   */
  void die(Figure object, boolean keep);
}
