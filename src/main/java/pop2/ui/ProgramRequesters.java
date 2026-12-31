package pop2.ui;

import static pop2.ui.RequesterText.addRow;
import static pop2.ui.RequesterText.buildButtonEdge;
import static pop2.ui.RequesterText.concat;
import static pop2.ui.RequesterText.framed;
import static pop2.ui.RequesterText.framedLike;
import static pop2.ui.RequesterText.indexOf;
import static pop2.ui.RequesterText.insert;
import static pop2.ui.RequesterText.isBlank;
import static pop2.ui.RequesterText.join;
import static pop2.ui.RequesterText.padCenter;
import static pop2.ui.RequesterText.padRight;
import static pop2.ui.RequesterText.replace;
import static pop2.ui.RequesterText.spaces;
import static pop2.ui.RequesterText.split;
import static pop2.ui.RequesterText.stripRight;
import static pop2.ui.RequesterText.toLatin1;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pop2.logic.Bits;
import pop2.logic.Fixes;
import pop2.text.Text;
import pop2.ui.Texts.Template;

/**
 * Adds to the requesters of the original what only this program has, in one language: further entries and switches in
 * the game requester and GAME OPTIONS, the scenario editor of the paint mode, its own text in ABOUT, and the windows
 * FIXES, CHEATS and TWO PLAYER GAME.
 */
final class ProgramRequesters {

  /**
   * Correction switches per page of the FIXES requester.
   */
  private static final int FIXES_PER_PAGE = 13;

  /**
   * The game requester with the switch HIGH RES: its name ends so; the switch sits in the line of VIEW, in the column
   * of the right-hand entries.
   */
  static final String HIGH_RES_SUFFIX = "_HR";

  private static final int VIEW_ROW = 8;

  /**
   * The game requester with the switch GPU ACCELERATED: its name ends so; the switch sits in the line of I AM, in the
   * column of the right-hand entries.
   */
  static final String GPU_SUFFIX = "_GPU";

  private static final int GPU_ROW = 5;

  /**
   * The window TWO PLAYER GAME: its name, top line (lo-res, centred on the screen), the columns of the second check box
   * and of the input fields, the input lengths, the buttons' distance from the frame.
   */
  static final String NETWORK_TEMPLATE = "network";

  private static final int NETWORK_TOP_LINE = 32;
  private static final int CENTRED = -1;
  private static final int NETWORK_SECOND_COLUMN = 20;
  private static final int NETWORK_INPUT_COLUMN = 10;
  static final int NETWORK_ADDRESS_LENGTH = 24;
  static final int NETWORK_PORT_LENGTH = 6;
  private static final int NETWORK_BUTTON_MARGIN = 3;

  /**
   * The game requester with the entry FRAME RATE: its name ends so; the entry is a line of its own below FIXES / BLOOM
   * EFFECTS (the requester one line taller).
   */
  static final String FRAME_RATE_SUFFIX = "_FPS";

  private static final int FRAME_RATE_ROW = 16;

  /**
   * As before, with the entries LAND and DRAG LAND (when the engine for them is there) in two more lines below FRAME
   * RATE.
   */
  static final String LAND_SUFFIX = "_3D";

  private static final int LAND_ROW = FRAME_RATE_ROW + 1;
  private static final int DRAG_LAND_ROW = LAND_ROW + 1;

  /**
   * The lines of the game requester that get a switch or an entry of the program: SMOOTH and the language, TOOLTIPS and
   * CHEATS, FIXES and BLOOM EFFECTS.
   */
  private static final int SMOOTH_ROW = 11;

  private static final int TOOLTIPS_ROW = 13;
  private static final int FIXES_ROW = 15;

  /**
   * The lines of GAME SPEED and, below it, of the program's PC SPEED in GAME OPTIONS.
   */
  private static final int GAME_SPEED_ROW = 17;

  private static final int PC_SPEED_ROW = 18;

  /**
   * The requesters of the original by their names in {@link Texts}, and those made from the game requester.
   */
  private static final String PAINT = "paint";

