package pop2.ui;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import pop2.logic.Bits;
import pop2.logic.ExeSegment;
import pop2.logic.GameKind;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.text.Text;

/**
 * The texts of the original in the language chosen: reads them from POP2.EXE or takes their translation, and has the
 * templates of all requesters ready.
 *
 * <p>Name pairs, landscapes, gods, help texts and the requester templates of POP2.EXE.
 *
 * <p>A requester is a text of rows (newline separated) in the interface segment, 4 bytes in front: column (8 lo-res
 * pixels) and line (lo-res). Frame, buttons and fields are characters of that text: 0x80 / 0x82 / 0x85 / 0x87 corners,
 * 0xA3 / 0x86 top / bottom, 0x83 / 0xA1 sides, 0x93-0x95 / 0x96 text 0x97 / 0x98-0x9A a button (three rows), 0xA0 a
 * value field, 0x9B ... 0x9C an input field, 0x9D a check box, 0x9E a rule mark, 0x88 / 0x89 a mark off / on, 0x8A /
 * 0x8B arrows, 0x8D ... 0x8F a slider.
 */
public final class Texts {

  /**
   * Where the texts lie: in the code segment (01BA) the 64 letter pairs of the world names and the key of the special
   * codes; everything else in the interface segment (125C).
   */
  private static final int WORLD_NAME_PAIRS = 0xEC01;

  private static final int SPECIAL_CODE_KEY = 0xEFAA;
  private static final int SPECIAL_CODE_KEY_SIZE = 10;
  private static final int SEGMENT_SIZE = 0x10000;
  private static final int HELP_POINTERS = 0x5C9B;
  private static final int GODS = 0x71F9;
  private static final int GOD_SIZE = 14;
  private static final int GOD_NAME_SIZE = 10;
  private static final int GOD_FACE = 11;
  private static final int GOD_TITLES = 0x73B9;
  private static final int GOD_TITLE_SIZE = 23;
  private static final int STORY_POINTERS = 0x8259;
  private static final int LANDSCAPE_NAMES = 0x8329;
  private static final int LANDSCAPE_NAME_SIZE = 14;
  private static final int PACES = 0x836F;
  private static final int PACE_SIZE = 10;
  private static final int TEMPERS = 0x83BF;
  private static final int TEMPER_SIZE = 12;
  private static final int NO_WORLD = 0x854B;
  private static final int[] SIDES = {0x84D2, 0x84D7};
  private static final int SPECIAL_CODE_POINTERS = 0x953E;
  private static final int SPECIAL_CODES = 0x9550;
  private static final int SPECIAL_CODES_SIZE = 0x41;
  private static final int DOS_ERROR_POINTERS = 0x884D;
  private static final int[] GAME_KINDS = {0x84A8, 0x84B6, 0x84C2};
  private static final int[] ON_OFF = {0x84DF, 0x84DB};
  private static final int[] VERSUS = {0x84E3, 0x84F7, 0x850B, 0x851F};
  private static final int[] LOAD_SAVE = {0x8598, 0x8593};

  /**
   * The requesters that are found by their place, not by a text in them: OK, CANCEL, the paint mode (125C:08CA) and
   * DISK ERROR (125C:2BB4).
   */
  private static final String[] FIXED_NAMES = {"ok", "cancel", "paint", "diskerr"};

  private static final int[] FIXED_STARTS = {0x57FD, 0x5939, 0x3D7E, 0x5B3C};

  /**
   * v = (level * WORLD_NAME_MULTIPLIER + WORLD_NAME_INCREMENT) % WORLD_NAME_RANGE.
   */
  private static final int WORLD_NAME_MULTIPLIER = 0x24A1;

  private static final int WORLD_NAME_INCREMENT = 0x24DF;
  private static final int WORLD_NAME_RANGE = 32768;

  /**
   * Every requester template starts with the corner and two pieces of the top edge.
   */
  private static final byte[] TEMPLATE_START = {
    (byte) Sign.FRAME_TOP_LEFT, (byte) Sign.FRAME_TOP, (byte) Sign.FRAME_TOP
  };

  /**
   * A requester is found by a text it contains (searched in the interface segment).
   */
  private static final Map<String, String> TEMPLATE_KEYS = new LinkedHashMap<>();

