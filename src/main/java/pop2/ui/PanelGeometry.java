package pop2.ui;

import pop2.logic.Position;

/**
 * Where the map, the icons and the buttons lie on the game screen, to find out what a click hits. Numbers of the
 * original's click routines (01BA:1AC1 ff.) for the lo-res screen (320 x 200).
 */
final class PanelGeometry {

  /**
   * The height of the lo-res screen.
   */
  static final int LOW_RES_HEIGHT = 200;

  /**
   * FULL SCREEN: the panel on the left, 32 pixels wide. From the top: the map (one pixel per two cells) down to y 0x20,
   * the element icons in rows of 0x18 pixels from 0x21, the effect icons from 0x68 and the buttons from 0x98; the icons
   * are 16 pixels wide, two in a row.
   */
  static final int FULL_PANEL_WIDTH = 0x20;

  static final int FULL_MAP_BOTTOM = 0x20;
  static final int FULL_ELEMENTS_TOP = 0x21;
  static final int FULL_ELEMENT_ROW = 0x18;
  static final int FULL_EFFECTS_TOP = 0x68;
  static final int FULL_BUTTONS_TOP = 0x98;

  /**
   * The normal layout: the corner of the overview map (two lo-res pixels per cell across).
   */
  static final int MAP_LEFT = 0x44;

  static final int MAP_TOP = 4;

  /**
   * The normal layout: the corner of the diamond of the six buttons on the right; a button's key is four times its
   * number.
   */
  private static final int BUTTONS_LEFT = 0x13D;

  private static final int BUTTONS_TOP = 0x8C;
  private static final int LAST_BUTTON_KEY = 0x18;

  /**
   * The normal layout: the start of the diagonal rows of the element icons and of the effect icons.
   */
  static final int ELEMENTS_LEFT = 0x3B;

  static final int ELEMENTS_TOP = 0x89;
  static final int EFFECTS_LEFT = 0x2A;
  static final int EFFECTS_TOP = 0x97;

  private PanelGeometry() {
  }

  /**
   * Is the lo-res point on the FULL SCREEN panel drawn at this scale (below it lies the land)?
   */
  static boolean isOnFullPanel(int lowResX, int lowResY, int panelScale) {
    return 0 <= lowResX && lowResX < FULL_PANEL_WIDTH * panelScale && lowResY < LOW_RES_HEIGHT * panelScale;
  }

  /**
   * Does the cell lie on the map?
   */
  static boolean isOnMap(int cellX, int cellY) {
    return 0 <= cellX && cellX < Position.MAP_CELLS && 0 <= cellY && cellY < Position.MAP_CELLS;
  }

  /**
   * (01BA:1BD8) The FULL SCREEN button (1 globe, 2 "?", 3 join, 4 fight, 5 settle, 6 papal magnet) at a point of the
   * button rows; 0: none.
   */
  static int fullPanelButton(int lowResX, int lowResY) {
    return switch (4 * (lowResX / 16 + 1) + Math.floorDiv(lowResY - FULL_BUTTONS_TOP, 16)) {
      case 4 -> 6;
      case 5 -> 4;
      case 6 -> 2;
      case 8 -> 5;
      case 9 -> 3;
      case 10 -> 1;
      default -> 0;
    };
  }

  /**
   * (01BA:1C4F) The button of the normal layout's diamond (numbered as fullPanelButton) at a point; 0: none.
   */
  static int diamondButton(int lowResX, int lowResY) {
    final int buttonX = Math.floorDiv(lowResX - BUTTONS_LEFT, 2);
    final int buttonY = lowResY - BUTTONS_TOP;
    if (buttonX + buttonY >= 0 && buttonY - buttonX >= 0) {
      final int key = 4 * ((buttonY - buttonX) / 16) + (buttonX + buttonY) / 16;
      if (key <= LAST_BUTTON_KEY && key % 4 == 0 && key != 0) {
        return key / 4;
      }
    }
    return 0;
  }
}