  private static final String ABOUT = "about";
  private static final String GAME = "game";
  private static final String OPTIONS = "options";
  private static final String GAME_VIEW = "game_view";
  private static final String GAME_CHEATS = "game_cheats";

  /**
   * The names of the game requesters with the entry for the language.
   */
  private static final String WITH_LANGUAGE = "game_(view|cheats)_[A-Z]{2}";

  /**
   * An empty line of the game requester (inside its frame).
   */
  private static final int EMPTY_ROW = 2;

  /**
   * The row of LOAD GAME / SAVE GAME in the game requester: its second check box starts the right-hand entries.
   */
  private static final int LOAD_SAVE_ROW = 9;

  private static final int ABOUT_TITLE_ROW = 2;

  /**
   * The texts of ABOUT below its title and the rows they are in.
   */
  private static final Map<Integer, String> ABOUT_ROWS =
      Map.of(4, "about.designed", 5, "about.designed.2", 6, "about.designed.3", 8, "about.pc", 9, "about.pc.2");

  private static final int ABOUT_MARGIN = 2;

  /**
   * A switch in front of its name.
   */
  private static final byte[] TOGGLE = {(byte) Sign.TOGGLE_OFF, ' '};

  /**
   * FIXES: the corrections of each page, the meaning of each hotspot, the row of each correction.
   */
  private final List<int[]> fixPages = new ArrayList<>();

  private final List<List<HotspotAction>> fixMeanings = new ArrayList<>();
  private final List<Map<Integer, Integer>> fixRows = new ArrayList<>();

  /**
   * CHEATS: the meaning of each hotspot and the place of each effect's picture.
   */
  private final List<HotspotAction> cheatMeanings = new ArrayList<>();

  private final List<CheatIcon> cheatIcons = new ArrayList<>();

  private final Map<String, Template> templates;
  private final Text.Language language;

  /**
   * Of the game requester: how the text of a left-hand entry starts, and the width of the left half of a row.
   */
  private final byte[] entryStart;

  private final int leftWidth;

  /**
   * templates: the original's requesters in this language; the program's are added to them.
   */
  ProgramRequesters(Map<String, Template> templates, Text.Language language) {
    this.templates = templates;
    this.language = language;
    final Template game = templates.get(GAME);
    final byte[] row = game == null ? new byte[0] : split(game.text()).get(LOAD_SAVE_ROW);
    entryStart = findEntryStart(row);
    leftWidth = findRightColumn(row) - 1;
  }

  /**
   * Adds everything. languages: the languages that get the entry DEUTSCH / ENGLISH (game_view_DE, ...).
   */
  void addAll(List<Text.Language> languages) {
    if (templates.containsKey(PAINT)) {
      addScenarioEditor(templates.get(PAINT));
    }
    if (templates.containsKey(ABOUT)) {
      writeAbout(templates.get(ABOUT));
    }
    if (templates.containsKey(GAME)) {
      addViewEntry(templates.get(GAME));
    }
    if (templates.containsKey(GAME_VIEW)) {
      addSwitches();
      widen();
      addLeftEntry(GAME_VIEW, TOOLTIPS_ROW, word("cheats"), GAME_CHEATS); // (the program's hidden CHEATS)
      addLanguageEntries(languages);
      addWindowSwitches();
    }
    if (templates.containsKey(OPTIONS)) {
      final Template options = templates.get(OPTIONS);
      final List<byte[]> frame = split(options.text());
      addPcSpeed(options);
      addFixesPages(frame);
      templates.put("cheats", new Template(0, 0, buildCheats(frame)));
      templates.put(NETWORK_TEMPLATE, new Template(NETWORK_TOP_LINE, CENTRED, buildNetworkWindow(frame)));
    }
  }

  // -- entries in the requesters of the original ---------------------------------------------------------------------