  static {
    TEMPLATE_KEYS.put("help", "HELP REQUESTER");
    TEMPLATE_KEYS.put("opponent", "YOUR OPPONENT IS");
    TEMPLATE_KEYS.put("deity", "AMONGST THE GODS");
    TEMPLATE_KEYS.put("result", "LAND COMPLETED BY");
    TEMPLATE_KEYS.put("battle", "BATTLE AT");
    TEMPLATE_KEYS.put("about", "DESIGNED, CREATED");
    TEMPLATE_KEYS.put("game", "GAME REQUESTER");
    TEMPLATE_KEYS.put("options", "SPECIAL CODES");
    TEMPLATE_KEYS.put("message", "RETURNING TO ONE");
    TEMPLATE_KEYS.put("files", "\u0083 FILE   \u009b");
  }

  /**
   * Characters per line of a translated help text (from column 2) and of a god's story.
   */
  private static final int HELP_WIDTH = 36;

  private static final int STORY_WIDTH = 36;

  /**
   * The program's PC speed slider: ticks per second per cell, fast (left) to slow (right), each with the PC it stands
   * for (DOSBox cycles / 1900, guide values of the DOSBox-X wiki).
   */
  private static final int[] PC_STEPS = {60, 51, 42, 39, 32, 27, 23, 18, 17, 13, 10, 6, 5, 3, 2, 1};

  private static final Map<Integer, String> PC_NAMES =
      Map.ofEntries(
          Map.entry(60, "MAXIMUM"),
          Map.entry(51, "PENTIUM MMX 166"),
          Map.entry(42, "PENTIUM 133"),
          Map.entry(39, "PENTIUM 120"),
          Map.entry(32, "PENTIUM 100"),
          Map.entry(27, "PENTIUM 90"),
          Map.entry(23, "PENTIUM 75"),
          Map.entry(18, "486DX4-100"),
          Map.entry(17, "PENTIUM 60"),
          Map.entry(13, "486DX2-66"),
          Map.entry(10, "STANDARD"),
          Map.entry(6, "486DX-33"),
          Map.entry(5, "DOSBOX 10000 CYCLES"),
          Map.entry(3, "386DX-33"),
          Map.entry(2, "286-25"),
          Map.entry(1, "286-12"));

  /**
   * A requester template: its line (lo-res), its column (8 lo-res pixels) and its text; for a translated one also the
   * English text (null for the English one), whose button labels and entry names the code works with.
   */
  record Template(int line, int column, byte[] text, byte[] englishText) {

    Template(int line, int column, byte[] text) {
      this(line, column, text, null);
    }

    /**
     * A requester at the same place with these rows.
     */
    Template withRows(List<byte[]> rows) {
      return new Template(line, column, RequesterText.join(rows));
    }
  }

  private final String[] pairs = new String[64];
  private final String[] landscapes = new String[4];
  private final String[] godNames = new String[32];

  /**
   * The gods' faces (hair, eyes, mouth) by god.
   */
  private final int[][] godFaces = new int[32][];

  /**
   * Effect icons in slot order (EMSICONS sprite numbers).
   */
  private final int[] iconOfSlot = new int[36];

  private final String[] help = new String[36];
  private final String[] titles = new String[32];
  private final String[] stories = new String[32];
  private final String[] paces = new String[8];
  private final String[] tempers = new String[8];
  private final String noWorld;
  private final String[] sides = new String[2];
  private final List<String> codes = new ArrayList<>();
  private final String[] dosErrors = new String[13];
  private final Map<Integer, String> gameKinds = new HashMap<>();
  private final String[] onOff = new String[2];
  private final Map<String, String> versus = new HashMap<>();
  private final String[] loadSave = new String[2];
  private final Map<String, Template> templates = new HashMap<>();

  /**
   * The translations of the original's texts and the translated requesters, per language (English: none).
   */
  private final Map<Text.Language, Translation> translations = new EnumMap<>(Text.Language.class);

  private final Map<Text.Language, Map<String, Template>> translatedTemplates = new EnumMap<>(Text.Language.class);

  /**
   * The program's own requesters in English; the translated ones have the same pages, meanings and pictures.
   */
  private final ProgramRequesters programRequesters;

  private final byte[] segment;

