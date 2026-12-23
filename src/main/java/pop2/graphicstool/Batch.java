package pop2.graphicstool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The pictures that go to Upscayl together in one call: all from one folder and with the same model. Together, because
 * every call has to load the model first.
 */
record Batch(String folder, String model, List<String> names) {

  /**
   * The pictures in batches of at most size, ordered by folder.
   */
  static List<Batch> split(List<String> names, ModelChoice models, int size) {
    final Map<String, Map<String, List<String>>> groups = new TreeMap<>();
    for (final String name : names) {
      groups
          .computeIfAbsent(name.substring(0, name.lastIndexOf('/')), unusedKey -> new TreeMap<>())
          .computeIfAbsent(models.getModel(name), unusedKey -> new ArrayList<>())
          .add(name);
    }
    final List<Batch> batches = new ArrayList<>();
    for (final Map.Entry<String, Map<String, List<String>>> group : groups.entrySet()) {
      for (final Map.Entry<String, List<String>> sameModel : group.getValue().entrySet()) {
        final List<String> all = sameModel.getValue();
        for (int start = 0; start < all.size(); start += size) {
          batches.add(
              new Batch(group.getKey(), sameModel.getKey(), all.subList(start, Math.min(all.size(), start + size))));
        }
      }
    }
    return batches;
  }
}
