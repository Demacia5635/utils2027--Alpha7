package first.demacia.utils.log;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.wpilib.math.util.geometry.Pose2d;
import org.wpilib.math.util.geometry.Rotation2d;
import org.wpilib.telemetry.MockTelemetryBackend;
import org.wpilib.telemetry.Telemetry;
import org.wpilib.telemetry.TelemetryRegistry;

class LoggedValuesTest {
  private MockTelemetryBackend backend;
  private DebugPaths debugPaths;
  private GroupPaths groupPaths;
  private List<String> warnings;
  private boolean[] isComp;
  private LoggedValues values;

  @BeforeEach
  void setUp() {
    backend = new MockTelemetryBackend();
    TelemetryRegistry.registerBackend("", backend);
    debugPaths = new DebugPaths();
    groupPaths = new GroupPaths();
    warnings = new ArrayList<>();
    isComp = new boolean[] {false};
    values = new LoggedValues(new LogTable(Telemetry.getTable()), debugPaths, groupPaths, warnings::add,
        () -> isComp[0]);
  }

  @AfterEach
  void tearDown() {
    TelemetryRegistry.reset();
  }

  private static Loggable voltage(double volts, String type) {
    return new Loggable() {
      @Override
      public void log(LogTable table) {
        table.put("Voltage", volts);
      }

      @Override
      public String logType() {
        return type;
      }
    };
  }

  private static Loggable grouped(Consumer<LogTable> log) {
    return new Loggable() {
      @Override
      public void log(LogTable table) {
        log.accept(table);
      }

      @Override
      public boolean groupInFile() {
        return true;
      }
    };
  }

  @Test
  void supplierIsWrittenOnEveryUpdate() {
    double[] angle = {1.0};
    values.add("arm/angle", () -> angle[0], Log.Dashboard.ALWAYS);

    values.update();
    assertEquals(1.0, backend.getLastValue("/arm/angle", Double.class));
    angle[0] = 2.0;
    values.update();

    assertEquals(2.0, backend.getLastValue("/arm/angle", Double.class));
  }

  @Test
  void unchangedValueIsNotWrittenAgain() {
    values.add("arm/angle", () -> 1.0, Log.Dashboard.ALWAYS);
    values.update();

    backend.clear();
    values.update();

    assertNull(backend.getLastAction("/arm/angle"));
  }

  @Test
  void arrayChangedInPlaceIsWrittenAgain() {
    double[] pose = {1.5, 2.5};
    values.add("arm/pose", () -> pose, Log.Dashboard.ALWAYS);
    values.update();

    pose[0] = 3.5;
    backend.clear();
    values.update();

    assertArrayEquals(new double[] {3.5, 2.5}, backend.getLastValue("/arm/pose", double[].class));
  }

  @Test
  void unchangedValueIsWrittenAgainWhenCompetitionModeChanges() {
    // A DEBUG value that changed during competition never reached the dashboard;
    // it must be written again once competition ends, even though it did not change since
    values.add("arm/angle", () -> 1.0, Log.Dashboard.ALWAYS);
    values.update();

    isComp[0] = true;
    backend.clear();
    values.update();

    assertEquals(1.0, backend.getLastValue("/arm/angle", Double.class));
  }

  @Test
  void registrationMadeDuringUpdateIsWrittenNextUpdate() {
    boolean[] registered = {false};
    values.add("parent", table -> {
      if (!registered[0]) {
        registered[0] = true;
        values.add("child", () -> 7.0, Log.Dashboard.ALWAYS);
      }
    }, Log.Dashboard.ALWAYS);
    // Registered after "parent", so the update is still iterating when "child" is added
    values.add("sibling", () -> 1.0, Log.Dashboard.ALWAYS);

    values.update();
    values.update();

    assertEquals(7.0, backend.getLastValue("/child", Double.class));
    assertTrue(warnings.isEmpty(), warnings.toString());
  }

  @Test
  void loggableWritesUnderItsPath() {
    values.add("motors/arm", voltage(3.5, null), Log.Dashboard.ALWAYS);

    values.update();

    assertEquals(3.5, backend.getLastValue("/motors/arm/Voltage", Double.class));
  }

