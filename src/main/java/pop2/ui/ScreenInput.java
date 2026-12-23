package pop2.ui;

import pop2.logic.Command;

/**
 * What the game screen needs of the mouse and keyboard handling (the role {@link Controls} plays for it).
 */
public interface ScreenInput {

  /**
   * True while the game screen is the screen shown.
   */
  boolean isActive();

  /**
   * The original's tool 0xB37C (the command number of most tools).
   */
  Command getTool();

  /**
   * The mouse x on the lo-res screen.
   */
  int getMouseX();

  /**
   * The mouse y on the lo-res screen.
   */
  int getMouseY();

  /**
   * The pointer picture by the tool; current: the one shown so far (kept for some tools).
   */
  int choosePointer(int tick, int current);

  /**
   * Called before each tick of the game: the storm cloud follows the mouse, held buttons act again.
   */
  void beforeTick();
}
