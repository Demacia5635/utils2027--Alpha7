package first.demacia.utils.log;

/**
 * An object that writes its own values to the log.
 */
public interface Loggable {
  /**
   * Writes this object's current values.
   *
   * @param table The table to write to, already positioned at this object's path
   */
  void log(LogTable table);

  /**
   * The type name that dashboards use to pick a widget for this object.
   *
   * @return The type name such as {@code "Motor"}, or null for no type
   */
  default String logType() {
    return null;
  }

  /**
   * Whether the log file keeps this object's numbers in one entry instead of one entry per value.
   * The entry is a {@code double[]} at this object's path, and its metadata lists the value names
   * once. The dashboard still gets every value on its own. Flags, whole numbers, text, arrays and
   * values in child tables are written on their own as usual.
   *
   * @return true to group the numbers; false (the default) for one entry per value
   */
  default boolean groupInFile() {
    return false;
  }
}
