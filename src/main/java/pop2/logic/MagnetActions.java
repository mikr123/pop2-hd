package pop2.logic;

/**
 * What the other parts of the game may ask of the papal magnets, for example to move one or to react to the loss of a
 * leader. Implemented by {@link PapalMagnet}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface MagnetActions {

  /**
   * State GO_TO_MAGNET: the walker walks to its deity's magnet (paid: the upkeep of this tick is paid already).
   */
  StateResult goToMagnet(Figure walker, boolean paid);

  /**
   * (01BA:BE8D) The leader loses its office; the magnet jumps to where it stood.
   */
  void loseLeader(Figure object);

  /**
   * (01BA:BDC8) Puts the deity's magnet on a cell, clamped to the map.
   */
  void moveTo(int owner, int x, int y);
}