  Texts(byte[] exe) {
    final int code = ExeSegment.CODE.getFileOffset(exe);
    final int ui = ExeSegment.INTERFACE.getFileOffset(exe);
    segment = Arrays.copyOfRange(exe, ui, Math.min(exe.length, ui + SEGMENT_SIZE));
    for (int index = 0; index < 64; index++) {
      pairs[index] = new String(exe, code + WORLD_NAME_PAIRS + 2 * index, 2, StandardCharsets.US_ASCII);
    }
    for (int index = 0; index < 4; index++) {
      landscapes[index] =
          readUntilZero(exe, ui + LANDSCAPE_NAMES + LANDSCAPE_NAME_SIZE * index, LANDSCAPE_NAME_SIZE - 1).strip();
    }
    for (int index = 0; index < 32; index++) {
      final int entry = ui + GODS + GOD_SIZE * index;
      godNames[index] = readUntilZero(exe, entry, GOD_NAME_SIZE).strip();
      godFaces[index] =
          new int[] {
            Bits.unsignedByte(exe[entry + GOD_FACE]),
            Bits.unsignedByte(exe[entry + GOD_FACE + 1]),
            Bits.unsignedByte(exe[entry + GOD_FACE + 2])
          };
    }
    for (int slot = 0; slot < pop2.logic.Table.EFFECT_SLOTS; slot++) {
      iconOfSlot[slot] = pop2.logic.ExeTable.getEntry(exe, code, pop2.logic.CodeTable.ICON_OF_SLOT, slot) / 6 + 1;
    }
    // help texts per effect slot (125C:5C9B), the gods' titles (125C:73B9, 23 bytes) and stories
    // (125C:8259), the words for the opponent's pace (125C:836F, 10 bytes) and temper (125C:83BF, 12)
    for (int slot = 0; slot < 36; slot++) {
      final int pointer = Bits.wordLittleEndian(segment, HELP_POINTERS + 2 * slot);
      help[slot] = pointer != 0 ? readText(pointer) : "";
    }
    for (int god = 0; god < 32; god++) {
      titles[god] = readText(GOD_TITLES + GOD_TITLE_SIZE * god).strip();
      stories[god] = readText(Bits.wordLittleEndian(segment, STORY_POINTERS + 2 * god));
    }
    for (int index = 0; index < 8; index++) {
      paces[index] = readText(PACES + PACE_SIZE * index).strip();
      tempers[index] = readText(TEMPERS + TEMPER_SIZE * index).strip();
    }
    noWorld = readText(NO_WORLD);
    for (int side = 0; side < sides.length; side++) {
      sides[side] = readText(SIDES[side]);
    }
    // the eight "SPECIAL CODES": stored encrypted (125C:9550-9590, XOR with the 10-byte key at
    // 01BA:EFAA, repeated); pointer list at 125C:953E
    final byte[] decrypted = new byte[SPECIAL_CODES_SIZE];
    for (int index = 0; index < decrypted.length; index++) {
      decrypted[index] =
          (byte) (segment[SPECIAL_CODES + index] ^ exe[code + SPECIAL_CODE_KEY + index % SPECIAL_CODE_KEY_SIZE]);
    }
    for (int index = 0; index < 8; index++) {
      final int offset = Bits.wordLittleEndian(segment, SPECIAL_CODE_POINTERS + 2 * index) - SPECIAL_CODES;
      int end = offset;
      while (decrypted[end] != 0) {
        end++;
      }
      codes.add(new String(decrypted, offset, end - offset, StandardCharsets.US_ASCII));
    }
    // a requester template starts with its position: column (8 lo-res pixels) and line (lo-res)
    for (final Map.Entry<String, String> key : TEMPLATE_KEYS.entrySet()) {
      final int found = RequesterText.indexOf(segment, RequesterText.toLatin1(key.getValue()), 0);
      if (found < 0) {
        continue;
      }
      final int start = RequesterText.lastIndexOf(segment, TEMPLATE_START, found);
      templates.put(key.getKey(), getTemplateAt(start));
    }
    for (int index = 0; index < FIXED_NAMES.length; index++) {
      templates.put(FIXED_NAMES[index], getTemplateAt(FIXED_STARTS[index]));
    }
    programRequesters = new ProgramRequesters(templates, Text.Language.EN);
    programRequesters.addAll(List.of(Text.Language.DE, Text.Language.EN));
    // the DOS error texts of DISK ERROR (word table 125C:884D by error code)
    for (int index = 0; index < 13; index++) {
      final int pointer = Bits.wordLittleEndian(segment, DOS_ERROR_POINTERS + 2 * index);
      dosErrors[index] = pointer != 0 ? readText(pointer) : "";
    }
    // the values of the game requester (125C:1D4F) and the load / save requester (125C:14C8)
    for (int index = 0; index < GAME_KINDS.length; index++) {
      gameKinds.put(2 * (index + 1), readText(GAME_KINDS[index]));
    }
    for (int index = 0; index < ON_OFF.length; index++) {
      onOff[index] = readText(ON_OFF[index]);
    }
    final String[] versusKeys = {"cvh", "hvc", "cvc", "hvh"};
    for (int index = 0; index < versusKeys.length; index++) {
      versus.put(versusKeys[index], readText(VERSUS[index]));
    }
    for (int index = 0; index < LOAD_SAVE.length; index++) {
      loadSave[index] = readText(LOAD_SAVE[index]);
    }
  }

