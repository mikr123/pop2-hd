package pop2.ui;

/**
 * Which keys are down at the moment, kept as the original does it: its interrupt writes 1 to 0xC250 + scancode while a
 * key is down, and the game clears what it has used (01BA:C8A5). Also the names of the PC scancodes (set 1) the game
 * screen uses.
 */
public final class Keyboard {

  public static final int KEY_ESCAPE = 0x01;
  public static final int KEY_1 = 0x02;
  public static final int KEY_MINUS = 0x0C;
  public static final int KEY_EQUALS = 0x0D;
  public static final int KEY_TAB = 0x0F;
  public static final int KEY_R = 0x13;
  public static final int KEY_S = 0x1F;
  public static final int KEY_F = 0x21;
  public static final int KEY_G = 0x22;
  public static final int KEY_H = 0x23;
  public static final int KEY_J = 0x24;
  public static final int KEY_SHIFT = 0x2A;
  public static final int KEY_C = 0x2E;
  public static final int KEY_SLASH = 0x35;
  private static final int KEY_RIGHT_SHIFT = 0x36;
  public static final int KEY_ALT = 0x38;
  public static final int KEY_F1 = 0x3B;
  public static final int KEY_F7 = 0x41;
  public static final int KEY_F9 = 0x43;
  public static final int KEY_F10 = 0x44;
  public static final int KEY_HOME = 0x47;
  public static final int KEY_UP = 0x48;
  public static final int KEY_PAGE_UP = 0x49;
  public static final int KEY_LEFT = 0x4B;
  public static final int KEY_RIGHT = 0x4D;
  public static final int KEY_END = 0x4F;
  public static final int KEY_DOWN = 0x50;
  public static final int KEY_PAGE_DOWN = 0x51;

  /**
   * The keyboard table holds one entry per scancode.
   */
  private static final int KEY_COUNT = 0x80;

  private final boolean[] keys = new boolean[KEY_COUNT];

  /**
   * Any key but Shift has been pressed yet.
   */
  private boolean anyKeyPressed;

  /**
   * Tab went down and was used for a click since (else Tab alone switches the view).
   */
  private boolean tabClicked;

  /**
   * A key went down / up.
   */
  void keyEvent(int scancode, boolean down) {
    if (scancode <= 0 || scancode >= keys.length) {
      return;
    }
    keys[scancode] = down;
    if (down && scancode != KEY_SHIFT && scancode != KEY_RIGHT_SHIFT) {
      anyKeyPressed = true;
    }
    if (scancode == KEY_TAB && down) {
      tabClicked = false;
    }
  }

  boolean isHeld(int scancode) {
    return keys[scancode];
  }

  /**
   * The key is taken as used (cleared until it goes down again).
   */
  void release(int scancode) {
    keys[scancode] = false;
  }

  /**
   * Whether the key is down; it is taken as used then.
   */
  boolean take(int scancode) {
    final boolean held = keys[scancode];
    keys[scancode] = false;
    return held;
  }

  boolean isAnyKeyPressed() {
    return anyKeyPressed;
  }

  /**
   * Tab was used for a click (Tab + click: the test functions).
   */
  void markTabClicked() {
    tabClicked = true;
  }

  boolean isTabClicked() {
    return tabClicked;
  }
}
