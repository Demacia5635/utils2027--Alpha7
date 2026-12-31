package first.demacia.utils.log;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Routes paths shared by telemetry, grouped file entries and tunables. Each grouped value
 * goes to the dashboard only, and the group's array to the log file only. Tunables own their
 * NetworkTables topics, so matching telemetry only goes to the file.
 * <p>
 * Paths are compared as WPILib passes them to backends, such as {@code "/motors/arm/Position"}.
 * A path must be added before its first write, because the backend routes a path when it first
 * sees it.
 * </p>
 */
final class GroupPaths {
  private final Set<String> fields = ConcurrentHashMap.newKeySet();
  private final Set<String> groups = ConcurrentHashMap.newKeySet();
  private final Set<String> tunables = ConcurrentHashMap.newKeySet();

  // A simulated sensor can log and tune the same value. Let only the tunable publish it
  // to NetworkTables, or the sensor's own telemetry will be read back as dashboard edits.
  boolean claimTunable(String path) {
    return tunables.add("/" + path);
  }

  /**
   * Marks a value that the log file keeps inside its group's array.
   *
   * @param path The value's path, such as {@code "/motors/arm/Position"}
   */
  void addField(String path) {
    fields.add(path);
  }

  /**
   * Marks a group's array, which only the log file needs.
   *
   * @param path The group's path, such as {@code "/motors/arm"}
   */
  void addGroup(String path) {
    groups.add(path);
  }

  /**
   * @param telemetryPath The path as WPILib passes it to backends
   * @return false if the value is written to the file inside a group's array
   */
  boolean toFile(String telemetryPath) {
    return !fields.contains(telemetryPath);
  }

  /**
   * @param telemetryPath The path as WPILib passes it to backends
   * @return false if the path is a group's array or already published by a tunable
   */
  boolean toDashboard(String telemetryPath) {
    return !groups.contains(telemetryPath) && !tunables.contains(telemetryPath)
        && !(telemetryPath.endsWith("/.type")
            && tunables.contains(telemetryPath.substring(0, telemetryPath.length() - "/.type".length())));
  }
}
