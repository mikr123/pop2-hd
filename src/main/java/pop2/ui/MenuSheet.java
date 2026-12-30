package pop2.ui;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;
import pop2.gfx.Picture;
import pop2.logic.Bits;

/**
 * What the requesters of a screen show, for a window that draws them itself (the stone tablets that go with the land in
 * 3D) instead of showing them in the original's font. Everything keeps its place, so that clicks need no other rules;
 * the places are points of the picture the requesters would be drawn on.
 */
public final class MenuSheet {

  /**
   * One thing on the sheet; later ones lie over earlier ones.
   */
  public sealed interface Item {}

  /**
   * A requester with its frame; hanging: its top edge lies above the picture.
   */
  public record Tablet(ScreenArea area, boolean hanging) implements Item {}

  /**
   * How a line of text is meant.
   */
  public enum Role {

    /**
     * Begins at its place.
     */
    PLAIN,

    /**
     * The heading, in the middle of its area.
     */
    HEADING
  }

  /**
   * Text in one line of an area, which is as wide as the text in the original's font.
   */
  public record Line(ScreenArea area, String text, Role role) implements Item {}

  /**
   * Text that is wrapped into the width of its area; small: a remark in small letters.
   */
  public record Note(ScreenArea area, String text, boolean small) implements Item {}

  public record Button(ScreenArea area, String text) implements Item {}

  /**
   * What stands before an entry.
   */
  public enum Mark {

    /**
     * Something to click.
     */
    CHOICE,
    TICKED_CHOICE,
    SWITCHED_OFF,
    SWITCHED_ON,
    RULE_HOLDS,
    RULE_DOES_NOT_HOLD,
    ARROW_UP,
    ARROW_DOWN
  }

  public record Marker(ScreenArea area, Mark mark) implements Item {}

  /**
   * An input field; typing: the cursor is in it.
   */
  public record Field(ScreenArea area, String text, boolean typing) implements Item {}

  /**
   * A slider with its ends to click; share: the place of its knob from 0 to 1.
   */
  public record Slider(ScreenArea area, double share) implements Item {}

  /**
   * A sunken part, for a list or a portrait.
   */
  public record Recess(ScreenArea area) implements Item {}

  /**
   * A picture of the game; shaded: not to be had.
   */
  public record Image(ScreenArea area, Picture picture, boolean shaded) implements Item {}

  private static final int CELL = Requester.CELL;

  /**
   * A line counts as a heading when the space left and right of it differs by no more than this many characters.
   */
  private static final int HEADING_TOLERANCE = 4;

  private static final int HEADING_MARGIN = 6;

  /**
   * So many values below each other are a column of a table, which begins at the same place in every row.
   */
  private static final int TABLE_ROWS = 3;

  /**
   * Between a sign and the text that follows it without a space.
   */
  private static final int SIGN_GAP = 4;

  /**
   * What stands for a character of the requester that is no text.
   */
  private static final char NO_TEXT = 0;

  private static final int ASCII_CHARACTERS = 128;

  private final List<Item> items = new ArrayList<>();
  private final IntFunction<Picture> glyphs;

  /**
   * glyphs: the picture of a character that is a symbol in the original's font.
   */
  MenuSheet(IntFunction<Picture> glyphs) {
    this.glyphs = glyphs;
  }

  public List<Item> getItems() {
    return items;
  }

  void clear() {
    items.clear();
  }

  void add(Item item) {
    items.add(item);
  }

  /**
   * A requester with everything on it.
   */
  void addRequester(Requester requester, Ui.Values values) {
    final List<byte[]> rows = requester.getRows();
    final boolean hanging = signAt(rows, 0, 0) != Sign.FRAME_TOP_LEFT;
    add(new Tablet(areaOf(requester, 0, 0, requester.getHeight() - 1, requester.getWidth() - 1), hanging));
    final char[][] texts = new char[rows.size()][];
    for (int row = 0; row < rows.size(); row++) {
      texts[row] = readText(rows.get(row), requester.getWidth());
    }
    for (int index = 0; index < Math.min(requester.getFields().size(), values.fields().length); index++) {
      final Requester.GridCell field = requester.getFields().get(index);
      write(texts[field.row()], field.column(), String.valueOf(values.fields()[index]));
    }
    addBoxes(requester, texts);
    addSigns(requester, values);
    for (int index = 0; index < Math.min(requester.getInputs().size(), values.inputs().length); index++) {
      addInput(requester, requester.getInputs().get(index), values.inputs()[index], values.focus() == index);
    }
    for (int row = 0; row < texts.length; row++) {
      addLines(requester, row, texts[row]);
    }
  }

