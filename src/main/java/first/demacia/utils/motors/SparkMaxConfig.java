package first.demacia.utils.motors;

/**
 * * Configuration class specifically for REV Spark Max motors.
 * Extends the base configuration to support Spark-specific parameters.
 */
public class SparkMaxConfig extends BaseMotorConfig<SparkMaxConfig> {

    // SparkMotorType motorType = SparkMotorType.SparkMax;

    /**
     * * Creates a new Spark Max Configuration.
     * 
     * @param id   The CAN bus ID of the motor
     * @param name The name of the motor for logging and dashboard
     */
    public SparkMaxConfig(String name, int id) {
        super(name, id);
        motorClass = MotorControllerType.SparkMax;
    }
}