package pop2.ui;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import pop2.logic.Bits;

/**
 * A requester: one of the game's windows with a frame, texts, buttons and fields. Made from its text, it knows where
 * its buttons and fields are, so that it can be drawn and clicks can be assigned.
 *
 * <p>The hi-res screen is 640 x 400 = 40 x 25 characters of 16 x 16 pixels.
 */
public final class Requester {

  static final int CELL = 16;

  /**
   * What a character in the text of a requester is for a click: a button, a check box, an arrow or nothing. From the
   * original (125C:27FF; its values in brackets).
   */
  private enum HotClass {

    /**
     * No hotspot (0).
     */
    NONE,

    /**
     * Starts a button or an input field (3): text up to its end belongs to it.
     */
    FIELD_START,

    /**
     * Ends a button or an input field (-3); not counted as a hotspot.
     */
    FIELD_END,

    /**
     * A mark that is off (1).
     */
    MARK_OFF,

    /**
     * A mark that is on (-1).
     */
    MARK_ON,

    /**
     * A check box, an arrow or another single hotspot (2).
     */
    BOX,

    /**
     * An end of a slider (4).
     */
    SLIDER_END;

    static HotClass of(int sign) {
      if (Sign.HOTSPOT_FIRST <= sign && sign <= Sign.HOTSPOT_LAST) {
        return BOX;
      }
      return switch (sign) {
        case Sign.HOTSPOT, Sign.ARROW_BACK, Sign.ARROW_FORWARD, Sign.CHECK_BOX -> BOX;
        case Sign.TOGGLE_OFF -> MARK_OFF;
        case Sign.TOGGLE_ON -> MARK_ON;
        case Sign.SLIDER_START, Sign.SLIDER_END -> SLIDER_END;
        case Sign.BUTTON_START, Sign.INPUT_START -> FIELD_START;
        case Sign.BUTTON_END, Sign.INPUT_END -> FIELD_END;
        default -> NONE;
      };
    }

    /**
     * Does a hotspot of this class end the text of a button or input field to its left?
     */
    private boolean isClosingText() {
      return this == MARK_OFF || this == BOX || this == MARK_ON || this == FIELD_END;
    }

    /**
     * Is it a hotspot of its own (it counts in the hotspot number)?
     */
    private boolean isCounted() {
      return this != NONE && this != FIELD_END;
    }
  }

  private static HotClass getHotClassAt(byte[] signs, int column) {
    return HotClass.of(Bits.unsignedByte(signs[column]));
  }

  private final byte[] text;
  private final List<byte[]> rows;
  private final int width;
  private final int height;
  private final int left;
  private final int top;

  /**
   * A place in a requester by line and column of its text, for example of a check box.
   *
   * @param row line of the text
   * @param column sign in the line
   */
  record GridCell(int row, int column) {

    /**
     * Whether this is the cell (row, column).
     */
    boolean isAt(int otherRow, int otherColumn) {
      return row == otherRow && column == otherColumn;
    }
  }

  /**
   * A field that takes several characters in one line, such as an input field or a slider: from its start sign to its
   * end sign.
   *
   * @param row line of the text
   * @param column the start sign
   * @param end the end sign
   */
  record GridSpan(int row, int column, int end) {
  }

  /**
   * An arrow that cycles a part of the face.
   *
   * @param row line of the text
   * @param column the arrow sign
   * @param sign {@link Sign#ARROW_BACK} or {@link Sign#ARROW_FORWARD}
   */
  record Arrow(int row, int column, int sign) {
  }

  /**
   * Value fields, input fields, check boxes, rule marks, arrows and sliders in reading order.
   */
  private final List<GridCell> fields = new ArrayList<>();

  private final List<GridSpan> inputs = new ArrayList<>();
  private final List<GridCell> checks = new ArrayList<>();
  private final List<GridCell> marks = new ArrayList<>();
  private final List<Arrow> arrows = new ArrayList<>();
  private final List<GridSpan> sliders = new ArrayList<>();

