package first.demacia.utils.motors;

import org.wpilib.hardware.bus.CANPort;

/**
 * * Configuration class specifically for TalonFX motors.
 * Extends the base configuration to support Phoenix 6 specific parameters.
 */
public class TalonFXConfig extends BaseMotorConfig<TalonFXConfig> {

  /**
   * * Creates a new TalonFX Configuration.
   * 
   * @param id     The CAN bus ID of the motor
   * @param canbus The name of the CAN bus
   * @param name   The name of motor for logging and dashboard
   */
  public TalonFXConfig(String name, int id, CANPort canbus) {
    super(name, id, canbus);
    motorClass = MotorControllerType.TalonFX;
  }
}