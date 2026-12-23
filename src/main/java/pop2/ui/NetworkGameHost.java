package pop2.ui;

import pop2.logic.Game;

/**
 * What the two-player game (NetworkGame) asks of the program (App).
 */
interface NetworkGameHost {

  Game getGame();

  GameScreen getScreen();

  /**
   * The ticks per second chosen (PC SPEED).
   */
  int getTicksPerSecond();

  /**
   * SMOOTH: the positions before the next tick.
   */
  void takeSmoothSnapshot();

  /**
   * One game tick with everything around it (sound, messages, the level's end).
   */
  void step();

  /**
   * SMOOTH: how far time has gone towards the next tick.
   */
  void setSmoothAlpha(double smoothAlpha);

  /**
   * The level received from the other computer replaces this one: pictures, view and palette follow it.
   */
  void prepareReceivedLevel();

  /**
   * The game screen opens and the level begins.
   */
  void beginPlay();

  /**
   * The two-player game is over (NetworkGame has cleaned up).
   */
  void endNetworkGame();

  /**
   * No game came about: the window TWO PLAYER GAME shows why.
   */
  void showNetworkFailure(String message);

  /**
   * The game was running: a message (the original's requester of LANDSCAPES ARE INCOMPATIBLE) waits for OK, the game
   * stands still until then.
   */
  void showNetworkMessage(String message);
}
