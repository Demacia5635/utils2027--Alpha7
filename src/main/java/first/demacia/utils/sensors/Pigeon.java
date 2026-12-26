package first.demacia.utils.sensors;

import com.ctre.phoenix6.hardware.Pigeon2;
import com.ctre.phoenix6.CANBus;
import com.ctre.phoenix6.configs.Pigeon2Configuration;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.units.measure.Angle;
import org.wpilib.units.measure.AngularVelocity;
import org.wpilib.units.measure.LinearAcceleration;
import org.wpilib.framework.RobotBase;
import org.wpilib.system.Timer;
import first.demacia.utils.Data;
import first.demacia.utils.elastic.ElasticGenerator;
import first.demacia.utils.log.Log;
import first.demacia.utils.log.LogTable;
/**
 * CTRE Pigeon2 IMU (Inertial Measurement Unit) wrapper.
 * 
 * <p>Provides access to 3-axis gyroscope and accelerometer data with:</p>
 * <ul>
 *   <li>Automatic unit conversion (degrees → radians)</li>
 *   <li>Yaw, pitch, roll measurements</li>
 *   <li>Angular velocities and accelerations</li>
 *   <li>Automatic logging</li>
 *   <li>Fault monitoring</li>
 * </ul>
 * 
 * <p><b>Coordinate System:</b></p>
 * <ul>
 *   <li><b>Yaw:</b> Rotation around vertical axis (heading)</li>
 *   <li><b>Pitch:</b> Forward/backward tilt</li>
 *   <li><b>Roll:</b> Left/right tilt</li>
 * </ul>
 * 
 * <p><b>Example Usage:</b></p>
 * <pre>
 * PigeonConfig config = new PigeonConfig(10, CANBus.CANivore, "MainGyro")
 *     .withYawOffset(0)
 *     .withInvert(false);
 * 
 * Pigeon gyro = new Pigeon(config);
 * 
 * // Get current heading
 * double heading = gyro.getCurrentYaw();  // Radians
 * 
 * // Use for field-relative drive
 * ChassisSpeeds speeds = ChassisSpeeds.fromFieldRelativeSpeeds(
 *     vx, vy, omega,
 *     new Rotation2d(gyro.getCurrentYaw())
 * );
 * </pre>
 */
public class Pigeon extends Pigeon2 implements SensorInterface{
    private PigeonConfig config;
    private Pigeon2Configuration pigeonConfig;

    private Data<Angle> yawSignal;
    private Data<Angle> pitchSignal;
    private Data<Angle> rollSignal;
    private Data<AngularVelocity> xVelocitySignal;
    private Data<AngularVelocity> yVelocitySignal;
    private Data<AngularVelocity> zVelocitySignal;
    private Data<LinearAcceleration> xAccelerationSignal;
    private Data<LinearAcceleration> yAccelerationSignal;
    private Data<LinearAcceleration> zAccelerationSignal;

    private double lastXVelocity;
    private double lastXTimestamp;
    private double lastXAcceleration;
    private double lastYVelocity;
    private double lastYTimestamp;
    private double lastYAcceleration;
    private double lastZVelocity;
    private double lastZTimestamp;
    private double lastZAcceleration;

    /**
     * Creates a Pigeon2 IMU.
     * 
     * @param config Configuration with CAN ID, bus, and calibration
     */
    public Pigeon(PigeonConfig config){
        super(config.id, new CANBus(config.canbus));
        this.config = config;
        setName(config.name);
        configPigeon();
        setStatusSignals();
        Log.putData("sensors/" + config.name, this);
        if (RobotBase.isSimulation()) {
            Log.putData("sensors/" + getName(), logType(), table -> {
                table.number("Value", this::getCurrentYaw, yaw -> setYaw(Math.toDegrees(yaw)));
                table.number("yaw", this::getCurrentYaw, yaw -> setYaw(Math.toDegrees(yaw)));
                table.number("yaw Degree", this::getCurrentYawDegree, yaw -> setYaw(yaw));
                table.number("pitch", this::getCurrentPitch, pitch -> getSimState().setPitch(Math.toDegrees(pitch)));
                table.number("roll", this::getCurrentRoll, roll -> getSimState().setRoll(Math.toDegrees(roll)));
                table.number("x velocity", this::getXVelocity, v -> getSimState().setAngularVelocityX(Math.toDegrees(v)));
                table.number("y velocity", this::getYVelocity, v -> getSimState().setAngularVelocityY(Math.toDegrees(v)));
                table.number("z velocity", this::getZVelocity, v -> getSimState().setAngularVelocityZ(Math.toDegrees(v)));
            });
        }
		Log.log(getName() + " pigeon initialized");
        ElasticGenerator.getInstance().registerSensor(this);
    }