  @Test
  void loggableTypeIsWritten() {
    values.add("motors/arm", voltage(3.5, "Motor"), Log.Dashboard.ALWAYS);

    values.update();

    assertEquals("Motor",
        backend.getLastValue("/motors/arm/.type", MockTelemetryBackend.LogStringValue.class).value());
  }

  @Test
  void reRegisteringReplacesAndWarns() {
    values.add("arm/angle", () -> 1.0, Log.Dashboard.ALWAYS);
    values.add("arm/angle", () -> 2.0, Log.Dashboard.ALWAYS);

    values.update();

    assertEquals(2.0, backend.getLastValue("/arm/angle", Double.class));
    assertEquals(1, warnings.size());
    assertTrue(warnings.get(0).contains("arm/angle"));
  }

  @Test
  void removedPathIsNoLongerWritten() {
    double[] angle = {1.0};
    values.add("arm/angle", () -> angle[0], Log.Dashboard.ALWAYS);
    values.update();

    values.remove("arm/angle");
    angle[0] = 2.0;
    backend.clear();
    values.update();

    assertNull(backend.getLastAction("/arm/angle"));
    assertTrue(backend.getActions().isEmpty());
  }

  @Test
  void throwingSupplierDoesNotStopOthers() {
    Supplier<Double> bad = () -> {
      throw new IllegalStateException("boom");
    };
    values.add("bad", bad, Log.Dashboard.ALWAYS);
    values.add("good", () -> 5.0, Log.Dashboard.ALWAYS);

    values.update();
    values.update();

    assertEquals(5.0, backend.getLastValue("/good", Double.class));
    assertEquals(1, warnings.size());
  }

  @Test
  void nullValueIsSkippedWithoutStoppingOthers() {
    values.add("missing", () -> null, Log.Dashboard.ALWAYS);
    values.add("good", () -> 5.0, Log.Dashboard.ALWAYS);

    values.update();

    assertNull(backend.getLastAction("/missing"));
    assertEquals(5.0, backend.getLastValue("/good", Double.class));
    assertTrue(warnings.isEmpty());
  }

  @Test
  void debugRegistrationAddsDebugPath() {
    assertFalse(debugPaths.contains("/arm/angle"));

    values.add("arm/angle", () -> 1.0, Log.Dashboard.DEBUG);

    assertTrue(debugPaths.contains("/arm/angle"));
  }

  @Test
  void doubleArraySupplierIsLoggedAsArray() {
    values.add("arm/pose", () -> new double[] {1.5, 2.5}, Log.Dashboard.ALWAYS);

    values.update();

    assertArrayEquals(new double[] {1.5, 2.5}, backend.getLastValue("/arm/pose", double[].class));
  }

  @Test
  void longAndStringArraySuppliersAreLoggedAsArrays() {
    values.add("arm/ids", () -> new long[] {4L, 5L}, Log.Dashboard.ALWAYS);
    values.add("arm/names", () -> new String[] {"a", "b"}, Log.Dashboard.ALWAYS);

    values.update();

    assertArrayEquals(new long[] {4L, 5L}, backend.getLastValue("/arm/ids", long[].class));
    assertArrayEquals(new String[] {"a", "b"}, backend.getLastValue("/arm/names", String[].class));
  }

  @Test
  void recordEveryLoopKeepsDuplicates() {
    Loggable loggable = table -> {
      table.recordEveryLoop("Voltage");
      table.put("Voltage", 3.5);
    };
    values.add("motors/arm", loggable, Log.Dashboard.ALWAYS);

    values.update();
    values.update();

    assertTrue(backend.getActions().stream().anyMatch(action ->
        action.path().equals("/motors/arm/Voltage")
            && action.value() instanceof MockTelemetryBackend.KeepDuplicateValue));
  }

  @Test
  void structArraySupplierIsLoggedAsStructArray() {
    values.add("arm/poses", () -> new Pose2d[] {new Pose2d(), new Pose2d(1.0, 2.0, new Rotation2d())},
        Log.Dashboard.ALWAYS);

    values.update();

    assertTrue(backend.getLastAction("/arm/poses").value() instanceof MockTelemetryBackend.LogStructArrayValue);
  }

