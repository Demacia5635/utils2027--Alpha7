package first.demacia.utils.log;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.wpilib.command2.Commands;
import org.wpilib.datalog.DataLogWriter;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.networktables.NetworkTableInstance;
import org.wpilib.smartdashboard.Field2d;
import org.wpilib.telemetry.Telemetry;
import org.wpilib.telemetry.TelemetryRegistry;
import org.wpilib.tunable.TunableRegistry;

class DashboardTest {
  private final NetworkTableInstance inst = NetworkTableInstance.create();
  private final ByteArrayOutputStream stream = new ByteArrayOutputStream();
  private final DataLogWriter log = new DataLogWriter(stream);
  private Tuning tuning;

  @BeforeAll
  static void initHal() {
    HAL.initialize();
  }

  @BeforeEach
  void setUp() {
    var paths = new GroupPaths();
    TelemetryRegistry.registerBackend("", LogBackend.create(inst, log, new DebugPaths(), paths, () -> false));
    tuning = Tuning.create(inst, log, message -> fail(message), paths);
  }

  @AfterEach
  void tearDown() {
    TunableRegistry.reset();
    TelemetryRegistry.reset();
    log.close();
    inst.close();
  }

  @Test
  void chooserAcceptsEditsWithoutCreatingLegacyDashboardTopics() {
    var chooser = tuning.<Integer>chooser("demo/mode");
    chooser.addDefault("A", 1);
    chooser.add("B", 2);
    TunableRegistry.update();

    var mode = inst.getTable("Log/demo/mode");
    assertEquals("Selectable", mode.getEntry(".type").getString(""));
    assertArrayEquals(new String[] {"A", "B"}, mode.getEntry("options").getStringArray(new String[0]));
    assertEquals(0, inst.getTopics("/SmartDashboard/").length);
    assertEquals(0, inst.getTopics("/Tunables/").length);

    mode.getEntry("selected/tune").setString("B");
    TunableRegistry.update();
    assertEquals(2, chooser.getSelected());
    log.flush();
    assertEquals("B", LogFiles.lastValues(stream.toByteArray()).get("Tunables/demo/mode"));
  }

  @Test
  void simulatedSensorDoesNotReadItsOwnTelemetryAsAnEdit() {
    double[] position = {1.0};
    tuning.group("sensors/encoder", "Encoder",
        table -> table.number("Value", () -> position[0], v -> position[0] = v));
    TunableRegistry.update();

    Telemetry.log("sensors/encoder/Value", 9.0);
    Telemetry.log("sensors/encoder/is Connected", true);
    TunableRegistry.update();
    assertEquals(1.0, position[0]);
    var sensor = inst.getTable("Log/sensors/encoder");
    assertEquals(1.0, sensor.getEntry("Value").getDouble(0));
    assertTrue(sensor.getEntry("is Connected").getBoolean(false));

    sensor.getEntry("Value").setDouble(4.0);
    TunableRegistry.update();
    assertEquals(4.0, position[0]);
    log.flush();
    var recorded = LogFiles.lastValues(stream.toByteArray());
    assertEquals(9.0, recorded.get("Telemetry/sensors/encoder/Value"));
    assertEquals(4.0, recorded.get("Tunables/sensors/encoder/Value"));
  }

  @Test
  void commandFieldAndTelemetryAppearTogether() {
    tuning.button("chassis/reset gyro", Commands.none());
    tuning.field("chassis/field", new Field2d());
    Telemetry.log("chassis/gyro angle", 42.0);
    TunableRegistry.update();

    var chassis = inst.getTable("Log/chassis");
    assertEquals("Command", chassis.getEntry("reset gyro/.type").getString(""));
    assertTrue(chassis.containsKey("reset gyro/running"));
    assertEquals("Field2d", chassis.getEntry("field/.type").getString(""));
    assertEquals(42.0, chassis.getEntry("gyro angle").getDouble(0));
    assertEquals(0, inst.getTopics("/Telemetry/").length);
    assertEquals(0, inst.getTopics("/Tunables/").length);
    assertEquals(0, inst.getTopics("/SmartDashboard/").length);
  }
}
