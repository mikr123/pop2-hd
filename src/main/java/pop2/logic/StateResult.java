package pop2.logic;

/**
 * What the method for an object's state tells ObjectSimulation when it is done: whether the object is finished for this
 * tick or has to be handled once more because its state changed, and whether its people count for the population of the
 * deity.
 */
enum StateResult {

  /**
   * The state changed: dispatch again at once.
   */
  NEXT,

  /**
   * Check the terrain hazards, then dispatch again (the original's jump back to 01BA:66EE).
   */
  AGAIN,

  /**
   * Done; the people do not count for the owner.
   */
  NO,

  /**
   * Done; the people count for the owner.
   */
  YES,

  /**
   * No handler for the state (should not happen).
   */
  UNHANDLED
}
