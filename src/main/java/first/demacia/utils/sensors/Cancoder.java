package first.demacia.utils.sensors;

import com.ctre.phoenix6.CANBus;
import com.ctre.phoenix6.configs.CANcoderConfiguration;
import com.ctre.phoenix6.hardware.CANcoder;
import com.ctre.phoenix6.signals.SensorDirectionValue;
import org.wpilib.units.measure.Angle;
import org.wpilib.units.measure.AngularVelocity;
import org.wpilib.framework.RobotBase;
import org.wpilib.system.Timer;
import first.demacia.utils.Data;
import first.demacia.utils.elastic.ElasticGenerator;
import first.demacia.utils.log.Log;
import first.demacia.utils.log.LogTable;

/**
 * CTRE CANcoder absolute magnetic encoder wrapper.
 * 
 * <p>
 * Provides access to CANcoder position, velocity, and acceleration with:
 * </p>
 * <ul>
 * <li>Offset calibration support</li>
 * <li>Automatic logging of telemetry</li>
 * <li>Fault monitoring</li>
 * </ul>
 * 
 * <p>
 * <b>Key Features:</b>
 * </p>
 * <ul>
 * <li>Absolute position (survives power cycles)</li>
 * <li>±0.5° accuracy typical</li>
 * <li>Up to 100Hz update rate</li>
 * </ul>
 * 
 * <p>
 * <b>Example Usage:</b>
 * </p>
 * 
 * <pre>
 * CancoderConfig config = new CancoderConfig(10, CANBus.CANivore, "SteerEncoder")
 *         .withOffset(0.245) // Calibrated offset
 *         .withInvert(false);
 * 
 * Cancoder encoder = new Cancoder(config);
 * 
 * // Read position
 * double angle = encoder.getCurrentAbsPosition(); // Radians
 * 
 * // Use in swerve module
 * steerMotor.setPosition(encoder.getCurrentAbsPosition() - offset);
 * </pre>
 */
public class Cancoder extends CANcoder implements AnalogSensorInterface {
    private CancoderConfig config;

    private Data<Angle> positionSignal;
    private Data<Angle> absPositionSignal;
    private Data<AngularVelocity> velocitySignal;

    private double lastVelocity;
    private double lastTimestamp;
    private double lastAcceleration;

    /**
     * Creates a CANcoder sensor.
     * 
     * @param config Configuration with CAN ID, bus, and calibration
     */
    public Cancoder(CancoderConfig config) {
        super(config.id, new CANBus(config.canbus));
        this.config = config;
        setName(config.name);
        configCancoder();
        setStatusSignals();
        Log.putData("sensors/" + getName(), this);
        if (RobotBase.isSimulation()) {
            Log.putData("sensors/" + getName(), logType(), table -> {
                table.number("Value", this::getCurrentAbsPosition, pos -> getSimState().setRawPosition(pos));
                table.number("Abs Position", this::getCurrentAbsPosition, pos -> getSimState().setRawPosition(pos));
                table.number("Position", this::getCurrentPosition, pos -> getSimState().setRawPosition(pos));
                table.number("Velocity", this::getCurrentVelocity, vel -> getSimState().setVelocity(vel));
            });
        }
        Log.log(getName() + " cancoder initialized");
        ElasticGenerator.getInstance().registerSensor(this);
    }

    private void configCancoder() {
        CANcoderConfiguration canConfig = new CANcoderConfiguration();
        canConfig.MagnetSensor.MagnetOffset = config.offset;
        canConfig.MagnetSensor.SensorDirection = config.isInverted ? SensorDirectionValue.Clockwise_Positive
                : SensorDirectionValue.CounterClockwise_Positive;
        getConfigurator().apply(canConfig);
    }

    private void setStatusSignals() {
        positionSignal = new Data<>(getPosition());
        absPositionSignal = new Data<>(getAbsolutePosition());
        velocitySignal = new Data<>(getVelocity());
    }

    /**
     * Checks for CANcoder faults and logs them.
     * 
     * <p>
     * Call periodically to catch:
     * </p>
     * <ul>
     * <li>Magnet not detected</li>
     * <li>CAN bus errors</li>
     * <li>Hardware failures</li>
     * </ul>
     */
    public void checkElectronics() {
        if (getFaultField().getValue() != 0) {
            Log.log(getName() + " have a fault: " + getFaultField().getValue());
        }
    }

    /**
     * Gets the sensor name.
     * 
     * @return Sensor name from configuration
     */
    public String getName() {
        return config.name;
    }

    /**
     * Gets current position.
     * 
     * @return Current relative position in Radians
     */
    public double get() {
        return getCurrentPosition();
    }

    /**
     * Gets the relative position since power-on.
     * 
     * @return Relative position in Radians
     */
    public double getCurrentPosition() {
        return positionSignal.getDouble() * 2 * Math.PI;
    }

    /**
     * Gets the absolute position (persists through power cycles).
     * 
     * <p>
     * Value is in Radians and includes configured offset.
     * This is exactly the value you can copy-paste into the offset config.
     * </p>
     * 
     * @return Absolute position in Radians
     */
    public double getCurrentAbsPosition() {
        return absPositionSignal.getDouble() * 2 * Math.PI;
    }

    /**
     * Gets the current velocity.
     * 
     * @return Velocity in Radians per second (RPS)
     */
    public double getCurrentVelocity() {
        return velocitySignal.getDouble() * 2 * Math.PI;
    }

    /**
     * Gets the current acceleration.
     * 
     * @return Acceleration in Radians per second² (RPS²)
     */
    public double getCurrentAcceleration() {
        double currentTimestamp = Timer.getTimestamp();
        double dt = currentTimestamp - lastTimestamp;
        
        if (dt < 0.001) {
            return lastAcceleration;
        }
        
        if (lastTimestamp != 0) {
            lastAcceleration = (getCurrentVelocity() - lastVelocity) / dt;
        }
        
        lastVelocity = getCurrentVelocity();
        lastTimestamp = currentTimestamp;
        
        return lastAcceleration;
    }
    
    @Override
    public String logType() {
        return "CANcoder";
    }

    @Override
    public boolean groupInFile() {
        return true;
    }

    @Override
    public void log(LogTable table) {
        double absolutePosition = getCurrentAbsPosition();
        table.put("is Connected", isConnected());
        table.put("Value", absolutePosition);
        table.put("Abs Position", absolutePosition);
        table.put("Raw Abs Position", absPositionSignal.getDouble());
        table.put("Position", getCurrentPosition());
        table.put("Velocity", getCurrentVelocity());
        table.put("Acceleration", getCurrentAcceleration());
    }
}