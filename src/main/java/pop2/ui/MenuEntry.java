package pop2.ui;

import pop2.text.Text;

/**
 * The entries of the main menu from top to bottom. In the original they are part of the 320 x 200 title picture, 11
 * rows each.
 */
public enum MenuEntry {

  CREATE_YOUR_DEITY,
  CONQUEST_GAME,
  CUSTOM_GAME,
  TWO_PLAYER_GAME,
  LOAD_GAME,
  QUIT_TO_DOS;

  private static final int LEFT = 84;
  private static final int RIGHT = 236;
  private static final int TOP = 83;
  private static final int HEIGHT = 11;

  /**
   * The entry under a point of the 640 x 400 screen, or null.
   */
  static MenuEntry at(int x, int y) {
    final int column = Math.floorDiv(x, 2);
    final int row = Math.floorDiv(Math.floorDiv(y, 2) - TOP, HEIGHT);
    return column < LEFT || column > RIGHT || row < 0 || row >= values().length ? null : values()[row];
  }

  /**
   * The middle of the entry on the 640 x 400 screen: a click there chooses it, whatever picture shows the menu.
   */
  public ScreenPoint getPlace() {
    return new ScreenPoint(LEFT + RIGHT, 2 * (TOP + ordinal() * HEIGHT) + HEIGHT);
  }

  /**
   * The name to show, in the program's language.
   */
  public String getLabel() {
    return Text.get("menu." + name());
  }
}
