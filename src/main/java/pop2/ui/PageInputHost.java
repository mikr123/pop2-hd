package pop2.ui;

/**
 * What the clicks and keys on the screens ask of the program (App).
 */
interface PageInputHost extends PageHost, NetworkPageHost {

  /**
   * OK on the result of the level.
   */
  void confirmResult();

  /**
   * OK on the message of the ended two-player game: the game goes on (against the computer).
   */
  void closeNetworkMessage();
}
