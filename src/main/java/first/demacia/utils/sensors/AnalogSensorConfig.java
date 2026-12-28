package first.demacia.utils.sensors;

import org.wpilib.hardware.bus.CANPort;

/**
 * Base configuration for analog sensors.
 * 
 * <p>Extends BaseSensorConfig with analog-specific settings like offset calibration.</p>
 * 
 * @param <T> The concrete config type (for method chaining)
 */
public abstract class AnalogSensorConfig<T extends AnalogSensorConfig<T>> extends BaseSensorConfig<T> {
    public double offset = 0;

    /**
     * Constructor for analog port sensors.
     * 
     * @param name Descriptive name for logging
     * @param channel Smart I/O channel on SystemCore (0-5)
     */
    public AnalogSensorConfig(String name, int channel) {
        super(name, channel);
    }

    /**
     * Constructor for CAN-based analog sensors.
     * 
     * @param name Descriptive name for logging
     * @param id CAN device ID
     * @param canbus CAN port the device is connected to
     */
    public AnalogSensorConfig(String name, int id, CANPort canbus) {
        super(name, id, canbus);
    }

    /**
     * Sets sensor zero offset.
     * 
     * <p>The concrete sensor applies this value. For example, AnalogEncoder
     * subtracts it in radians after scaling the input.</p>
     * 
     * @param offset Offset value in sensor's native units
     * @return this config for method chaining
     */
    @SuppressWarnings("unchecked")
    public T withOffset(double offset) {
        this.offset = offset;
        return (T) this;
    }
}