  private Template getTemplateAt(int start) {
    int end = start;
    while (segment[end] != 0) {
      end++;
    }
    return new Template(
        Bits.wordLittleEndian(segment, start - 2),
        Bits.wordLittleEndian(segment, start - 4),
        Arrays.copyOfRange(segment, start, end));
  }

  // -- lookups ---------------------------------------------------------------------------------------------------

  String getNoWorld() {
    return getTranslated("noWorld", noWorld);
  }

  List<String> getCodes() {
    return codes;
  }

  List<ProgramRequesters.CheatIcon> getCheatIcons() {
    return programRequesters.getCheatIcons();
  }

  List<HotspotAction> getCheatMeanings() {
    return programRequesters.getCheatMeanings();
  }

  List<int[]> getFixPages() {
    return programRequesters.getFixPages();
  }

  List<List<HotspotAction>> getFixMeanings() {
    return programRequesters.getFixMeanings();
  }

  List<Map<Integer, Integer>> getFixRows() {
    return programRequesters.getFixRows();
  }

  int getIconOfSlot(int slot) {
    return iconOfSlot[slot];
  }

  /**
   * The help text of an effect slot (a translated one wrapped to lines of {@link #HELP_WIDTH}).
   */
  String getHelp(int slot) {
    final String translated = getTranslated("help." + slot, null);
    return translated != null ? wrap(translated, HELP_WIDTH) : help[slot];
  }

  /**
   * The name of an effect for the tooltips in the language of the texts: its help text up to the colon, in Title case.
   */
  String getEffectName(int slot) {
    final String translated = getTranslatedEffectName(slot);
    return translated != null ? translated : Tooltips.toTitleCase(help[slot].split(":", -1)[0].strip());
  }

  /**
   * The name of an effect for the tooltips: its help text up to the colon, in title case (in English as the EXE has it;
   * null: no translation, the English names are read from the EXE).
   */
  private String getTranslatedEffectName(int slot) {
    final String translated = getTranslated("help." + slot, null);
    return translated == null ? null : Tooltips.toTitleCase(translated.split(":", -1)[0].strip());
  }

  String getSide(int index) {
    return getTranslated("side." + index, sides[index]);
  }

  String getVersus(String key) {
    return getTranslated("versus." + key, versus.get(key));
  }

  String getGameKind(GameKind kind) {
    return getTranslated("gameKind." + kind.getCode(), gameKinds.getOrDefault(kind.getCode(), ""));
  }

  String getOnOff(int index) {
    return getTranslated("onOff." + index, onOff[index]);
  }

  String getLandscape(int worldType) {
    return getTranslated("landscape." + worldType, landscapes[worldType]);
  }

  String getLoadSave(int index) {
    return getTranslated("loadSave." + index, loadSave[index]);
  }

  String getDosError(int code) {
    return 0 <= code && code < dosErrors.length ? getTranslated("dosError." + code, dosErrors[code]) : "";
  }

  /**
   * "12 DAYS" of the result requester.
   */
  String getDays(long days) {
    final String pattern = getTranslated("days", null);
    return pattern != null ? String.format(java.util.Locale.ROOT, pattern, days) : days + " DAYS";
  }

  /**
   * The experience of the deity requester when there are no points.
   */
  String getNothing() {
    return getTranslated("nothing", "NOTHING");
  }

  String getGodName(int god) {
    return getTranslated("god." + god + ".name", godNames[god]);
  }