  /**
   * The scenario editor of the paint mode: the program's own rows above the bottom edge.
   */
  private void addScenarioEditor(Template paint) {
    final List<byte[]> rows = split(paint.text());
    final int inner = rows.get(0).length - 2;
    final byte[] event = concat(padRight(concat(word("event"), toLatin1(" \u00a0")), 17), toLatin1("\u008a\u008b"));
    final byte[] time = concat(word("time"), toLatin1("\u009b"), spaces(5), toLatin1("\u009c "));
    final byte[] command = concat(word("command"), toLatin1("\u009b"), spaces(3), toLatin1("\u009c"));
    final byte[] target =
        concat(toLatin1("   X\u009b"), spaces(3), toLatin1("\u009c    Y\u009b"), spaces(3), toLatin1("\u009c"));
    rows.addAll(
        rows.size() - 1, List.of(framed(event, inner), framed(concat(time, command), inner), framed(target, inner)));
    templates.put("paint_scen", paint.withRows(rows));
  }

  /**
   * ABOUT names this program and the makers of the original instead of carrying the original's trademark.
   */
  private void writeAbout(Template about) {
    final List<byte[]> rows = split(about.text());
    final byte[] titleRow = rows.get(ABOUT_TITLE_ROW);
    rows.set(ABOUT_TITLE_ROW, framedLike(titleRow, padCenter(word("about.title"), titleRow.length - 2)));
    ABOUT_ROWS.forEach(
        (index, name) -> {
          final byte[] row = rows.get(index);
          rows.set(index, framedLike(row, padRight(concat(spaces(ABOUT_MARGIN), word(name)), row.length - 2)));
        });
    templates.put(ABOUT, about.withRows(rows));
  }

  /**
   * The entry VIEW in the game requester, in its empty line above LOAD GAME.
   */
  private void addViewEntry(Template game) {
    final List<byte[]> rows = split(game.text());
    if (fillBlank(rows, VIEW_ROW, concat(entryStart, word("view"), toLatin1(" \u00a0")))) {
      templates.put(GAME_VIEW, game.withRows(rows));
    }
  }

  /**
   * FIXES below ABOUT / FULL SCREEN, BLOOM beside it, SMOOTH below QUIT MAP, TOOLTIPS.
   */
  private void addSwitches() {
    final Template view = templates.get(GAME_VIEW);
    final List<byte[]> rows = split(view.text());
    fillBlank(rows, SMOOTH_ROW, concat(spaces(leftWidth), TOGGLE, word("smooth")));
    fillBlank(rows, TOOLTIPS_ROW, concat(spaces(leftWidth), TOGGLE, word("tooltips")));
    if (fillBlank(
        rows, FIXES_ROW, concat(padRight(concat(entryStart, word("fixes")), leftWidth), TOGGLE, word("bloom")))) {
      templates.put(GAME_VIEW, view.withRows(rows));
    }
  }

  /**
   * Writes into a row if nothing is in it yet; returns whether it did.
   */
  private static boolean fillBlank(List<byte[]> rows, int index, byte[] content) {
    final byte[] row = rows.get(index);
    if (!isBlank(row)) {
      return false;
    }
    rows.set(index, framedLike(row, padRight(content, row.length - 2)));
    return true;
  }

  /**
   * Makes the game requester wider to the right when the right-hand entries need it (SMOOTH ANIMATIONS).
   */
  private void widen() {
    final Template view = templates.get(GAME_VIEW);
    final List<byte[]> rows = split(view.text());
    final int longest = Math.max(word("smooth").length, Math.max(word("tooltips").length, word("bloom").length));
    final int inner = leftWidth + TOGGLE.length + longest;
    final int extra = inner - (rows.get(0).length - 2);
    if (extra <= 0) {
      return;
    }
    for (int index = 0; index < rows.size(); index++) {
      final byte[] row = rows.get(index); // (one with a long entry is wider than the others already)
      final int end = row.length - 1;
      final byte[] added = new byte[inner + 1 - end];
      Arrays.fill(added, index == 0 || index == rows.size() - 1 ? row[end - 1] : (byte) ' ');
      rows.set(index, insert(row, end, end, added));
    }
    templates.put(GAME_VIEW, new Template(view.line(), Math.max(0, view.column() - extra), join(rows)));
  }