  private static boolean isTableColumn(Requester requester, int column) {
    return requester.getFields().stream().filter(field -> field.column() == column).count() >= TABLE_ROWS;
  }

  void addInput(Requester requester, Requester.GridSpan input, String text, boolean typing) {
    final ScreenArea area = areaOf(requester, input.row(), input.column() + 1, input.row(), input.end() - 1);
    final Field field = new Field(area, text, typing);
    items.removeIf(item -> item instanceof Field earlier && earlier.area().equals(area));
    add(field);
  }

  void addSlider(Requester requester, Requester.GridSpan slider, double share) {
    add(new Slider(areaOf(requester, slider.row(), slider.column(), slider.row(), slider.end()), share));
  }

  void addPicture(Picture picture, int x, int y, boolean shaded) {
    add(new Image(new ScreenArea(x, y, picture.getWidth(), picture.getHeight()), picture, shaded));
  }

  private static ScreenArea areaOf(Requester requester, int row, int column, int lastRow, int lastColumn) {
    return new ScreenArea(
        requester.getCellX(column),
        requester.getCellY(row),
        CELL * (lastColumn - column + 1),
        CELL * (lastRow - row + 1));
  }

  private static int signAt(List<byte[]> rows, int row, int column) {
    final boolean inside = row < rows.size() && column < rows.get(row).length;
    return inside ? Bits.unsignedByte(rows.get(row)[column]) : -1;
  }

  private static char[] readText(byte[] signs, int width) {
    final char[] text = new char[width];
    Arrays.fill(text, ' ');
    final String characters = new String(signs, StandardCharsets.ISO_8859_1);
    for (int column = 0; column < signs.length; column++) {
      final char character = characters.charAt(column);
      final boolean blank = character == Sign.VALUE_FIELD;
      text[column] = blank ? ' ' : Sign.isText(character) ? character : NO_TEXT;
    }
    return text;
  }

  private static void write(char[] text, int column, String value) {
    for (int index = 0; index < value.length() && column + index < text.length; index++) {
      text[column + index] = value.charAt(index);
    }
  }

  /**
   * Buttons, lists and the frames of portraits; the labels of buttons are taken out of the texts.
   */
  private void addBoxes(Requester requester, char[][] texts) {
    final List<byte[]> rows = requester.getRows();
    for (int row = 0; row < rows.size(); row++) {
      for (int column = 0; column < rows.get(row).length; column++) {
        final int sign = signAt(rows, row, column);
        if (sign == Sign.BUTTON_TOP_LEFT) {
          final int lastColumn = findInRow(rows, row, column, Sign.BUTTON_TOP_RIGHT);
          final int lastRow = findInColumn(rows, row, column, Sign.BUTTON_BOTTOM_LEFT);
          final ScreenArea area = areaOf(requester, row, column, lastRow, lastColumn);
          if (lastRow == row + 2) {
            final String label = new String(texts[row + 1], column + 1, lastColumn - column - 1).strip();
            Arrays.fill(texts[row + 1], column, lastColumn + 1, NO_TEXT);
            add(new Button(area, label));
          } else {
            add(new Recess(area));
          }
        } else if (sign == Sign.FRAME_TOP_LEFT && row > 0) {
          final int lastColumn = findInRow(rows, row, column, Sign.FRAME_TOP_RIGHT);
          final int lastRow = findInColumn(rows, row, column, Sign.FRAME_BOTTOM_LEFT);
          add(new Recess(areaOf(requester, row, column, lastRow, lastColumn)));
        } else if (sign == 'X' && signAt(rows, row, column + 1) == 'X') { // (the program puts a picture there)
          texts[row][column] = NO_TEXT;
          texts[row][column + 1] = NO_TEXT;
        }
      }
    }
  }