  /**
   * Buttons by label: three rows high, the label in the middle row.
   */
  private final Map<String, ScreenArea> buttons = new LinkedHashMap<>();

  /**
   * The rows of the English requester (a translated requester's entries are named by these).
   */
  private final List<byte[]> englishRows;

  /**
   * The English text, or null when the text is English.
   */
  private final byte[] englishText;

  /**
   * column: in 16-pixel cells, or -1 for centred. line: lo-res (doubled on the 640 x 400 screen).
   */
  Requester(int line, byte[] text, int column) {
    this(line, text, column, null);
  }

  /**
   * A translated requester: englishText is the English one with the same rows and hotspots; the buttons keep their
   * English labels (the code asks for "PROCEED", "CANCEL", ...).
   */
  Requester(int line, byte[] text, int column, byte[] englishText) {
    this.text = text;
    this.englishText = englishText;
    // a final line break opens no further line
    rows = RequesterText.split(text);
    englishRows = englishText != null ? RequesterText.split(englishText) : rows;
    final List<String> englishLabels = getButtonLabels(englishRows);
    int button = 0;
    int widest = 0;
    for (final byte[] row : rows) {
      widest = Math.max(widest, row.length);
    }
    width = widest;
    height = rows.size();
    left = column < 0 ? (OriginalScreen.WIDTH - CELL * width) / 2 : CELL * column;
    top = 2 * line;
    for (int row = 0; row < rows.size(); row++) {
      final byte[] signs = rows.get(row);
      for (int column0 = 0; column0 < signs.length; column0++) {
        final int sign = Bits.unsignedByte(signs[column0]);
        if (sign == Sign.VALUE_FIELD) {
          fields.add(new GridCell(row, column0));
        } else if (sign == Sign.INPUT_START) {
          final int end = findSign(signs, Sign.INPUT_END, column0);
          inputs.add(new GridSpan(row, column0, end >= 0 ? end : signs.length));
        } else if (sign == Sign.CHECK_BOX) {
          checks.add(new GridCell(row, column0));
        } else if (sign == Sign.RULE_MARK) {
          marks.add(new GridCell(row, column0));
        } else if (sign == Sign.ARROW_BACK || sign == Sign.ARROW_FORWARD) {
          arrows.add(new Arrow(row, column0, sign));
        } else if (sign == Sign.SLIDER_START && findSign(signs, Sign.SLIDER_END, column0) >= 0) {
          sliders.add(new GridSpan(row, column0, findSign(signs, Sign.SLIDER_END, column0)));
        } else if (sign == Sign.BUTTON_START && findSign(signs, Sign.BUTTON_END, column0 + 1) >= 0) {
          final int end = findSign(signs, Sign.BUTTON_END, column0 + 1);
          final String label = button < englishLabels.size() ? englishLabels.get(button) : "";
          button++;
          if (!label.equals("XX")) {
            buttons.put(
                label,
                new ScreenArea(left + CELL * column0, top + CELL * (row - 1), CELL * (end - column0 + 1), 3 * CELL));
          }
        }
      }
    }
  }

  /**
   * The labels of the buttons in reading order.
   */
  private static List<String> getButtonLabels(List<byte[]> textRows) {
    final List<String> labels = new ArrayList<>();
    for (final byte[] signs : textRows) {
      for (int column = 0; column < signs.length; column++) {
        if (Bits.unsignedByte(signs[column]) == Sign.BUTTON_START) {
          final int end = findSign(signs, Sign.BUTTON_END, column + 1);
          if (end >= 0) {
            labels.add(new String(signs, column + 1, end - column - 1, StandardCharsets.ISO_8859_1).strip());
          }
        }
      }
    }
    return labels;
  }