  /**
   * The language of the program's texts: an entry DEUTSCH / ENGLISH in the empty left half of the line of SMOOTH
   * (game_view_DE, game_cheats_EN, ...; not without a window).
   */
  private void addLanguageEntries(List<Text.Language> languages) {
    for (final String name : List.of(GAME_VIEW, GAME_CHEATS)) {
      for (final Text.Language other : languages) {
        addLeftEntry(name, SMOOTH_ROW, getWord(other, "language"), name + "_" + other.getCode());
      }
    }
  }

  /**
   * For each of the requesters with the language entry (in the window only): HIGH RES in the line of VIEW (only when
   * hi-res pictures were found), GPU ACCELERATED in the line of I AM, and with it FRAME RATE, LAND and DRAG LAND.
   */
  private void addWindowSwitches() {
    for (final String name : findNames(WITH_LANGUAGE)) {
      addRightSwitch(name, VIEW_ROW, word("highRes"), name + HIGH_RES_SUFFIX);
    }
    for (final String name : findNames(WITH_LANGUAGE + "(" + HIGH_RES_SUFFIX + ")?")) {
      addRightSwitch(name, GPU_ROW, word("gpu"), name + GPU_SUFFIX);
    }
    for (final String name : findNames(".*" + GPU_SUFFIX)) {
      addFrameRate(name);
    }
    for (final String name : findNames(".*" + FRAME_RATE_SUFFIX)) {
      addLand(name);
    }
  }

  private List<String> findNames(String pattern) {
    return templates.keySet().stream().filter(name -> name.matches(pattern)).toList();
  }

  /**
   * A new requester: the one called name with an entry in the left half of a row, if there is such a requester and
   * nothing is in that place yet.
   */
  private void addLeftEntry(String name, int index, byte[] label, String newName) {
    final Template base = templates.get(name);
    if (base == null) {
      return;
    }
    final List<byte[]> rows = split(base.text());
    final byte[] row = rows.get(index);
    if (isBlank(row, 1, leftWidth)) {
      rows.set(index, insert(row, 1, leftWidth, padRight(concat(entryStart, label), leftWidth - 1)));
      templates.put(newName, base.withRows(rows));
    }
  }

  /**
   * As addLeftEntry, with a switch in the right half of a row.
   */
  private void addRightSwitch(String name, int index, byte[] label, String newName) {
    final Template base = templates.get(name);
    final List<byte[]> rows = split(base.text());
    final byte[] row = rows.get(index);
    final int start = leftWidth + 1;
    final int end = row.length - 1;
    if (isBlank(row, start, end)) {
      rows.set(index, insert(row, start, end, padRight(concat(TOGGLE, label), end - start)));
      templates.put(newName, base.withRows(rows));
    }
  }

  /**
   * The entry FRAME RATE (with its value) in a line of its own below FIXES / BLOOM EFFECTS.
   */
  private void addFrameRate(String name) {
    final Template base = templates.get(name);
    final List<byte[]> rows = split(base.text());
    final byte[] empty = rows.get(EMPTY_ROW);
    if (rows.size() > FRAME_RATE_ROW && isBlank(empty)) {
      final byte[] entry = concat(entryStart, word("frameRate"), toLatin1(" \u00a0"));
      rows.add(FRAME_RATE_ROW, framedLike(empty, padRight(entry, empty.length - 2)));
      templates.put(name + FRAME_RATE_SUFFIX, base.withRows(rows));
    }
  }

  private void addLand(String name) {
    final Template base = templates.get(name);
    final List<byte[]> rows = split(base.text());
    final byte[] empty = rows.get(EMPTY_ROW);
    final byte[] entry = concat(entryStart, word("land"), toLatin1(" \u00a0"));
    rows.add(LAND_ROW, framedLike(empty, padRight(entry, empty.length - 2)));
    final byte[] dragEntry = concat(spaces(leftWidth), TOGGLE, word("dragLand"));
    rows.add(DRAG_LAND_ROW, framedLike(empty, padRight(dragEntry, empty.length - 2)));
    templates.put(name + LAND_SUFFIX, base.withRows(rows));
  }