  int[] getGodFace(int god) {
    return godFaces[god];
  }

  String getTitle(int god) {
    return getTranslated("god." + god + ".title", titles[god]);
  }

  /**
   * A god's story (a translated one wrapped to lines of {@link #STORY_WIDTH}).
   */
  String getStory(int god) {
    final String translated = getTranslated("god." + god + ".story", null);
    return translated != null ? wrap(translated, STORY_WIDTH) : stories[god];
  }

  /**
   * The requester in the language of the texts (the translated one when there is one that fits, else the English one).
   */
  Template getTemplate(String name) {
    final Template translated = getTranslatedTemplates(Text.getLanguage()).get(name);
    return translated != null ? translated : templates.get(name);
  }

  boolean isTemplateDefined(String name) {
    return templates.containsKey(name);
  }

  /**
   * World name of a conquest level: v = (level * 0x24A1 + 0x24DF) % 32768; while v != 0 two letters from a table of 64
   * pairs at index v % 64, then v / 64.
   */
  String getWorldName(int level) {
    int value = (level * WORLD_NAME_MULTIPLIER + WORLD_NAME_INCREMENT) % WORLD_NAME_RANGE;
    final StringBuilder name = new StringBuilder();
    while (value != 0) {
      name.append(pairs[value % 64]);
      value /= 64;
    }
    return name.toString();
  }

  /**
   * (125C:1C2D) The level whose world name is exactly this name, or -1 ("THIS WORLD DOES NOT EXIST").
   */
  int findWorld(String name) {
    final String wanted = name.strip().toUpperCase();
    for (int level = 0; level < 1000; level++) {
      if (getWorldName(level).equals(wanted)) {
        return level;
      }
    }
    return -1;
  }

  String getOpponent(int level) {
    return getGodName(Math.min(level / 32, 31));
  }

  /**
   * (125C:12DA) Pace and temper of the computer deity, from its player record +0x68 (negative or index >= 8: "VERY
   * SLOW") and +0x6A (index value / 5, from 8 on "SLEEPY").
   */
  String[] getOpponentTraits(GameState gameState) {
    final Player computer = gameState.getPlayer(2);
    final int paceValue = computer.getSignedPace();
    final int pace = paceValue < 0 || paceValue / 2 >= 8 ? 7 : paceValue / 2;
    final int temper = Math.min(computer.getTemper() / 5, 7);
    return new String[] {
      getTranslated("pace." + pace, paces[pace]), getTranslated("temper." + temper, tempers[temper])
    };
  }

  /**
   * The slider cell nearest to a PC speed.
   */
  static int getPcStepIndex(int ticksPerSecond) {
    int best = 0;
    for (int index = 1; index < PC_STEPS.length; index++) {
      if (Math.abs(PC_STEPS[index] - ticksPerSecond) < Math.abs(PC_STEPS[best] - ticksPerSecond)) {
        best = index;
      }
    }
    return best;
  }

  /**
   * The PC a PC speed stands for (or the nearest one, "ABOUT ...").
   */
  static String getPcName(int ticksPerSecond) {
    final String name = PC_NAMES.get(ticksPerSecond);
    return name != null ? name : "ABOUT " + PC_NAMES.get(PC_STEPS[getPcStepIndex(ticksPerSecond)]);
  }

  // -- translations ----------------------------------------------------------------------

  private Translation getTranslation(Text.Language language) {
    if (!translations.containsKey(language)) {
      translations.put(language, Translation.load(language));
    }
    return translations.get(language);
  }

  /**
   * The translated word or text of the original in the language of the texts, or the English one.
   */
  private String getTranslated(String key, String english) {
    final Translation translation = getTranslation(Text.getLanguage());
    final String translated = translation != null ? translation.getWord(key) : null;
    return translated != null ? translated : english;
  }