    private void configPigeon() {
        pigeonConfig = new Pigeon2Configuration();
        pigeonConfig.MountPose.MountPosePitch = config.pitchOffset;
        pigeonConfig.MountPose.MountPoseRoll = config.rollOffset;
        pigeonConfig.MountPose.MountPoseYaw = config.yawOffset;
        pigeonConfig.GyroTrim.GyroScalarX = config.isInverted?-config.xScalar:config.xScalar;
        pigeonConfig.GyroTrim.GyroScalarY = config.isInverted?-config.yScalar:config.yScalar;
        pigeonConfig.GyroTrim.GyroScalarZ = config.isInverted?-config.zScalar:config.zScalar;
        pigeonConfig.Pigeon2Features.EnableCompass = config.compass;
        pigeonConfig.Pigeon2Features.DisableTemperatureCompensation = !config.temperatureCompensation;
        pigeonConfig.Pigeon2Features.DisableNoMotionCalibration = config.noMotionCalibration;
        getConfigurator().apply(pigeonConfig);
    }

    private void setStatusSignals(){
        yawSignal = new Data<> (getYaw());
        pitchSignal = new Data<> (getPitch());
        rollSignal = new Data<> (getRoll());
        xVelocitySignal = new Data<> (getAngularVelocityXWorld());
        yVelocitySignal = new Data<> (getAngularVelocityYWorld());
        zVelocitySignal = new Data<> (getAngularVelocityZWorld());
        xAccelerationSignal = new Data<> (getAccelerationX());
        yAccelerationSignal = new Data<> (getAccelerationY());
        zAccelerationSignal = new Data<> (getAccelerationZ());

        lastXVelocity = Math.toRadians(xVelocitySignal.getDouble());
        lastYVelocity = Math.toRadians(yVelocitySignal.getDouble());
        lastZVelocity = Math.toRadians(zVelocitySignal.getDouble());
    }

    /**
     * Checks for Pigeon2 faults and logs them.
     * 
     * <p>Detects:</p>
     * <ul>
     *   <li>Calibration errors</li>
     *   <li>CAN bus issues</li>
     *   <li>Hardware failures</li>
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
    public String getName(){
        return config.name;
    }

    /**
     * Gets the current yaw (heading) angle.
     * 
     * <p>Most commonly used for robot heading in swerve drive.
     * Returns angle in radians, can be positive or negative.</p>
     * 
     * @return Yaw angle in radians (unbounded)
     */
    public double getCurrentYaw() {
        return Math.toRadians(getCurrentYawDegree());
    }

    /**
     * Gets yaw normalized to 0-2π range.
     * 
     * @return Yaw angle in radians (0 to 2π)
     */
    public double getYawInZeroTo2Pi() {
        return (getCurrentYaw() % (2* Math.PI) + (2* Math.PI)) % (2* Math.PI);
    }

    
    public double getCurrentYawDegree() {
        return yawSignal.getDouble();
    }

    /**
     * Gets the current pitch angle (forward/back tilt).
     * 
     * @return Pitch angle in radians
     */
    public double getCurrentPitch() {
        return Math.toRadians(pitchSignal.getDouble());
    }

    /**
     * Gets pitch normalized to 0-2π range.
     * 
     * @return Pitch angle in radians (0 to 2π)
     */
    public double getPitchInZeroTo2Pi() {
        return (getCurrentPitch() % (2 * Math.PI) + (2 * Math.PI)) % (2 * Math.PI);
    }

    /**
     * Gets the current roll angle (left/right tilt).
     * 
     * @return Roll angle in radians
     */
    public double getCurrentRoll() {
        return Math.toRadians(rollSignal.getDouble());
    }

    /**
     * Gets roll normalized to 0-2π range.
     * 
     * @return Roll angle in radians (0 to 2π)
     */
    public double getRollInZeroTo2Pi() {
        return (getCurrentRoll() % (2 * Math.PI) + (2 * Math.PI)) % (2 * Math.PI);
    }

