package first.demacia.utils.log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers one grouped {@link Loggable} writes in a loop, saved to the log file as one
 * {@code double[]} entry. The entry's metadata lists the value names once:
 * {@code {"fields":["Position","Velocity",...]}}.
 * <p>
 * The names are collected until the first write and are fixed from then on; a number first written
 * after that is saved as its own entry instead.
 * </p>
 */
final class FileGroup {
  /** The metadata property that lists the value names of a group entry */
  static final String FIELDS = "fields";

  private final GroupPaths paths;
  private final Map<String, Integer> indexes = new HashMap<>();
  private final List<String> names = new ArrayList<>();
  private double[] values = new double[0];
  /** True after the first write, when the names are fixed */
  private boolean written;

  /**
   * @param paths Receives the paths of the group and of its values, so the backend routes them
   */
  FileGroup(GroupPaths paths) {
    this.paths = paths;
  }

  /**
   * Holds a number for the next write. Called before the value itself is written, so that its first
   * write already leaves the file out.
   *
   * @param tablePath The path of the table the value is written to, with a trailing slash
   * @param name The value name
   * @param value The value
   */
  void put(String tablePath, String name, double value) {
    Integer index = indexes.get(name);
    if (index == null) {
      if (written) {
        return;
      }
      index = names.size();
      names.add(name);
      indexes.put(name, index);
      values = Arrays.copyOf(values, names.size());
      paths.addField(tablePath + name);
    }
    values[index] = value;
  }

  /**
   * Writes the held numbers as one array.
   *
   * @param parent The table that holds the grouped object's table
   * @param name The grouped object's name in {@code parent}
   */
  void write(LogTable parent, String name) {
    if (names.isEmpty()) {
      return;
    }
    if (!written) {
      written = true;
      paths.addGroup(parent.path() + name);
      parent.setProperty(name, FIELDS, toJson(names));
    }
    parent.put(name, values);
  }

  /**
   * Formats value names as a JSON array of strings.
   *
   * @param names The names
   * @return The array, such as {@code ["Position","Velocity"]}
   */
  static String toJson(List<String> names) {
    StringBuilder json = new StringBuilder("[");
    for (String name : names) {
      if (json.length() > 1) {
        json.append(',');
      }
      json.append('"');
      for (char c : name.toCharArray()) {
        if (c == '"' || c == '\\') {
          json.append('\\').append(c);
        } else if (c < 0x20) {
          json.append(String.format("\\u%04x", (int) c));
        } else {
          json.append(c);
        }
      }
      json.append('"');
    }
    return json.append(']').toString();
  }

  /**
   * Reads the value names of a group entry from its metadata.
   *
   * @param metadata The entry's metadata, such as {@code {"fields":["Position","Velocity"]}}
   * @return The names, or null if the metadata does not list any
   */
  static List<String> parseFields(String metadata) {
    String key = "\"" + FIELDS + "\"";
    int keyIndex = metadata.indexOf(key);
    if (keyIndex < 0) {
      return null;
    }
    int i = skipSpaces(metadata, keyIndex + key.length());
    if (!charAt(metadata, i, ':')) {
      return null;
    }
    i = skipSpaces(metadata, i + 1);
    if (!charAt(metadata, i, '[')) {
      return null;
    }
    List<String> names = new ArrayList<>();
    i = skipSpaces(metadata, i + 1);
    if (charAt(metadata, i, ']')) {
      return names;
    }
    while (charAt(metadata, i, '"')) {
      StringBuilder name = new StringBuilder();
      i++;
      while (i < metadata.length() && metadata.charAt(i) != '"') {
        char c = metadata.charAt(i++);
        if (c != '\\') {
          name.append(c);
          continue;
        }
        if (i >= metadata.length()) {
          return null;
        }
        char escaped = metadata.charAt(i++);
        switch (escaped) {
          case 'b' -> name.append('\b');
          case 'f' -> name.append('\f');
          case 'n' -> name.append('\n');
          case 'r' -> name.append('\r');
          case 't' -> name.append('\t');
          case 'u' -> {
            if (i + 4 > metadata.length()) {
              return null;
            }
            try {
              name.append((char) Integer.parseInt(metadata.substring(i, i + 4), 16));
            } catch (NumberFormatException e) {
              return null;
            }
            i += 4;
          }
          default -> name.append(escaped);
        }
      }
      if (i >= metadata.length()) {
        return null;
      }
      names.add(name.toString());
      i = skipSpaces(metadata, i + 1);
      if (charAt(metadata, i, ']')) {
        return names;
      }
      if (!charAt(metadata, i, ',')) {
        return null;
      }
      i = skipSpaces(metadata, i + 1);
    }
    return null;
  }

  private static int skipSpaces(String text, int index) {
    while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
      index++;
    }
    return index;
  }

  private static boolean charAt(String text, int index, char c) {
    return index < text.length() && text.charAt(index) == c;
  }
}