  /**
   * GAME OPTIONS with the program's third slider PC SPEED in the empty line below GAME SPEED.
   */
  private void addPcSpeed(Template options) {
    final List<byte[]> rows = split(options.text());
    final byte[] label = word("gameSpeed");
    if (rows.size() <= PC_SPEED_ROW
        || !isBlank(rows.get(PC_SPEED_ROW))
        || indexOf(rows.get(GAME_SPEED_ROW), label, 0) < 0) {
      return;
    }
    final byte[] row = replace(rows.get(GAME_SPEED_ROW), label, padRight(word("pcSpeed"), label.length));
    final int end = indexOf(row, new byte[] {(byte) Sign.SLIDER_END}, 0);
    row[end + 2] = (byte) Sign.VALUE_FIELD;
    rows.set(PC_SPEED_ROW, row);
    templates.put("options_ext", options.withRows(rows));
  }

  /**
   * The column of the second check box in a row (the start of the right-hand entries of the game requester).
   */
  private static int findRightColumn(byte[] row) {
    int found = 0;
    for (int column = 0; column < row.length; column++) {
      if (Bits.unsignedByte(row[column]) == Sign.CHECK_BOX && ++found == 2) {
        return column;
      }
    }
    return row.length;
  }

  /**
   * The start of a left-hand entry of the game requester: up to and with the first check box of a row and the space
   * behind it (" " + check box + " " in English).
   */
  private static byte[] findEntryStart(byte[] row) {
    for (int column = 1; column < row.length; column++) {
      if (Bits.unsignedByte(row[column]) == Sign.CHECK_BOX) {
        return concat(spaces(column - 1), new byte[] {row[column], ' '});
      }
    }
    return toLatin1("  \u009d ");
  }

  /**
   * A word of the program's requesters (key req.name) in the game's font.
   */
  private byte[] word(String name) {
    return getWord(language, name);
  }

  private static byte[] getWord(Text.Language language, String name) {
    return toLatin1(Text.get(language, "req." + name));
  }

  // -- the program's own requesters ----------------------------------------------------------------------------------

  private void addFixesPages(List<byte[]> frame) {
    final int[] numbers = Fixes.getMenuNumbers().stream().mapToInt(Integer::intValue).toArray();
    for (int start = 0, page = 0; start < numbers.length; start += FIXES_PER_PAGE, page++) {
      final int[] shown = Arrays.copyOfRange(numbers, start, Math.min(numbers.length, start + FIXES_PER_PAGE));
      templates.put("fixes" + page, new Template(0, 0, buildFixesPage(frame, shown)));
    }
  }

  /**
   * The program's FIXES requester, in the frame and with the OK button of GAME OPTIONS: STANDARD / ALL / NONE, one mark
   * per correction (number and short title), the page with arrows, two free lines for the description of the chosen
   * correction, OK.
   */
  private byte[] buildFixesPage(List<byte[]> frame, int[] numbers) {
    final List<HotspotAction> meanings = new ArrayList<>();
    final Map<Integer, Integer> where = new HashMap<>();
    fixPages.add(numbers);
    fixMeanings.add(meanings);
    fixRows.add(where);
    final int inner = frame.get(0).length - 2;
    final List<byte[]> out = new ArrayList<>();
    out.add(frame.get(0));
    addRow(out, inner, stripRight(padCenter(word("fixes"), inner)));
    addRow(
        out,
        inner,
        concat(
            padRight(concat(toLatin1(" \u009d "), word("standard")), 15),
            padRight(concat(toLatin1("\u009d "), word("allOn")), 12),
            toLatin1("\u009d "),
            word("allOff")));
    meanings.add(HotspotAction.of(HotspotAction.Kind.STANDARD));
    meanings.add(HotspotAction.of(HotspotAction.Kind.ALL));
    meanings.add(HotspotAction.of(HotspotAction.Kind.NONE));
    addRow(out, inner, new byte[0]);
    for (int index = 0; index < FIXES_PER_PAGE; index++) {
      if (index < numbers.length) {
        final int number = numbers[index];
        where.put(out.size(), number);
        final String title = Text.get(language, "fix." + number + ".menu");
        addRow(
            out,
            inner,
            concat(
                padRight(toLatin1(String.format("  \u0088 %2d  %s", number, title)), inner - 3), toLatin1("\u00a0")));
        meanings.add(HotspotAction.of(HotspotAction.Kind.FIX, number));
      } else {
        addRow(out, inner, new byte[0]);
      }
    }
    addRow(
        out,
        inner,
        concat(padRight(concat(toLatin1("  "), word("page"), toLatin1(" \u00a0")), 33), toLatin1("\u008a\u008b")));
    meanings.add(HotspotAction.of(HotspotAction.Kind.PAGE, -1));
    meanings.add(HotspotAction.of(HotspotAction.Kind.PAGE, 1));
    addRow(out, inner, new byte[0]);
    addRow(out, inner, new byte[0]);
    addRow(out, inner, new byte[0]);
    out.addAll(frame.subList(frame.size() - 4, frame.size())); // OK button and the bottom edge
    meanings.add(HotspotAction.of(HotspotAction.Kind.OK));
    return join(out);
  }