  /**
   * The translated requesters of a language with the program's additions; each must keep the English requester's rows
   * and in each row the order of its hotspots, fields and buttons (else the English one is shown).
   */
  private Map<String, Template> getTranslatedTemplates(Text.Language language) {
    final Map<String, Template> known = translatedTemplates.get(language);
    if (known != null) {
      return known;
    }
    final Map<String, Template> result = new HashMap<>();
    final Translation translation = getTranslation(language);
    if (translation != null) {
      final Map<String, Template> translated = new HashMap<>();
      for (final String name : translation.getRequesterNames()) {
        final Template english = templates.get(name);
        if (english == null) {
          continue;
        }
        final Translation.TranslatedRequester requester = translation.getRequester(name);
        final byte[] text =
            english.text().length > 0 && english.text()[english.text().length - 1] == '\n'
                ? RequesterText.concat(requester.text(), RequesterText.toLatin1("\n"))
                : requester.text();
        translated.put(
            name,
            new Template(english.line(), requester.column() != null ? requester.column() : english.column(), text));
      }
      new ProgramRequesters(translated, language).addAll(List.of(language));
      for (final Map.Entry<String, Template> entry : translated.entrySet()) {
        final Template english = templates.get(entry.getKey());
        final Template own = entry.getValue();
        if (english != null && isMatching(own.text(), english.text())) {
          result.put(entry.getKey(), new Template(own.line(), own.column(), own.text(), english.text()));
        } else {
          System.err.println(
              "translation " + language.getCode() + ": requester " + entry.getKey() + " does not fit, English shown");
        }
      }
    }
    translatedTemplates.put(language, result);
    return result;
  }

  /**
   * Has a translated requester the English one's rows, each with the same hotspots, fields and buttons in the same
   * order?
   */
  private static boolean isMatching(byte[] translated, byte[] english) {
    final List<byte[]> own = RequesterText.split(translated);
    final List<byte[]> original = RequesterText.split(english);
    if (own.size() != original.size()) {
      return false;
    }
    for (int row = 0; row < own.size(); row++) {
      if (!getMeaningfulSigns(own.get(row)).equals(getMeaningfulSigns(original.get(row)))) {
        return false;
      }
    }
    return true;
  }

  private static List<Integer> getMeaningfulSigns(byte[] row) {
    final List<Integer> signs = new ArrayList<>();
    for (final byte value : row) {
      final int sign = Bits.unsignedByte(value);
      if (isMeaningful(sign)) {
        signs.add(sign);
      }
    }
    return signs;
  }

  /**
   * A hotspot, a field or the edge of a button: a sign the code counts (frame, umlauts and text do not count).
   */
  private static boolean isMeaningful(int sign) {
    return switch (sign) {
      case Sign.HOTSPOT,
          Sign.TOGGLE_OFF,
          Sign.TOGGLE_ON,
          Sign.ARROW_BACK,
          Sign.ARROW_FORWARD,
          Sign.SLIDER_START,
          Sign.SLIDER_END,
          Sign.BUTTON_START,
          Sign.BUTTON_END,
          Sign.INPUT_START,
          Sign.INPUT_END,
          Sign.CHECK_BOX,
          Sign.RULE_MARK,
          Sign.VALUE_FIELD ->
          true;
      default -> Sign.HOTSPOT_FIRST <= sign && sign <= Sign.HOTSPOT_LAST;
    };
  }

  /**
   * A text broken into lines of at most width characters at its spaces.
   */
  static String wrap(String text, int width) {
    final StringBuilder out = new StringBuilder();
    int lineLength = 0;
    for (final String part : text.strip().split("\\s+")) {
      if (lineLength > 0 && lineLength + 1 + part.length() > width) {
        out.append('\n');
        lineLength = 0;
      } else if (lineLength > 0) {
        out.append(' ');
        lineLength++;
      }
      out.append(part);
      lineLength += part.length();
    }
    return out.toString();
  }

  // -- bytes -----------------------------------------------------------------------------------------------------

  private String readText(int offset) {
    int end = offset;
    while (end < segment.length && segment[end] != 0) {
      end++;
    }
    return decode(Arrays.copyOfRange(segment, offset, end));
  }

  private static String readUntilZero(byte[] bytes, int offset, int length) {
    int end = offset;
    while (end < offset + length && bytes[end] != 0) {
      end++;
    }
    return decode(Arrays.copyOfRange(bytes, offset, end));
  }

  /**
   * ASCII: bytes >= 0x80 become U+FFFD.
   */
  private static String decode(byte[] bytes) {
    final StringBuilder text = new StringBuilder();
    for (final byte value : bytes) {
      text.append(Sign.isAscii(Bits.unsignedByte(value)) ? (char) value : '�');
    }
    return text.toString();
  }

  static int[] getPcSteps() {
    return PC_STEPS;
  }
}
