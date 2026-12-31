package first.demacia.utils.elastic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import first.demacia.utils.log.LogTable;
import first.demacia.utils.sensors.SensorInterface;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.wpilib.networktables.NetworkTableInstance;

class ElasticGeneratorTest {
  private record Sensor(String name) implements SensorInterface {
    @Override public String getName() { return name; }
    @Override public void checkElectronics() {}
    @Override public void log(LogTable table) {}
  }

  @Test
  void findsSensorTopicsOnlyUnderLogAndKeepsTheirCase() {
    try (var inst = NetworkTableInstance.create()) {
      var generator = new ElasticGenerator(inst);
      generator.registerSensor(new Sensor("gyro"));
      generator.registerSensor(new Sensor("encoder"));
      generator.registerSensor(new Sensor("legacy"));
      inst.getEntry("/Log/sensors/gyro/is Connected").setBoolean(true);
      inst.getEntry("/Log/sensors/encoder/Is Connected").setBoolean(false);
      inst.getEntry("/SmartDashboard/sensors/legacy/is Connected").setBoolean(true);

      String json = generator.buildLayout(null);

      assertTrue(json.contains("\"/Log/sensors/gyro/is Connected\""));
      assertTrue(json.contains("\"/Log/sensors/encoder/Is Connected\""));
      assertFalse(json.contains("legacy"));
      assertTrue(json.contains("\"/Log/elastic/Status\""));
      assertFalse(Pattern.compile("\"topic\"\\s*:\\s*\"(?!/Log/)").matcher(json).find());
    }
  }
}
