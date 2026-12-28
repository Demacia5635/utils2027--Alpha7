package first.demacia.utils.sensors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.wpilib.hardware.bus.CANPort;

class AnalogSensorConfigTest {
  private static final class CanSensorConfig extends AnalogSensorConfig<CanSensorConfig> {
    CanSensorConfig(String name, int id, CANPort port) {
      super(name, id, port);
    }
  }

  @Test
  void keepsTheSelectedCanPortAndDeviceIdThroughCalibration() {
    CanSensorConfig config = new CanSensorConfig("distance", 17, CANPort.CAN_S2);
    assertSame(config, config.withOffset(0.25));
    assertEquals("distance", config.name);
    assertSame(CANPort.CAN_S2, config.canbus);
    assertEquals(17, config.id);
    assertEquals(0.25, config.offset);
  }

  @Test
  void analogEncoderKeepsItsSmartIoChannel() {
    AnalogEncoderConfig config = new AnalogEncoderConfig("arm", 5).withOffset(Math.PI);
    assertEquals(5, config.echoChannel);
    assertEquals(Math.PI, config.offset);
    assertSame(AnalogEncoder.class, config.getSensorClass());
  }
}
