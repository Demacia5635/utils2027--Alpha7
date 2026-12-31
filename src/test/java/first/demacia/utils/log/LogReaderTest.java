package first.demacia.utils.log;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.wpilib.datalog.DataLogRecord;
import org.wpilib.datalog.DataLogWriter;
import org.wpilib.networktables.NetworkTableInstance;
import org.wpilib.telemetry.Telemetry;
import org.wpilib.telemetry.TelemetryRegistry;

class LogReaderTest {
  @TempDir Path dir;

  private NetworkTableInstance inst;
  private DataLogWriter writer;
  private LoggedValues values;
  private File file;

  @BeforeEach
  void setUp() throws Exception {
    file = dir.resolve("test.wpilog").toFile();
    inst = NetworkTableInstance.create();
    writer = new DataLogWriter(file.toString());
    GroupPaths groupPaths = new GroupPaths();
    TelemetryRegistry.registerBackend("",
        LogBackend.create(inst, writer, new DebugPaths(), groupPaths, () -> false));
    values = new LoggedValues(new LogTable(Telemetry.getTable()), new DebugPaths(), groupPaths, s -> {},
        () -> false);
  }

  @AfterEach
  void tearDown() {
    finishWriting();
    inst.close();
  }

  private void finishWriting() {
    if (writer == null) return;
    TelemetryRegistry.reset();
    writer.close();
    writer = null;
  }

  private static Loggable motor() {
    return table -> {
      for (String name : new String[] {"Position", "Velocity", "Acceleration", "Voltage"}) {
        table.recordEveryLoop(name);
      }
      table.put("Position", 1.0);
      table.put("Velocity", 2.0);
      table.put("Acceleration", 3.0);
      table.put("Voltage", 6.0);
    };
  }

  /** A motor whose numbers are grouped in the file; its position grows by one every loop */
  private static Loggable groupedMotor() {
    double[] position = {0.0};
    return new Loggable() {
      @Override
      public void log(LogTable table) {
        position[0] += 1.0;
        table.put("Is Connected", true);
        table.put("Position", position[0]);
        table.put("Velocity", 2.0);
        table.put("Acceleration", 3.0);
        table.put("Voltage", 6.0);
      }

      @Override
      public boolean groupInFile() {
        return true;
      }
    };
  }

  private void writeFiveUpdates(String path, Loggable loggable) {
    values.add(path, loggable, Log.Dashboard.ALWAYS);
    for (int i = 0; i < 5; i++) {
      values.update();
    }
    finishWriting();
  }

  private Map<String, List<LogReader.Entry>> readAfterFiveUpdates(String path, Loggable loggable) {
    writeFiveUpdates(path, loggable);
    return LogReader.getGroups(file, info -> info.name().startsWith("Telemetry/"));
  }

  private static LogReader.Entry named(List<LogReader.Entry> entries, String name) {
    return entries.stream().filter(entry -> entry.name.equals(name)).findFirst().orElse(null);
  }

  @Test
  void groupedMotorIsOneFileEntryThatListsItsNamesInTheMetadata() throws IOException {
    writeFiveUpdates("motors/arm", groupedMotor());

    Map<String, DataLogRecord.StartRecordData> starts = LogFiles.starts(Files.readAllBytes(file.toPath()));

    DataLogRecord.StartRecordData arm = starts.get("Telemetry/motors/arm");
    assertNotNull(arm, starts.keySet().toString());
    assertEquals("double[]", arm.type);
    assertEquals("{\"fields\":[\"Position\",\"Velocity\",\"Acceleration\",\"Voltage\"]}", arm.metadata);
    assertFalse(starts.containsKey("Telemetry/motors/arm/Position"));
    assertTrue(starts.containsKey("Telemetry/motors/arm/Is Connected"));
  }