  /**
   * The window TWO PLAYER GAME of the main menu, in the frame of GAME OPTIONS: OFFER GAME / JOIN GAME, I AM (the
   * deity), ADDRESS and PORT, two lines for what happens, CONNECT and CANCEL. Hotspots in this order: offer, join,
   * deity, address, port, CONNECT, CANCEL; value fields: deity, first and second line.
   */
  private byte[] buildNetworkWindow(List<byte[]> frame) {
    final int inner = frame.get(0).length - 2;
    final byte[] checkBox = toLatin1("\u009d ");
    final List<byte[]> out = new ArrayList<>();
    out.add(frame.get(0));
    addRow(out, inner, stripRight(padCenter(word("twoPlayer"), inner)));
    addRow(out, inner, new byte[0]);
    addRow(
        out,
        inner,
        concat(
            toLatin1(" "),
            padRight(concat(checkBox, word("offerGame")), NETWORK_SECOND_COLUMN - 1),
            checkBox,
            word("joinGame")));
    addRow(out, inner, new byte[0]);
    addRow(out, inner, concat(toLatin1(" "), checkBox, word("iAm"), toLatin1(" \u00a0")));
    addRow(out, inner, new byte[0]);
    final byte[] address = padRight(concat(toLatin1(" "), word("address")), NETWORK_INPUT_COLUMN);
    addRow(out, inner, concat(address, toLatin1("\u009b"), spaces(NETWORK_ADDRESS_LENGTH), toLatin1("\u009c")));
    final byte[] port = padRight(concat(toLatin1(" "), word("port")), NETWORK_INPUT_COLUMN);
    addRow(out, inner, concat(port, toLatin1("\u009b"), spaces(NETWORK_PORT_LENGTH), toLatin1("\u009c")));
    addRow(out, inner, new byte[0]);
    addRow(out, inner, toLatin1(" \u00a0"));
    addRow(out, inner, toLatin1(" \u00a0"));
    addRow(out, inner, new byte[0]);
    final byte[] connect = word("connect");
    final byte[] cancel = word("cancel");
    final int gap = inner - 2 * NETWORK_BUTTON_MARGIN - connect.length - cancel.length - 2 * 2;
    final byte[] margin = spaces(NETWORK_BUTTON_MARGIN);
    addRow(
        out,
        inner,
        concat(
            margin,
            buildButtonEdge(Sign.BUTTON_TOP_LEFT, Sign.BUTTON_TOP, Sign.BUTTON_TOP_RIGHT, connect.length),
            spaces(gap),
            buildButtonEdge(Sign.BUTTON_TOP_LEFT, Sign.BUTTON_TOP, Sign.BUTTON_TOP_RIGHT, cancel.length)));
    addRow(
        out,
        inner,
        concat(
            margin,
            toLatin1("\u0096"),
            connect,
            toLatin1("\u0097"),
            spaces(gap),
            toLatin1("\u0096"),
            cancel,
            toLatin1("\u0097")));
    addRow(
        out,
        inner,
        concat(
            margin,
            buildButtonEdge(Sign.BUTTON_BOTTOM_LEFT, Sign.BUTTON_BOTTOM, Sign.BUTTON_BOTTOM_RIGHT, connect.length),
            spaces(gap),
            buildButtonEdge(Sign.BUTTON_BOTTOM_LEFT, Sign.BUTTON_BOTTOM, Sign.BUTTON_BOTTOM_RIGHT, cancel.length)));
    out.add(frame.get(frame.size() - 1));
    return join(out);
  }

