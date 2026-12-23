package pop2.ui;

/**
 * What the developer view asks of the program around it (the role App plays for DeveloperView).
 */
interface DeveloperHost {

  /**
   * The human deity (1 or 2).
   */
  int getHumanDeity();

  /**
   * Escape: the level is given up, back to the main menu.
   */
  void quitToMenu();

  /**
   * G / Space: pause on or off (not after the level's end).
   */
  void togglePause();

  /**
   * Page up / down: the ticks per second one step (5 from 5 on) up or down; returns the new value.
   */
  int changeSpeed(int step);

  /**
   * The save game the level came from ("?": none).
   */
  String getSavePath();
}