  @Test
  void groupedMotorIsReadBackAsOneSeriesPerValue() {
    List<LogReader.Entry> arm = readAfterFiveUpdates("motors/arm", groupedMotor()).get("Telemetry/motors/arm");

    assertNotNull(arm);
    LogReader.Entry position = named(arm, "Position");
    LogReader.Entry voltage = named(arm, "Voltage");
    assertNotNull(position);
    assertNotNull(voltage);
    assertEquals(List.of(1.0, 2.0, 3.0, 4.0, 5.0), position.data.stream().map(point -> point.value).toList());
    // Written in the same array as the position, so it has a sample for every one of the position's
    assertEquals(5, voltage.data.size());
    assertEquals(6.0, voltage.data.get(0).value);
    assertEquals(true, named(arm, "Is Connected").data.get(0).value);
  }

  @Test
  void filterSeesEachGroupedValueByItsOwnPath() {
    writeFiveUpdates("motors/arm", groupedMotor());

    List<LogReader.Entry> arm =
        LogReader.getGroups(file, info -> info.name().endsWith("/Voltage")).get("Telemetry/motors/arm");

    assertNotNull(arm);
    assertEquals(1, arm.size());
    assertEquals("Voltage", arm.get(0).name);
    assertEquals(5, arm.get(0).data.size());
  }

  @Test
  void motorGroupHasFourEqualLengthSeries() {
    Map<String, List<LogReader.Entry>> groups = readAfterFiveUpdates("motors/arm", motor());

    List<LogReader.Entry> arm = groups.get("Telemetry/motors/arm");
    assertNotNull(arm);
    assertEquals(4, arm.size());
    for (LogReader.Entry entry : arm) {
      assertEquals(5, entry.data.size(), entry.name);
      if (entry.name.equals("Voltage")) {
        for (LogReader.EntryPoint point : entry.data) {
          assertEquals(6.0, point.value);
        }
      }
    }
  }

  @Test
  void replayEntriesAreSkipped() {
    values.add("motors/arm", motor(), Log.Dashboard.ALWAYS);
    values.add("replay/motors/arm", motor(), Log.Dashboard.ALWAYS);
    for (int i = 0; i < 5; i++) {
      values.update();
    }
    finishWriting();

    Map<String, List<LogReader.Entry>> groups =
        LogReader.getGroups(file, info -> info.name().startsWith("Telemetry/"));

    assertTrue(groups.containsKey("Telemetry/motors/arm"));
    assertFalse(groups.containsKey("Telemetry/replay/motors/arm"));
    assertEquals(1, groups.size());
  }

  @Test
  void arrayEntryIsReadBackAsArray() {
    values.add("chassis", table -> table.put("Pose", new double[] {1.0, 2.5, -3.0}),
        Log.Dashboard.ALWAYS);
    values.update();
    finishWriting();

    List<LogReader.Entry> chassis =
        LogReader.getGroups(file, info -> true).get("Telemetry/chassis");

    assertNotNull(chassis);
    Object value = chassis.get(0).data.get(0).value;
    assertTrue(value instanceof double[]);
    assertArrayEquals(new double[] {1.0, 2.5, -3.0}, (double[]) value);
  }

  @Test
  void legacyGroupFilterRetainsTheOriginalArrayIndicesAndTimestamp() {
    int id = writer.start("Double/arm:pos,vel|lift:pos,vel", "double[]", "motor|motor");
    writer.appendDoubleArray(id, new double[] {1.0, 2.0, 3.0, 4.0}, 123_456_000L);
    finishWriting();

    var groups = LogReader.getGroups(file, info -> info.name().equals("lift/vel"));

    assertEquals(1, groups.size());
    var velocity = named(groups.get("motor/lift"), "vel");
    assertEquals(4.0, velocity.data.getFirst().value);
    assertEquals(123_456L, velocity.data.getFirst().time);
  }

  @Test
  void readingAnotherLogDoesNotClearPreviousResults() {
    var all = readAfterFiveUpdates("motors/arm", groupedMotor());
    var voltageOnly = LogReader.getGroups(file, info -> info.name().endsWith("/Voltage"));

    assertEquals(1, voltageOnly.get("Telemetry/motors/arm").size());
    assertEquals(5, all.get("Telemetry/motors/arm").size());
  }
}
