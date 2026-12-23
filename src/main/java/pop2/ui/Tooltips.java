package pop2.ui;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import pop2.logic.Bits;
import pop2.logic.Control;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.text.Text;

/**
 * Tooltips for the program's buttons: an extension, not with --original. Texts from pop2.text.Text (keys tip.*), shown
 * when the mouse rests 0.6 s on a button of the panel (elements, effects, behaviour, query, globe, the overview map),
 * of the game requester and GAME OPTIONS and of the main menu, the battle screen and CHEATS; not on the close-up. The
 * window draws them (a system font); this class gives the lines: {text, colour (null: the usual)}.
 */
public final class Tooltips {

  /**
   * Seconds the mouse has to rest.
   */
  public static final double DELAY = 0.6;

  private static final String GREY = "AAAAAA";
  private static final String RED = "FF7864";

  private Tooltips() {
  }

  /**
   * The lines prefix.1, prefix.2, ... of the texts (pop2.text.Text); empty when there are none.
   */
  private static List<TooltipLine> getNumberedLines(String prefix) {
    final List<TooltipLine> lines = new ArrayList<>();
    for (int index = 1; Text.isDefined(prefix + "." + index); index++) {
      lines.add(new TooltipLine(Text.get(prefix + "." + index), null));
    }
    return lines;
  }

  /**
   * A label of the game requester or GAME OPTIONS as part of a key: letters and digits, everything else "_".
   */
  private static String toKey(String label) {
    final StringBuilder key = new StringBuilder();
    for (final char character : label.toCharArray()) {
      key.append(Character.isLetterOrDigit(character) ? character : '_');
    }
    return key.toString();
  }

  private static List<TooltipLine> toPlainLines(String... texts) {
    final List<TooltipLine> lines = new ArrayList<>();
    for (final String text : texts) {
      lines.add(new TooltipLine(text, null));
    }
    return lines;
  }

  /**
   * Title case: a letter after a letter small, any other letter capital.
   */
  static String toTitleCase(String text) {
    final StringBuilder out = new StringBuilder();
    boolean afterLetter = false;
    for (final char character : text.toCharArray()) {
      out.append(afterLetter ? Character.toLowerCase(character) : Character.toUpperCase(character));
      afterLetter = Character.isLetter(character);
    }
    return out.toString();
  }

  static String formatThousands(long value) {
    return String.format(Locale.ROOT, "%,d", value);
  }

  /**
   * The lines for an effect slot.
   */
  static List<TooltipLine> getEffectLines(String name, long cost, long mana, boolean given, int slot, boolean paint) {
    final List<TooltipLine> lines = new ArrayList<>();
    lines.add(new TooltipLine(Text.format("tip.effectCost", name, formatThousands(cost)), null));
    if (Text.isDefined("tip.effect." + slot)) {
      lines.add(new TooltipLine(Text.get("tip.effect." + slot), null));
    }
    if (!given) {
      lines.add(new TooltipLine(Text.get("tip.notGiven"), RED));
    } else if (cost > mana && !paint) {
      lines.add(new TooltipLine(Text.format("tip.notEnough", formatThousands(mana)), RED));
    }
    if (given) {
      lines.add(new TooltipLine(Text.get("tip.help"), GREY));
    }
    return lines;
  }

  /**
   * The entries of the battle screen with a tooltip, by the start of their English label (the rules have theirs as in
   * GAME OPTIONS).
   */
  private static final String[] BATTLE_ENTRIES = {
    "BATTLE AT", "THE LANDSCAPE IS", "WITH THESE EFFECTS", "SHOW OPPONENT DEITY"
  };

  /**
   * The lines for an entry of the battle screen by its English label; null: none.
   */
  static List<TooltipLine> getBattleLines(String label) {
    if (Text.isDefined("tip.rule." + toKey(label) + ".0")) {
      return getRequesterLines(true, label);
    }
    for (final String entry : BATTLE_ENTRIES) {
      if (label.startsWith(entry)) {
        return getNumberedLines("tip.battle." + toKey(entry));
      }
    }
    return null;
  }