  @Test
  void throwingSupplierWarningNamesTheFailingLine() {
    values.add("bad", () -> {
      throw new IllegalStateException("boom");
    }, Log.Dashboard.ALWAYS);

    values.update();

    assertTrue(warnings.get(0).contains("LoggedValuesTest"), warnings.get(0));
  }

  @Test
  void groupedLoggableWritesItsNumbersAsOneArray() {
    values.add("motors/arm", grouped(table -> {
      table.put("Position", 1.5);
      table.put("Velocity", Double.valueOf(2.5));
    }), Log.Dashboard.ALWAYS);

    values.update();

    assertArrayEquals(new double[] {1.5, 2.5}, backend.getLastValue("/motors/arm", double[].class));
  }

  @Test
  void groupedLoggableListsItsValueNamesOnce() {
    values.add("motors/arm", grouped(table -> {
      table.put("Position", 1.5);
      table.put("Velocity", 2.5);
    }), Log.Dashboard.ALWAYS);

    values.update();
    values.update();

    List<Object> properties = backend.getActions().stream()
        .filter(action -> action.path().equals("/motors/arm"))
        .map(MockTelemetryBackend.Action::value)
        .filter(value -> value instanceof MockTelemetryBackend.SetPropertyValue)
        .toList();
    assertEquals(List.of(new MockTelemetryBackend.SetPropertyValue("fields", "[\"Position\",\"Velocity\"]")),
        properties);
  }

  @Test
  void groupedValuesStillReachTheDashboardOneByOne() {
    values.add("motors/arm", grouped(table -> table.put("Position", 1.5)), Log.Dashboard.ALWAYS);

    values.update();

    assertEquals(1.5, backend.getLastValue("/motors/arm/Position", Double.class));
  }

  @Test
  void groupedValuesSkipTheFileAndTheArraySkipsTheDashboard() {
    values.add("motors/arm", grouped(table -> table.put("Position", 1.5)), Log.Dashboard.ALWAYS);

    values.update();

    assertFalse(groupPaths.toFile("/motors/arm/Position"));
    assertTrue(groupPaths.toDashboard("/motors/arm/Position"));
    assertTrue(groupPaths.toFile("/motors/arm"));
    assertFalse(groupPaths.toDashboard("/motors/arm"));
  }

  @Test
  void flagsAndWholeNumbersAreNotGrouped() {
    values.add("motors/arm", grouped(table -> {
      table.put("Is Connected", true);
      table.put("ControlMode", 3L);
      table.put("Position", 1.5);
    }), Log.Dashboard.ALWAYS);

    values.update();

    assertArrayEquals(new double[] {1.5}, backend.getLastValue("/motors/arm", double[].class));
    assertEquals(true, backend.getLastValue("/motors/arm/Is Connected", Boolean.class));
    assertTrue(groupPaths.toFile("/motors/arm/Is Connected"));
    assertTrue(groupPaths.toFile("/motors/arm/ControlMode"));
  }

  @Test
  void numberFirstWrittenAfterTheFirstUpdateIsWrittenOnItsOwn() {
    boolean[] late = {false};
    values.add("motors/arm", grouped(table -> {
      table.put("Position", 1.5);
      if (late[0]) {
        table.put("Late", 4.0);
      }
    }), Log.Dashboard.ALWAYS);
    values.update();

    late[0] = true;
    values.update();

    assertArrayEquals(new double[] {1.5}, backend.getLastValue("/motors/arm", double[].class));
    assertEquals(4.0, backend.getLastValue("/motors/arm/Late", Double.class));
    assertTrue(groupPaths.toFile("/motors/arm/Late"));
  }

  @Test
  void loggableIsNotGroupedByDefault() {
    values.add("motors/arm", voltage(3.5, null), Log.Dashboard.ALWAYS);

    values.update();

    assertNull(backend.getLastAction("/motors/arm"));
    assertTrue(groupPaths.toFile("/motors/arm/Voltage"));
  }
}
