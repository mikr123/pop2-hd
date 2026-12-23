package pop2.install;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The command line of a tool: options with a value (--name value or --name=value) and switches (--name). An unknown
 * option or a missing value is an error with a message for the user.
 */
public final class Options {

  private final Map<String, String> values = new LinkedHashMap<>();
  private final List<String> switches = new ArrayList<>();

  /**
   * Reads the arguments.
   *
   * @param valueNames the options followed by a value
   * @param switchNames the options without one
   */
  public Options(String[] arguments, Set<String> valueNames, Set<String> switchNames) {
    for (int index = 0; index < arguments.length; index++) {
      final int equals = arguments[index].indexOf('=');
      final String name = equals > 0 ? arguments[index].substring(0, equals) : arguments[index];
      if (switchNames.contains(name) && equals < 0) {
        switches.add(name);
      } else if (!valueNames.contains(name)) {
        throw new ToolFailure("Unknown option: " + arguments[index] + " (--help lists the options)");
      } else if (equals > 0) {
        values.put(name, arguments[index].substring(equals + 1));
      } else if (index + 1 < arguments.length) {
        index++;
        values.put(name, arguments[index]);
      } else {
        throw new ToolFailure("The option " + name + " needs a value (--help lists the options)");
      }
    }
  }

  public boolean isGiven(String name) {
    return switches.contains(name) || values.containsKey(name);
  }

  /**
   * The option's value; null when it is not given.
   */
  public String getValue(String name) {
    return values.get(name);
  }

  public String getValue(String name, String otherwise) {
    return values.getOrDefault(name, otherwise);
  }

  public int getNumber(String name, int otherwise) {
    final String value = values.get(name);
    try {
      return value == null ? otherwise : Integer.parseInt(value.strip());
    } catch (NumberFormatException failure) {
      throw new ToolFailure("The option " + name + " needs a number, not \"" + value + "\"");
    }
  }

  /**
   * The parts of a value separated by commas; an empty list when the option is not given.
   */
  public List<String> getList(String name) {
    final List<String> parts = new ArrayList<>();
    for (final String part : getValue(name, "").split(",")) {
      if (!part.isBlank()) {
        parts.add(part.strip());
      }
    }
    return parts;
  }
}
