package pop2.logic;

/**
 * What the other parts of the object simulation may ask of the fights, above all: start one when two parties meet.
 * Implemented by {@link Fights}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface FightActions {

  /**
   * (01BA:81EA) Two parties meet: a fight starts (Helen charms instead).
   */
  void start(Figure attacker, Figure defender);
}