  /**
   * The lines for an effect of the battle screen: its name, a click shows its help.
   */
  static List<TooltipLine> getBattleEffectLines(String name) {
    return toPlainLines(name, Text.get("tip.battle.help"));
  }

  /**
   * The lines for an entry of CHEATS by what a click does; name: the effect's name (an effect's picture); null: none
   * (OK).
   */
  static List<TooltipLine> getCheatLines(HotspotAction meaning, String name) {
    return switch (meaning.kind()) {
      case ELEMENT -> toPlainLines(Text.get("tip.group." + meaning.value()), Text.get("tip.cheats.ELEMENT"));
      case SPELL -> toPlainLines(name, Text.get("tip.cheats.SPELL"));
      case MANA -> getNumberedLines(meaning.value() > 0 ? "tip.cheats.MANA_UP" : "tip.cheats.MANA_DOWN");
      case LEVEL -> getNumberedLines(meaning.value() > 0 ? "tip.cheats.LEVEL_UP" : "tip.cheats.LEVEL_DOWN");
      case FOR, NONE, ALL, PAINT, RULES, LANDSCAPE -> getNumberedLines("tip.cheats." + meaning.kind().name());
      default -> null;
    };
  }

  /**
   * The lines for an entry of the main menu (its name as in MainMenuPage).
   */
  static List<TooltipLine> getMenuLines(String entry) {
    return getNumberedLines("tip.menu." + entry);
  }

  static List<TooltipLine> getButtonLines(int button) {
    return getNumberedLines("tip.button." + button);
  }

  static List<TooltipLine> getMapLines(boolean normalLayout) {
    return toPlainLines(Text.get("tip.map"), Text.get(normalLayout ? "tip.map.normal" : "tip.map.full"));
  }

  static List<TooltipLine> getElementLines(int element, List<String> given) {
    return toPlainLines(
        Text.get("tip.group." + element),
        Text.format("tip.effects", given.isEmpty() ? Text.get("tip.effects.none") : String.join(", ", given)));
  }

  /**
   * The label of the entry under cell (row, column) of a requester: the text after the nearest sign at or left of the
   * column (or the start of the row), up to two spaces; null when the label does not reach the mouse. Of a translated
   * requester the English label of the same entry (the same sign of the same row), which names the tooltip.
   */
  static String getLabelAt(Requester requester, int row, int column) {
    if (!(0 <= row && row < requester.getHeight())) {
      return null;
    }
    final byte[] cells = requester.getRows().get(row);
    if (!(0 < column && column < cells.length - 1)) {
      return null;
    }
    int start = 1;
    int signsBefore = 0;
    for (int index = Math.min(column, cells.length - 1); index > 0; index--) {
      if (isSign(cells[index])) {
        start = index + 1;
        break;
      }
    }
    for (int index = 1; index < start - 1; index++) {
      if (isSign(cells[index])) {
        signsBefore++;
      }
    }
    final String full = getTextFrom(cells, start);
    final String text = full.stripLeading();
    final String label = getLabelOf(text);
    final int first = start + (full.length() - text.length());
    if (column > first + Math.max(label.length(), 1) + 1 && !isSign(cells[column])) {
      return null;
    }
    if (label.isEmpty()) {
      return null;
    }
    final byte[] englishCells = requester.getEnglishRows().get(row);
    if (englishCells == cells) {
      return label;
    }
    int englishStart = 1;
    if (start > 1) {
      int found = -1;
      for (int index = 1; index < englishCells.length; index++) {
        if (isSign(englishCells[index]) && ++found == signsBefore) {
          englishStart = index + 1;
          break;
        }
      }
    }
    final String english = getLabelOf(getTextFrom(englishCells, englishStart).stripLeading());
    return english.isEmpty() ? null : english;
  }

