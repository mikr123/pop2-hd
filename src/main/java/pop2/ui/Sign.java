package pop2.ui;

/**
 * The characters of a requester text (125C): below 0x80 plain text, from 0x80 on the frame, the buttons and the fields
 * that the code fills in. Each character is a 16 x 16 glyph of the font.
 */
final class Sign {

  /**
   * The first character with a glyph (the space).
   */
  static final int SPACE = 0x20;

  /**
   * The knob of a slider.
   */
  static final int SLIDER_KNOB = 0x67;

  /**
   * A tick in a check box or rule mark ('y').
   */
  static final int TICK = 0x79;

  /**
   * A cross in a rule mark ('z').
   */
  static final int CROSS = 0x7A;

  /**
   * The first frame and button character; the plain text lies below.
   */
  private static final int FIRST_SPECIAL = 0x80;

  /**
   * The top left corner of the frame (the first character of a requester).
   */
  static final int FRAME_TOP_LEFT = 0x80;

  /**
   * The further frame characters: the other corners, the left / right edge and the bottom edge.
   */
  static final int FRAME_TOP_RIGHT = 0x82;

  static final int FRAME_LEFT = 0x83;
  static final int FRAME_BOTTOM_LEFT = 0x85;
  static final int FRAME_BOTTOM = 0x86;
  static final int FRAME_BOTTOM_RIGHT = 0x87;
  static final int FRAME_RIGHT = 0xA1;

  /**
   * A hotspot of its own (click class of a check box).
   */
  static final int HOTSPOT = 0x84;

  /**
   * A mark that is off (the code shows TOGGLE_ON when it is on).
   */
  static final int TOGGLE_OFF = 0x88;

  /**
   * A mark that is on.
   */
  static final int TOGGLE_ON = 0x89;

  /**
   * The arrow that steps back.
   */
  static final int ARROW_BACK = 0x8A;

  /**
   * The arrow that steps forward.
   */
  static final int ARROW_FORWARD = 0x8B;

  /**
   * The left end of a slider.
   */
  static final int SLIDER_START = 0x8D;

  /**
   * The middle of a slider.
   */
  static final int SLIDER_MIDDLE = 0x8E;

  /**
   * The right end of a slider.
   */
  static final int SLIDER_END = 0x8F;

  /**
   * The trademark sign (ABOUT).
   */
  static final int TRADEMARK = 0x91;

  /**
   * The top row of a button: left corner, edge, right corner.
   */
  static final int BUTTON_TOP_LEFT = 0x93;

  static final int BUTTON_TOP = 0x94;
  static final int BUTTON_TOP_RIGHT = 0x95;

  /**
   * The left edge of a button's label row.
   */
  static final int BUTTON_START = 0x96;

  /**
   * The right edge of a button's label row.
   */
  static final int BUTTON_END = 0x97;

  /**
   * The bottom row of a button: left corner, edge, right corner.
   */
  static final int BUTTON_BOTTOM_LEFT = 0x98;

  static final int BUTTON_BOTTOM = 0x99;
  static final int BUTTON_BOTTOM_RIGHT = 0x9A;

  /**
   * The left edge of an input field.
   */
  static final int INPUT_START = 0x9B;

  /**
   * The right edge of an input field.
   */
  static final int INPUT_END = 0x9C;

  /**
   * A check box.
   */
  static final int CHECK_BOX = 0x9D;

  /**
   * A rule mark (tick or cross).
   */
  static final int RULE_MARK = 0x9E;

  /**
   * A value field the code fills in.
   */
  static final int VALUE_FIELD = 0xA0;

  /**
   * The top edge of the frame.
   */
  static final int FRAME_TOP = 0xA3;

  /**
   * The first and last of the further hotspot characters.
   */
  static final int HOTSPOT_FIRST = 0xA4;

  static final int HOTSPOT_LAST = 0xAA;

  /**
   * The glyph number of the first special character: the font holds the characters 0x20 - 0x5A, then the special ones.
   */
  private static final int FIRST_SPECIAL_GLYPH = 59;

  /**
   * The German umlauts (Latin-1 Ä, Ö, Ü), the program's own glyphs behind the font's 102.
   */
  static final String UMLAUTS = "ÄÖÜ";

  static final int FIRST_UMLAUT_GLYPH = 102;

  private Sign() {
  }

  /**
   * The glyph of a character: c - 32 below 0x80, c - 0x45 from 0x80 on; the umlauts behind the font.
   */
  static int glyphIndex(int character) {
    final int umlaut = UMLAUTS.indexOf(character);
    if (umlaut >= 0) {
      return FIRST_UMLAUT_GLYPH + umlaut;
    }
    return character < FIRST_SPECIAL ? character - SPACE : character - FIRST_SPECIAL + FIRST_SPECIAL_GLYPH;
  }

  /**
   * Is the character one the font can show as text: plain ASCII or an umlaut?
   */
  static boolean isText(int character) {
    return isAscii(character) || UMLAUTS.indexOf(character) >= 0;
  }

  /**
   * Is the character plain ASCII text?
   */
  static boolean isAscii(int character) {
    return character < FIRST_SPECIAL;
  }
}