    /**
     * Gets X-axis angular velocity (pitch rate).
     * 
     * @return Angular velocity in radians per second
     */
    public double getXVelocity() {
        return Math.toRadians(xVelocitySignal.getDouble());
    }

    /**
     * Gets Y-axis angular velocity (roll rate).
     * 
     * @return Angular velocity in radians per second
     */
    public double getYVelocity() {
        return Math.toRadians(yVelocitySignal.getDouble());
    }

    /**
     * Gets Z-axis angular velocity (yaw rate).
     * 
     * @return Angular velocity in radians per second
     */
    public double getZVelocity() {
        return Math.toRadians(zVelocitySignal.getDouble());
    }

    /**
     * Gets X-axis linear acceleration.
     * 
     * @return Acceleration in m/s²
     */
    public double getXAcceleration() {
       return xAccelerationSignal.getDouble() * 9.81;
    }

    /**
     * Gets Y-axis linear acceleration.
     * 
     * @return Acceleration in m/s²
     */
    public double getYAcceleration() {
        return yAccelerationSignal.getDouble() * 9.81;
    }

    /**
     * Gets Z-axis linear acceleration (includes gravity).
     * 
     * @return Acceleration in m/s² (9.8 when stationary)
     */
    public double getZAcceleration() {
        return zAccelerationSignal.getDouble() * 9.81;
    }

    /**
     * Gets X-axis angular acceleration (calculated).
     * 
     * @return Angular acceleration in rad/s²
     */
    public double getXAngularAcceleration() {
        double currentTimestamp = Timer.getTimestamp();
        double dt = currentTimestamp - lastXTimestamp;
        
        if (dt < 0.001) {
            return lastXAcceleration;
        }
        
        if (lastXTimestamp != 0) {
            lastXAcceleration = (getXVelocity() - lastXVelocity) / dt;
        }
        
        lastXVelocity = getXVelocity();
        lastXTimestamp = currentTimestamp;
        
        return lastXAcceleration;
    }

    /**
     * Gets Y-axis angular acceleration (calculated).
     * 
     * @return Angular acceleration in rad/s²
     */
    public double getYAngularAcceleration() {
        double currentTimestamp = Timer.getTimestamp();
        double dt = currentTimestamp - lastYTimestamp;
        
        if (dt < 0.001) {
            return lastYAcceleration;
        }
        
        if (lastYTimestamp != 0) {
            lastYAcceleration = (getYVelocity() - lastYVelocity) / dt;
        }
        
        lastYVelocity = getYVelocity();
        lastYTimestamp = currentTimestamp;
        
        return lastYAcceleration;
    }

    /**
     * Gets Z-axis angular acceleration (calculated).
     * 
     * @return Angular acceleration in rad/s²
     */
    public double getZAngularAcceleration() {
        double currentTimestamp = Timer.getTimestamp();
        double dt = currentTimestamp - lastZTimestamp;
        
        if (dt < 0.001) {
            return lastZAcceleration;
        }
        
        if (lastZTimestamp != 0) {
            lastZAcceleration = (getZVelocity() - lastZVelocity) / dt;
        }
        
        lastZVelocity = getZVelocity();
        lastZTimestamp = currentTimestamp;
        
        return lastZAcceleration;
    }

    public Rotation2d getGyroAngle() {
        return new Rotation2d(getCurrentYaw());
    }

    @Override
    public String logType() {
        return "Gyro";
    }

    @Override
    public boolean groupInFile() {
        return true;
    }

    @Override
    public void log(LogTable table) {
        double yaw = getCurrentYaw();
        table.put("is Connected", isConnected());
        table.put("Value", yaw);
        table.put("yaw", yaw);
        table.put("yaw Degree", getCurrentYawDegree());
        table.put("pitch", getCurrentPitch());
        table.put("pitch Degree", pitchSignal.getDouble());
        table.put("roll", getCurrentRoll());
        table.put("roll Degree", rollSignal.getDouble());
        table.put("x velocity", getXVelocity());
        table.put("y velocity", getYVelocity());
        table.put("z velocity", getZVelocity());
        table.put("x acceleration", getXAcceleration());
        table.put("y acceleration", getYAcceleration());
        table.put("z acceleration", getZAcceleration());
        table.put("x angular acceleration", getXAngularAcceleration());
        table.put("y angular acceleration", getYAngularAcceleration());
        table.put("z angular acceleration", getZAngularAcceleration());
    }
}