  /**
   * The text of a row from a column up to the right edge; the cells of a value field count as spaces.
   */
  private static String getTextFrom(byte[] cells, int start) {
    if (start >= cells.length - 1) {
      return "";
    }
    final String text = new String(cells, start, cells.length - 1 - start, StandardCharsets.ISO_8859_1);
    return text.replace((char) Sign.VALUE_FIELD, ' ');
  }

  /**
   * A label: the text up to two spaces, stripped.
   */
  private static String getLabelOf(String text) {
    final int end = text.indexOf("  ");
    return (end < 0 ? text : text.substring(0, end)).strip();
  }

  private static boolean isSign(byte cell) {
    final int value = Bits.unsignedByte(cell);
    return value == Sign.CHECK_BOX || value == Sign.TOGGLE_OFF || value == Sign.RULE_MARK || value == Sign.SLIDER_START;
  }

  /**
   * The lines for an entry of the game requester or GAME OPTIONS (null: none).
   */
  static List<TooltipLine> getRequesterLines(boolean options, String label) {
    if (options) {
      final String rule = "tip.rule." + toKey(label);
      if (Text.isDefined(rule + ".0")) {
        final List<TooltipLine> lines = toPlainLines(Text.get(rule + ".0"));
        lines.addAll(getNumberedLines(rule));
        return lines;
      }
      if (label.startsWith("FOR")) {
        return toPlainLines(Text.get("tip.for"), Text.get("tip.for.2"));
      }
      if (label.startsWith("SPECIAL")) {
        return toPlainLines(Text.get("tip.special"), Text.get("tip.special.2"));
      }
      return null;
    }
    if (label.contains(" V ") || label.startsWith("YOU ARE")) {
      return toPlainLines(Text.get("tip.versus"), Text.get("tip.versus.2"));
    }
    final List<TooltipLine> lines = getNumberedLines("tip.gamereq." + toKey(label));
    return lines.isEmpty() ? null : lines;
  }

  /**
   * The lines for slider k of GAME OPTIONS: 0 computer speed, 1 game speed, 2 PC speed.
   */
  static List<TooltipLine> getSliderLines(GameState gameState, int slider, int who, int ticksPerSecond) {
    if (slider == 0) {
      final Player player = gameState.getPlayer(who);
      final int value = player.getPace();
      final List<TooltipLine> lines =
          toPlainLines(
              Text.format("tip.computerSpeed", value, who == 1 ? "GOOD" : "BAD"),
              Text.format("tip.computerSpeed.2", Math.max(1, value)));
      if (!player.isControl(Control.COMPUTER) && !player.isControl(Control.COMPUTER_ASSIST)) {
        lines.add(new TooltipLine(Text.get("tip.computerSpeed.3"), GREY));
      }
      lines.add(new TooltipLine(Text.get("tip.slider"), GREY));
      return lines;
    }
    if (slider == 1) {
      final int speed = gameState.getProgress().getSpeed();
      final double now = speed != 0 ? Math.min(ticksPerSecond, 72.8 / speed) : ticksPerSecond;
      final List<TooltipLine> lines =
          toPlainLines(
              Text.format("tip.gameSpeed", speed),
              speed == 0 ? Text.get("tip.gameSpeed.free") : Text.format("tip.gameSpeed.most", 72.8 / speed),
              Text.format("tip.gameSpeed.now", now, ticksPerSecond));
      lines.add(new TooltipLine(Text.get("tip.slider"), GREY));
      return lines;
    }
    final List<TooltipLine> lines =
        toPlainLines(
            Text.format("tip.pcSpeed", ticksPerSecond, Texts.getPcName(ticksPerSecond)),
            Text.get("tip.pcSpeed.2"),
            Text.get("tip.pcSpeed.3"));
    lines.add(
        new TooltipLine(
            Text.format("tip.pcSpeed.4", formatThousands(1000 * (long) Math.rint(1.9 * ticksPerSecond))), GREY));
    lines.add(new TooltipLine(Text.get("tip.slider"), GREY));
    return lines;
  }
}
