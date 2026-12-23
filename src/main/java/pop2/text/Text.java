package pop2.text;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * The program's own texts from the resource bundle pop2/text/texts*.properties: the corrections (FIXES), the tooltips,
 * the messages, the status line and the console output. The texts of the original (POP2.EXE, in the game's font) are
 * not here.
 *
 * <p>Two sets with the same keys: texts_de.properties in German, texts_en.properties in English (there is no mixed
 * default set: a key missing in one of them shows as [key]). A text with arguments is a {@link String#format} pattern
 * (Locale.ROOT: numbers without grouping unless the pattern asks for it). Without a window the texts are English.
 */
public final class Text {

  private static final String BUNDLE = "pop2.text.texts";

  private static Language language = Language.EN;
  private static ResourceBundle bundle = load(Language.EN);

  /**
   * The sets of both languages, for texts asked for in a given language (the original's requesters of each language).
   */
  private static final Map<Language, ResourceBundle> BUNDLES = new EnumMap<>(Language.class);

  private Text() {
  }

  /**
   * The languages the program can show its texts in.
   */
  public enum Language {

    /**
     * German.
     */
    DE(Locale.GERMAN, "DE"),

    /**
     * English.
     */
    EN(Locale.ENGLISH, "EN");

    private final Locale locale;

    /**
     * The name in PROTO.CFG and for --lang (lower case there).
     */
    private final String code;

    Language(Locale locale, String code) {
      this.locale = locale;
      this.code = code;
    }

    /**
     * DE or EN from "de" / "en" (any case); null for anything else.
     */
    public static Language of(String code) {
      for (final Language candidate : new Language[] {DE, EN}) {
        if (candidate.code.equalsIgnoreCase(code == null ? "" : code.strip())) {
          return candidate;
        }
      }
      return null;
    }

    /**
     * The system's language: German on a German system, else English.
     */
    public static Language ofSystem() {
      return Locale.getDefault().getLanguage().equals(Locale.GERMAN.getLanguage()) ? DE : EN;
    }

    /**
     * The other one of DE and EN (the game requester's entry switches).
     */
    public Language getOther() {
      return this == DE ? EN : DE;
    }

    private Locale getLocale() {
      return locale;
    }

    public String getCode() {
      return code;
    }
  }

  private static ResourceBundle load(Language wanted) {
    return ResourceBundle.getBundle(
        BUNDLE,
        wanted.getLocale(),
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
  }

  public static Language getLanguage() {
    return language;
  }

  public static void setLanguage(Language wanted) {
    language = wanted;
    bundle = load(wanted);
  }

  /**
   * The text for the key (the key itself in brackets when it is missing, so that a gap shows).
   */
  public static String get(String key) {
    try {
      return bundle.getString(key);
    } catch (MissingResourceException missing) {
      return "[" + key + "]";
    }
  }

  /**
   * The text for the key in the given language (the key in brackets when it is missing).
   */
  public static String get(Language wanted, String key) {
    try {
      return BUNDLES.computeIfAbsent(wanted, Text::load).getString(key);
    } catch (MissingResourceException missing) {
      return "[" + key + "]";
    }
  }

  /**
   * The text for the key with its arguments filled in.
   */
  public static String format(String key, Object... arguments) {
    return String.format(Locale.ROOT, get(key), arguments);
  }

  /**
   * Is there a text for the key?
   */
  public static boolean isDefined(String key) {
    return bundle.containsKey(key);
  }
}