  private static int findSign(byte[] signs, int sign, int from) {
    for (int index = from; index < signs.length; index++) {
      if (Bits.unsignedByte(signs[index]) == sign) {
        return index;
      }
    }
    return -1;
  }

  int getCellX(int column) {
    return left + CELL * column;
  }

  int getCellY(int row) {
    return top + CELL * row;
  }

  /**
   * The label of the button under a point (640 x 400), or null.
   */
  String getLabelAt(int x, int y) {
    for (final Map.Entry<String, ScreenArea> button : buttons.entrySet()) {
      final ScreenArea box = button.getValue();
      if (box.x() <= x && x < box.x() + box.width() && box.y() <= y && y < box.y() + box.height()) {
        return button.getKey();
      }
    }
    return null;
  }

  /**
   * The cell under a point.
   */
  GridCell getCellAt(int x, int y) {
    return new GridCell(Math.floorDiv(y - top, CELL), Math.floorDiv(x - left, CELL));
  }

  /**
   * (125C:269A) The original's click test on a requester: 0 = no hit, otherwise the number of the hotspot. Every
   * hotspot sign in the text counts (in reading order); the right edges 0x97 and 0x9C do not count. A click hits a
   * hotspot sign itself, or text inside a button or input field; text next to a check box or a mark is no hit.
   */
  int getHotspot(int x, int y) {
    final GridCell cell = getCellAt(x, y);
    return getHotspotAtCell(cell.row(), cell.column());
  }

  /**
   * The click test for the cell (row, column) of the text.
   */
  private int getHotspotAtCell(int row, int column) {
    if (!(0 <= row && row < height && 0 <= column && column < rows.get(row).length)) {
      return 0;
    }
    final byte[] signs = rows.get(row);
    if (getHotClassAt(signs, column) == HotClass.NONE) {
      boolean inside = false;
      for (int before = column - 1; before >= 0; before--) {
        final HotClass signClass = getHotClassAt(signs, before);
        if (signClass == HotClass.FIELD_START) {
          inside = true;
          break;
        }
        if (signClass.isClosingText()) {
          return 0;
        }
      }
      if (!inside) {
        return 0;
      }
    }
    int number = 0;
    for (int earlier = 0; earlier <= row; earlier++) {
      final byte[] line = rows.get(earlier);
      final int end = earlier < row ? line.length : column + 1;
      for (int index = 0; index < end; index++) {
        if (getHotClassAt(line, index).isCounted()) {
          number++;
        }
      }
    }
    return number;
  }

  /**
   * The number of the first hotspot sign in the columns from..to (inclusive) of a row; 0 when there is none.
   */
  int getHotspotInRow(int row, int from, int to) {
    if (!(0 <= row && row < height)) {
      return 0;
    }
    for (int column = from; column <= Math.min(to, rows.get(row).length - 1); column++) {
      if (getHotClassAt(rows.get(row), column) != HotClass.NONE) {
        return getHotspotAtCell(row, column);
      }
    }
    return 0;
  }

  /**
   * The same text with its right edge at x = right (a bigger FULL SCREEN canvas).
   */
  Requester atRight(int right) {
    return new Requester(top / 2, text, Math.floorDiv(right - CELL * width, CELL), englishText);
  }

  List<byte[]> getRows() {
    return rows;
  }

  /**
   * The English requester's rows (the own rows when it is English).
   */
  List<byte[]> getEnglishRows() {
    return englishRows;
  }

  int getWidth() {
    return width;
  }

  int getHeight() {
    return height;
  }

  int getLeft() {
    return left;
  }

  int getTop() {
    return top;
  }

  List<GridCell> getFields() {
    return fields;
  }

  List<GridSpan> getInputs() {
    return inputs;
  }

  List<GridCell> getChecks() {
    return checks;
  }

  List<GridCell> getMarks() {
    return marks;
  }

  List<Arrow> getArrows() {
    return arrows;
  }

  List<GridSpan> getSliders() {
    return sliders;
  }
}
