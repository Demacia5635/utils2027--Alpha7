package first.demacia.utils.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.wpilib.command2.CommandScheduler;
import org.wpilib.command2.InstantCommand;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.networktables.NetworkTableInstance;
import org.wpilib.telemetry.Telemetry;
import org.wpilib.tunable.TunableBoolean;

import first.demacia.utils.log.Log.LogLevel;

/** Everything the robot publishes to NetworkTables must be under /Log, and only once. */
class LogNetworkTablesRootTest {
  private static final NetworkTableInstance inst = NetworkTableInstance.getDefault();

  @BeforeAll
  static void setUp() {
    HAL.initialize();
    // Loading Log registers its backends
    Log.clearEntries();
  }

  private static boolean exists(String topic) {
    return inst.getTopic(topic).exists();
  }

  @Test
  void tunableBooleanIsUnderLog() {
    TunableBoolean flag = Log.addBoolean("test/root/flag", true);
    assertTrue(flag.get());
    assertTrue(exists("/Log/test/root/flag"));
    assertFalse(exists("/Tunables/test/root/flag"));
  }

  @Test
  void complexTunableIsUnderLog() {
    Log.putData("test/root/command", new InstantCommand(() -> {}));
    assertTrue(exists("/Log/test/root/command/.type"));
    assertFalse(exists("/Tunables/test/root/command/.type"));
  }

  @Test
  void telemetryIsUnderLog() {
    Telemetry.log("test/root/telemetry", 4.0);
    assertTrue(exists("/Log/test/root/telemetry"));
    assertFalse(exists("/Telemetry/test/root/telemetry"));
  }

  @Test
  void editableValueIsPublishedOnlyOnce() {
    String name = "test/root/editable";
    double[] value = {1.5};
    LogEntry<Double> entry = Log.putData(name, () -> value[0], v -> value[0] = v);
    CommandScheduler.getInstance().run();

    // The dashboard copy is the Tunable; the getter goes to the log file only
    assertEquals(LogLevel.LOG_ONLY, entry.getLogLevel());
    assertEquals("double", inst.getTopic("/Log/" + name).getTypeString());
    assertFalse(exists("/Tunables/" + name));
  }

  @Test
  void builderValuesArePublishedOnlyOnce() {
    String name = "test/root/group";
    double[] kP = {0.5};
    Log.putData(name, "PID", builder -> builder
        .addDoubleProperty("kP", () -> kP[0], v -> kP[0] = v));
    CommandScheduler.getInstance().run();

    assertEquals("double", inst.getTopic("/Log/" + name + "/kP").getTypeString());
    assertFalse(exists("/Tunables/" + name + "/kP"));
  }
}
