package first.demacia.utils.log;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The values and objects that are written to the log on every robot loop, in registration order.
 */
final class LoggedValues {
  private final LogTable root;
  private final DebugPaths debugPaths;
  private final GroupPaths groupPaths;
  private final Consumer<String> warn;
  private final BooleanSupplier isComp;
  private final Map<String, Consumer<LogTable>> entries = new LinkedHashMap<>();
  /** The entries as of the last change to them, iterated by {@link #update()}; null after a change */
  private List<Map.Entry<String, Consumer<LogTable>>> snapshot;
  private final Set<String> warned = new HashSet<>();
  /** The last value written for each supplier path, for values that cannot change in place */
  private final Map<String, Object> lastWritten = new HashMap<>();
  private boolean wasComp = false;

  /**
   * @param root The table values are written to
   * @param debugPaths Receives the paths registered as DEBUG
   * @param groupPaths Receives the paths of objects grouped in the log file
   * @param warn Receives a warning for a failing or re-registered value
   * @param isComp Whether the robot is in competition; when it changes, every value is written again
   *     so DEBUG values hidden from the dashboard during competition show their current value
   */
  LoggedValues(LogTable root, DebugPaths debugPaths, GroupPaths groupPaths, Consumer<String> warn,
      BooleanSupplier isComp) {
    this.root = root;
    this.debugPaths = debugPaths;
    this.groupPaths = groupPaths;
    this.warn = warn;
    this.isComp = isComp;
  }

  /**
   * Registers a value that is read on every update and written when it changed.
   *
   * @param path The log path
   * @param supplier Provides the value; a null value is skipped
   * @param level DEBUG keeps the path off the dashboard during competition
   */
  void add(String path, Supplier<?> supplier, Log.Dashboard level) {
    register(path, level, table -> {
      Object value = supplier.get();
      if (!isImmutable(value)) {
        // An array or other object may have changed in place, so it is always written
        lastWritten.remove(path);
        table.put(path, value);
        return;
      }
      if (value.equals(lastWritten.get(path))) {
        return;
      }
      table.put(path, value);
      lastWritten.put(path, value);
    });
  }

  /**
   * Registers an object that writes its own values on every update. If the object is grouped in the
   * file, its numbers are also written as one array at {@code path}.
   *
   * @param path The log path of the object's table
   * @param loggable The object
   * @param level DEBUG keeps the path off the dashboard during competition
   */
  void add(String path, Loggable loggable, Log.Dashboard level) {
    FileGroup group = loggable.groupInFile() ? new FileGroup(groupPaths) : null;
    register(path, level, table -> {
      LogTable objectTable = table.table(path, group);
      String type = loggable.logType();
      if (type != null) {
        objectTable.setType(type);
      }
      loggable.log(objectTable);
      if (group != null) {
        group.write(table, path);
      }
    });
  }

  /**
   * Stops writing a path.
   *
   * @param path The log path it was registered with
   */
  void remove(String path) {
    entries.remove(path);
    snapshot = null;
    warned.remove(path);
    lastWritten.remove(path);
  }

  /**
   * Writes every registered value that changed and every object; a failing one is warned about once
   * and does not stop the rest.
   */
  void update() {
    boolean comp = isComp.getAsBoolean();
    if (comp != wasComp) {
      wasComp = comp;
      lastWritten.clear();
    }

    // Iterate a copy so that a registration made by a loggable does not break the iteration;
    // the copy is rebuilt only after registrations change, not on every loop
    if (snapshot == null) {
      snapshot = List.copyOf(entries.entrySet());
    }
    for (Map.Entry<String, Consumer<LogTable>> entry : snapshot) {
      try {
        entry.getValue().accept(root);
      } catch (RuntimeException e) {
        if (warned.add(entry.getKey())) {
          StackTraceElement[] trace = e.getStackTrace();
          String where = trace.length > 0 ? " at " + trace[0] : "";
          warn.accept("Failed to log " + entry.getKey() + ": " + e + where);
        }
      }
    }
  }

  private void register(String path, Log.Dashboard level, Consumer<LogTable> writer) {
    if (level == Log.Dashboard.DEBUG) {
      debugPaths.add(path);
    }
    snapshot = null;
    if (entries.put(path, writer) != null) {
      warn.accept("Log path " + path + " was registered twice; the later registration replaces the earlier one");
    }
    warned.remove(path);
    lastWritten.remove(path);
  }

  /** True for values that cannot change after they are returned, so comparing them finds every change. */
  private static boolean isImmutable(Object value) {
    return value instanceof Double || value instanceof Float || value instanceof Long
        || value instanceof Integer || value instanceof Short || value instanceof Byte
        || value instanceof Boolean || value instanceof Character || value instanceof String
        || value instanceof Enum;
  }
}
