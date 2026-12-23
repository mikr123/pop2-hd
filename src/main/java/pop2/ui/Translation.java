package pop2.ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import pop2.text.Text;

/**
 * The original's texts in another language than English: the words and texts of POP2.EXE (resource
 * pop2/text/original_xx.properties) and its requesters (pop2/text/requesters_xx.txt, drawn in the signs below). English
 * has none: its texts are read from POP2.EXE.
 *
 * <p>A requester file holds requesters that start with a line "== name" (optionally "column=N" behind it: another left
 * column than the English requester's); every further line is one text row, lines starting with # are comments.
 */
final class Translation {

  private static final String FOLDER = "/pop2/text/";

  /**
   * The signs of a requester file and the requester characters they stand for.
   */
  private static final Map<Character, Integer> SIGNS =
      Map.ofEntries(
          Map.entry('╔', Sign.FRAME_TOP_LEFT),
          Map.entry('╗', Sign.FRAME_TOP_RIGHT),
          Map.entry('╚', Sign.FRAME_BOTTOM_LEFT),
          Map.entry('╝', Sign.FRAME_BOTTOM_RIGHT),
          Map.entry('▀', Sign.FRAME_TOP),
          Map.entry('▄', Sign.FRAME_BOTTOM),
          Map.entry('▌', Sign.FRAME_LEFT),
          Map.entry('▐', Sign.FRAME_RIGHT),
          Map.entry('┏', Sign.BUTTON_TOP_LEFT),
          Map.entry('━', Sign.BUTTON_TOP),
          Map.entry('┓', Sign.BUTTON_TOP_RIGHT),
          Map.entry('[', Sign.BUTTON_START),
          Map.entry(']', Sign.BUTTON_END),
          Map.entry('┗', Sign.BUTTON_BOTTOM_LEFT),
          Map.entry('┅', Sign.BUTTON_BOTTOM),
          Map.entry('┛', Sign.BUTTON_BOTTOM_RIGHT),
          Map.entry('○', Sign.TOGGLE_OFF),
          Map.entry('●', Sign.TOGGLE_ON),
          Map.entry('↑', Sign.ARROW_BACK),
          Map.entry('↓', Sign.ARROW_FORWARD),
          Map.entry('«', Sign.SLIDER_START),
          Map.entry('≈', Sign.SLIDER_MIDDLE),
          Map.entry('»', Sign.SLIDER_END),
          Map.entry('®', Sign.TRADEMARK),
          Map.entry('<', Sign.INPUT_START),
          Map.entry('>', Sign.INPUT_END),
          Map.entry('☐', Sign.CHECK_BOX),
          Map.entry('◇', Sign.RULE_MARK),
          Map.entry('@', Sign.VALUE_FIELD),
          Map.entry('¤', Sign.HOTSPOT));

  private static final String HEADER = "== ";
  private static final String COLUMN = "column=";

  /**
   * A translated requester: its text and its left column (null: the English requester's).
   */
  record TranslatedRequester(byte[] text, Integer column) {
  }

  private final Properties words;
  private final Map<String, TranslatedRequester> requesters;

  private Translation(Properties words, Map<String, TranslatedRequester> requesters) {
    this.words = words;
    this.requesters = requesters;
  }

  /**
   * The translation into a language, or null when there is none (English).
   */
  static Translation load(Text.Language language) {
    final String code = language.getCode().toLowerCase(java.util.Locale.ROOT);
    final String wordsText = readResource(FOLDER + "original_" + code + ".properties");
    final String requestersText = readResource(FOLDER + "requesters_" + code + ".txt");
    if (wordsText == null || requestersText == null) {
      return null;
    }
    final Properties words = new Properties();
    try {
      words.load(new java.io.StringReader(wordsText));
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
    return new Translation(words, parseRequesters(requestersText));
  }

  private static String readResource(String name) {
    try (InputStream stream = Translation.class.getResourceAsStream(name)) {
      if (stream == null) {
        return null;
      }
      final StringBuilder text = new StringBuilder();
      try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
        final char[] buffer = new char[4096];
        for (int read = reader.read(buffer); read >= 0; read = reader.read(buffer)) {
          text.append(buffer, 0, read);
        }
      }
      return text.toString();
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  private static Map<String, TranslatedRequester> parseRequesters(String text) {
    final Map<String, TranslatedRequester> parsed = new HashMap<>();
    String name = null;
    Integer column = null;
    ByteArrayOutputStream rows = null;
    for (final String line : text.split("\r?\n", -1)) {
      if (line.startsWith("#")) {
        continue;
      }
      if (line.startsWith(HEADER)) {
        if (name != null) {
          parsed.put(name, new TranslatedRequester(withoutLastBreak(rows.toByteArray()), column));
        }
        final String[] parts = line.substring(HEADER.length()).strip().split("\\s+");
        name = parts[0];
        column = null;
        for (int part = 1; part < parts.length; part++) {
          if (parts[part].startsWith(COLUMN)) {
            column = Integer.valueOf(parts[part].substring(COLUMN.length()));
          }
        }
        rows = new ByteArrayOutputStream();
        continue;
      }
      if (name == null || line.isEmpty()) {
        continue;
      }
      for (int index = 0; index < line.length(); index++) {
        rows.write(toCharacter(line.charAt(index), name));
      }
      rows.write('\n');
    }
    if (name != null) {
      parsed.put(name, new TranslatedRequester(withoutLastBreak(rows.toByteArray()), column));
    }
    return parsed;
  }

  private static byte[] withoutLastBreak(byte[] text) {
    return text.length > 0 && text[text.length - 1] == '\n' ? java.util.Arrays.copyOf(text, text.length - 1) : text;
  }

  /**
   * The requester character of a sign of the file: a sign from the table, a character of the font (space to Z) or an
   * umlaut.
   */
  private static int toCharacter(char sign, String requester) {
    final Integer character = SIGNS.get(sign);
    if (character != null) {
      return character;
    }
    if (' ' <= sign && sign <= 'Z' || Sign.UMLAUTS.indexOf(sign) >= 0) {
      return sign;
    }
    throw new IllegalArgumentException("requester " + requester + ": sign " + sign + " is not known");
  }

  /**
   * A word or text of the original (null: not translated).
   */
  String getWord(String key) {
    return words.getProperty(key);
  }

  /**
   * A translated requester (null: none).
   */
  TranslatedRequester getRequester(String name) {
    return requesters.get(name);
  }

  Iterable<String> getRequesterNames() {
    return requesters.keySet();
  }
}