  /**
   * The program's CHEATS requester, in the frame and with the OK button of GAME OPTIONS: FOR, mana up / down (100,000),
   * all / no effects, per element the five effects (the picture is the switch) and ALL, PAINT MAP, GAME RULES,
   * LANDSCAPE, level up / down, OK.
   */
  private byte[] buildCheats(List<byte[]> frame) {
    final int inner = frame.get(0).length - 2;
    final byte[] all = concat(toLatin1("\u009d "), word("all"));
    final List<byte[]> out = new ArrayList<>();
    out.add(frame.get(0));
    addRow(out, inner, stripRight(padCenter(word("cheats"), inner)));
    addRow(
        out,
        inner,
        concat(
            padRight(concat(toLatin1(" \u009d "), word("for"), toLatin1(" \u00a0")), 12),
            padRight(concat(word("mana"), toLatin1(" \u00a0")), 21),
            toLatin1("\u008a\u008b")));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.FOR));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.MANA, 1));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.MANA, -1));
    final byte[] none = padRight(concat(toLatin1("\u009d "), word("none")), 8);
    addRow(
        out,
        inner,
        concat(padRight(concat(toLatin1("  "), word("effects")), inner - none.length - all.length), none, all));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.NONE));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.ALL));
    for (int group = 0; group < 6; group++) {
      final int row = out.size();
      byte[] line = concat(toLatin1(" "), padRight(word("group." + group), 12));
      for (int effect = 0; effect < 5; effect++) {
        cheatIcons.add(new CheatIcon(group, effect, row, 1 + line.length));
        line = concat(line, spaces(3));
      }
      addRow(out, inner, concat(padRight(line, inner - all.length - 1), all));
      cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.ELEMENT, group));
      addRow(out, inner, new byte[0]);
    }
    addRow(out, inner, new byte[0]);
    addRow(
        out,
        inner,
        concat(padRight(concat(toLatin1("  \u0088 "), word("paintMap")), 19), toLatin1("\u009d "), word("gameRules")));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.PAINT));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.RULES));
    addRow(out, inner, concat(toLatin1("  \u009d "), word("landscape"), toLatin1(" \u00a0")));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.LANDSCAPE));
    addRow(
        out,
        inner,
        concat(padRight(concat(toLatin1("  "), word("level"), toLatin1(" \u00a0")), 33), toLatin1("\u008a\u008b")));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.LEVEL, 1));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.LEVEL, -1));
    out.addAll(frame.subList(frame.size() - 4, frame.size()));
    cheatMeanings.add(HotspotAction.of(HotspotAction.Kind.OK));
    return join(out);
  }

  // -- what the pages need to know about them ------------------------------------------------------------------------

  /**
   * An effect picture on the CHEATS requester.
   *
   * @param element the element (row of effects)
   * @param effect the effect in that row
   * @param row the text line of its top
   * @param column the text column of its left edge
   */
  record CheatIcon(int element, int effect, int row, int column) {
  }

  List<CheatIcon> getCheatIcons() {
    return cheatIcons;
  }

  List<HotspotAction> getCheatMeanings() {
    return cheatMeanings;
  }

  List<int[]> getFixPages() {
    return fixPages;
  }

  List<List<HotspotAction>> getFixMeanings() {
    return fixMeanings;
  }

  List<Map<Integer, Integer>> getFixRows() {
    return fixRows;
  }
}
