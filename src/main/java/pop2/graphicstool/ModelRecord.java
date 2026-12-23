package pop2.graphicstool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Which model made each picture of the folder highres (its file models.txt: lines "picture = model"). A picture without
 * an entry was made with the default model.
 */
final class ModelRecord {

  private static final String FILE = "models.txt";
  private static final String SEPARATOR = " = ";

  private final Path file;
  private final String defaultModel;
  private final Map<String, String> models = new TreeMap<>();

  ModelRecord(Path folder, String defaultModel) throws IOException {
    file = folder.resolve(FILE);
    this.defaultModel = defaultModel;
    if (Files.isRegularFile(file)) {
      for (final String line : Files.readAllLines(file)) {
        final int separator = line.indexOf(SEPARATOR);
        if (separator > 0) {
          models.put(line.substring(0, separator), line.substring(separator + SEPARATOR.length()).strip());
        }
      }
    }
  }

  String getModel(String picture) {
    return models.getOrDefault(picture, defaultModel);
  }

  void setModel(String picture, String model) {
    models.put(picture, model);
  }

  void save() throws IOException {
    final List<String> lines = new ArrayList<>();
    for (final Map.Entry<String, String> entry : models.entrySet()) {
      lines.add(entry.getKey() + SEPARATOR + entry.getValue());
    }
    Files.createDirectories(file.getParent());
    final Path unfinished = file.resolveSibling(FILE + ".part");
    Files.write(unfinished, lines);
    Files.move(unfinished, file, StandardCopyOption.REPLACE_EXISTING);
  }
}