  private static int findInRow(List<byte[]> rows, int row, int column, int sign) {
    int last = column;
    while (last < rows.get(row).length - 1 && signAt(rows, row, last) != sign) {
      last++;
    }
    return last;
  }

  private static int findInColumn(List<byte[]> rows, int row, int column, int sign) {
    int last = row;
    while (last < rows.size() - 1 && signAt(rows, last, column) != sign) {
      last++;
    }
    return last;
  }

  private void addSigns(Requester requester, Ui.Values values) {
    int toggle = 0;
    int check = 0;
    int rule = 0;
    for (int row = 0; row < requester.getRows().size(); row++) {
      final byte[] signs = requester.getRows().get(row);
      for (int column = 0; column < signs.length; column++) {
        final Mark mark =
            switch (Bits.unsignedByte(signs[column])) {
              case Sign.TOGGLE_OFF -> isSet(values.toggles(), toggle++) ? Mark.SWITCHED_ON : Mark.SWITCHED_OFF;
              case Sign.CHECK_BOX -> isSet(values.checks(), check++) ? Mark.TICKED_CHOICE : Mark.CHOICE;
              case Sign.RULE_MARK -> isSet(values.marks(), rule++) ? Mark.RULE_HOLDS : Mark.RULE_DOES_NOT_HOLD;
              case Sign.ARROW_BACK -> Mark.ARROW_UP;
              case Sign.ARROW_FORWARD -> Mark.ARROW_DOWN;
              default -> null;
            };
        if (mark != null) {
          add(new Marker(areaOf(requester, row, column, row, column), mark));
        }
      }
    }
  }

  private static boolean isSet(boolean[] values, int index) {
    return index < values.length && values[index];
  }

  /**
   * The texts of a row: two spaces or a sign end one, so that columns stay below each other.
   */
  private void addLines(Requester requester, int row, char[] text) {
    int column = 0;
    int found = 0;
    final int before = items.size();
    while (column < text.length) {
      if (text[column] == NO_TEXT || text[column] == ' ') {
        column++;
        continue;
      }
      if (isSymbol(text[column])) {
        final Picture glyph = glyphs.apply(text[column]);
        addPicture(glyph, requester.getCellX(column), requester.getCellY(row), false);
        column++;
        continue;
      }
      int end = column;
      while (end < text.length
          && text[end] != NO_TEXT
          && !isSymbol(text[end])
          && !isGap(text, end)
          && (end == column || text[end - 1] != ' ' || !isTableColumn(requester, end))) {
        end++;
      }
      final ScreenArea area = areaOf(requester, row, column, row, end - 1);
      final int gap = column > 1 && text[column - 1] == NO_TEXT ? SIGN_GAP : 0;
      final String part = new String(text, column, end - column).stripTrailing();
      add(new Line(new ScreenArea(area.x() + gap, area.y(), area.width(), area.height()), part, Role.PLAIN));
      found++;
      column = end;
    }
    if (found == 1 && items.size() == before + 1 && items.getLast() instanceof Line line) {
      final int left = (line.area().x() - requester.getLeft()) / CELL;
      final int right = requester.getWidth() - left - line.text().length();
      if (left >= HEADING_MARGIN && (row == 1 || Math.abs(left - right) <= HEADING_TOLERANCE)) {
        items.removeLast();
        add(new Line(areaOf(requester, row, 1, row, requester.getWidth() - 2), line.text(), Role.HEADING));
      }
    }
  }

  private static boolean isGap(char[] text, int column) {
    return text[column] == ' ' && (column + 1 >= text.length || text[column + 1] == ' ' || text[column + 1] == NO_TEXT);
  }

  /**
   * The original's font has pictures in the place of the small letters.
   */
  private static boolean isSymbol(char character) {
    return 'a' <= character && character < ASCII_CHARACTERS;
  }
}
