package pop2.graphicstool;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import pop2.install.ProgramFolder;
import pop2.install.ToolFailure;

/**
 * Which model of Upscayl enlarges which picture: one for all, and exceptions for single pictures from the file
 * model-exceptions.txt (lines "pattern = model", * and ? allowed, # starts a comment). The program brings a list of
 * exceptions for pictures the default model makes too smooth; the file is written beside the program so that it can be
 * changed.
 */
final class ModelChoice {

  private static final String EXCEPTIONS_FILE = "model-exceptions.txt";

  /**
   * One exception: pictures whose name fits the pattern are enlarged with this model.
   */
  private record Rule(Pattern pattern, String model) {
  }

  private final String defaultModel;
  private final List<Rule> exceptions = new ArrayList<>();

  ModelChoice(String defaultModel, List<String> exceptionLines, Upscayl upscayl) {
    this.defaultModel = defaultModel;
    for (final String line : exceptionLines) {
      final String rule = line.replaceFirst("#.*", "").strip();
      final int equals = rule.indexOf('=');
      if (equals > 0) {
        exceptions.add(
            new Rule(
                toPattern(rule.substring(0, equals).strip().replace('\\', '/')),
                upscayl.pickModel(rule.substring(equals + 1).strip())));
      }
    }
  }

  /**
   * The lines of the given file, else of the file in the game's folder (written there if it is missing).
   */
  static List<String> findExceptions(String given, Path gameDir) throws IOException {
    if (given != null) {
      if (!Files.isRegularFile(Path.of(given))) {
        throw new ToolFailure("File not found: " + given);
      }
      return Files.readAllLines(Path.of(given));
    }
    final Path folder = ProgramFolder.isPacked() ? ProgramFolder.find() : gameDir;
    final Path file = folder.resolve(EXCEPTIONS_FILE);
    if (!Files.isRegularFile(file)) {
      try (InputStream supplied = ModelChoice.class.getResourceAsStream(EXCEPTIONS_FILE)) {
        Files.writeString(file, new String(supplied.readAllBytes(), StandardCharsets.UTF_8));
      }
    }
    return Files.readAllLines(file);
  }

  private static Pattern toPattern(String wildcards) {
    final StringBuilder pattern = new StringBuilder();
    for (final char character : wildcards.toCharArray()) {
      switch (character) {
        case '*' -> pattern.append(".*");
        case '?' -> pattern.append('.');
        default -> pattern.append(Pattern.quote(String.valueOf(character)));
      }
    }
    return Pattern.compile(pattern.toString());
  }

  String getDefaultModel() {
    return defaultModel;
  }

  String getModel(String picture) {
    for (final Rule exception : exceptions) {
      if (exception.pattern().matcher(picture).matches()) {
        return exception.model();
      }
    }
    return defaultModel;
  }

  /**
   * For the output: ", 20 exceptions: high-fidelity-4x"; empty without exceptions.
   */
  String describeExceptions() {
    if (exceptions.isEmpty()) {
      return "";
    }
    final Map<String, Integer> counts = new TreeMap<>();
    for (final Rule exception : exceptions) {
      counts.merge(exception.model(), 1, Integer::sum);
    }
    final List<String> parts = new ArrayList<>();
    counts.forEach((model, count) -> parts.add(count + " x " + model));
    return ", exceptions: " + String.join(", ", parts);
  }
}
