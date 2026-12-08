package first.demacia.utils.mechanisms;

import java.util.HashMap;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import org.wpilib.math.util.MathUtil;
import org.wpilib.command2.InstantCommand;
import org.wpilib.command2.SubsystemBase;
import first.demacia.utils.elastic.ElasticGenerator;
import first.demacia.utils.log.Log;
import first.demacia.utils.log.LogTable;
import first.demacia.utils.log.Loggable;
import first.demacia.utils.motors.MotorInterface;
import first.demacia.utils.sensors.SensorInterface;

/**
 * A base class for robot mechanisms (subsystems) that manage a collection of motors and sensors.
 * <p>
 * This class provides common functionality for:
 * <ul>
 * <li>Storing motors and sensors by name for easy retrieval via a single MotorNode map.</li>
 * <li>Controlling motors efficiently with specific position/power conditions.</li>
 * <li>Automatically creating SmartDashboard buttons for switching Neutral Modes.</li>
 * <li>Performing electronics checks on hardware.</li>
 * </ul>
 * </p>
 */
public class BaseMechanism extends SubsystemBase implements Loggable{
    /**
     * Internal class to hold motor instance, limits, current wanted value, and calibration state.
     */
    protected class MotorNode {
        public MotorInterface motor;
        public final int index;
        public double minLimit = Double.NEGATIVE_INFINITY;
        public double maxLimit = Double.POSITIVE_INFINITY;
        
        public boolean hasCalibrated = true;
        public Runnable autoCalibration = () -> {};

        public MotorNode(MotorInterface motor) {
            this.motor = motor;
            index = motors.size();
        }
    }

    /** Subclasses override this to create their own node type. */
    protected MotorNode createNode(MotorInterface motor) {
        return new MotorNode(motor);
    }

    /** The name of the mechanism (used for logging and dashboard) */
    protected String name;
    
    /** Map of MotorNodes belonging to this mechanism, keyed by their name */
    protected HashMap<String, MotorNode> motors;
    
    /** Map of sensors belonging to this mechanism, keyed by their name */
    protected HashMap<String, SensorInterface> sensors;

    protected String[] motorNames;
    protected String[] sensorNames;

    protected int motorsAmount;
    protected int sensorsAmount;

    /**
     * Constructs a new BaseMechanism.
     * Initializes the motor and sensor maps and creates debug buttons on the Dashboard.
     * * @param name The name of the subsystem
     * @param motors Array of motors to register
     * @param sensors Array of sensors to register
     */
    public BaseMechanism(String name, MotorInterface[] motors, SensorInterface[] sensors) {
        this.name = name;
        setName(name);
        motorsAmount =  motors == null ? 0 : motors.length;
        sensorsAmount = sensors == null ? 0 : sensors.length;
        
        // Initialize motors
        motorNames = new String[motorsAmount];
        this.motors = new HashMap<>();
        
        for (int i = 0; i < motorsAmount; i++){
            motorNames[i] = motors[i].getName();
            this.motors.put(motors[i].getName(), createNode(motors[i]));
        }

        // Initialize sensors map
        sensorNames = new String[sensorsAmount];
        this.sensors = new HashMap<>();
        for (int i = 0; i < sensorsAmount; i++){
            sensorNames[i] = sensors[i].getName();
            this.sensors.put(sensors[i].getName(), sensors[i]);
        }

        // Create individual Brake/Coast buttons for each motor
        for (String motorName : motorNames) {
            Log.putData(getName() + "/" + motorName + "/set brake " + motorName, 
                new InstantCommand(() -> setNeutralMode(motorName, true)).ignoringDisable(true));
            Log.putData(getName() + "/" + motorName + "/set coast " + motorName, 
                new InstantCommand(() -> setNeutralMode(motorName, false)).ignoringDisable(true));
        }
        
        Log.putData(name, this);
        ElasticGenerator.getInstance().registerMechanism(this);
    }
    
    protected MotorNode getNode(String motorName) {
        MotorNode node = motors.get(motorName);
        if (node == null) {
            Log.log("Invalid motor: " + motorName);
        }
        return node;
    }

    /**
     * Creates a dashboard command to control a specific motor dynamically with a DoubleSupplier.
     * * @param motorName The name of the motor
     * @param powerSupplier The supplier for the power value
     */
    public void withPowerCommand(String motorName, DoubleSupplier powerSupplier) {
        ElasticGenerator.getInstance().registerPowerCommand(this, getNode(motorName).motor);

        Log.putData(getName() + "/" + motorName + "/set power command " + motorName, 
            new PowerCommand(this, motorName, powerSupplier));
    }

    /**
     * Gets the name of the mechanism.
     * * @return The name string
     */
    public String getName(){
        return name;
    }
    
    /**
     * Marks a specific motor as requiring calibration.
     * * @param motorName The name of the motor
     */
    public void withCalibration(String motorName){
        MotorNode node = getNode(motorName);
        if (node != null) {
            node.hasCalibrated = false;
        }
    }

    /**
     * Marks a specific motor as requiring calibration by index.
     * * @param motorIndex The index of the motor
     */
    public void withCalibration(int motorIndex){
        withCalibration(isValidMotor(motorIndex) ? motorNames[motorIndex] : "");
    }

    /**
     * Checks if the motors are calibrated and ready for position control.
     * @return true if calibrated, false otherwise
     */
    public boolean getIsCalibrationAll(){
        for (MotorNode node : motors.values()){
            if (node == null || !node.hasCalibrated){
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if a specific motor is calibrated and ready for position control.
     * * @param motorName The name of the motor
     * @return true if calibrated, false otherwise
     */
    public boolean getIsCalibration(String motorName){
        MotorNode node = getNode(motorName);
        return node != null && node.hasCalibrated;
    }

    /**
     * Checks if a specific motor is calibrated and ready for position control by index.
     * * @param motorIndex The index of the motor
     * @return true if calibrated, false otherwise
     */
    public boolean getIsCalibration(int motorIndex){
        return getIsCalibration(isValidMotor(motorIndex) ? motorNames[motorIndex] : "");
    }

    /**
     * Sets the calibration status for a specific motor.
     * * @param motorName The name of the motor
     * @param hasCalibrated true if calibrated, false otherwise
     */
    public void setCalibration(String motorName, boolean hasCalibrated){
        MotorNode node = getNode(motorName);
        if (node != null) {
            node.hasCalibrated = hasCalibrated;
        }
    }

    /**
     * Sets the calibration status for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param hasCalibrated true if calibrated, false otherwise
     */
    public void setCalibration(int motorIndex, boolean hasCalibrated){
        setCalibration(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", hasCalibrated);
    }

    /**
     * Sets both minimum and maximum limits for a specific motor.
     * * @param motorName The name of the motor
     * @param min The minimum allowed position
     * @param max The maximum allowed position
     */
    public void addLimit(String motorName, double min,  double max) {
        if (min > max) {
            Log.log("min is greater than max in " + getName());
            return;
        }

        MotorNode node = getNode(motorName);
        if (node != null) {
            node.minLimit = min;
            node.maxLimit = max;
        } else {
            Log.log("Invalid motor: " + motorName);
        }
    }

    /**
     * Sets both minimum and maximum limits for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param min The minimum allowed position
     * @param max The maximum allowed position
     */
    public void addLimit(int motorIndex, double min,  double max) {
        addLimit(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", min,  max);
    }

    /**
     * Sets the maximum position limit for a specific motor.
     * * @param motorName The name of the motor
     * @param max The maximum allowed position
     */
    public void addLimitMax(String motorName, double max) {
        MotorNode node = getNode(motorName);
        if (node != null) {
            if (max >= node.minLimit) {
                node.maxLimit = max;
            }
        } else {
            Log.log("Invalid motor: " + motorName);
        }
    }

    /**
     * Sets the maximum position limit for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param max The maximum allowed position
     */
    public void addLimitMax(int motorIndex, double max) {
        addLimitMax(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", max);
    }

    /**
     * Sets the minimum position limit for a specific motor.
     * * @param motorName The name of the motor
     * @param min The minimum allowed position
     */
    public void addLimitMin(String motorName, double min) {
        MotorNode node = getNode(motorName);
        if (node != null) {
            if (min <= node.maxLimit) {
                node.minLimit = min;
            }
        } else {
            Log.log("Invalid motor: " + motorName);
        }
    }

    /**
     * Sets the minimum position limit for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param min The minimum allowed position
     */
    public void addLimitMin(int motorIndex, double min) {
        addLimitMin(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", min);
    }

    /**
     * Registers an auto-calibration routine for a specific motor.
     * * @param motorName The name of the motor
     * @param atLimit A supplier that returns true when the mechanism hits its calibration limit
     * @param resetPos The position to set the encoder to once calibrated
     */
    public void withAutoCalibration(String motorName, BooleanSupplier atLimit, double resetPos) {
        MotorNode node = getNode(motorName);
        if (node == null) {
            Log.log("Invalid motor for auto calibration: " + motorName);
            return;
        }
        
        node.autoCalibration = () -> {
            if (!node.hasCalibrated && atLimit.getAsBoolean()){
                node.motor.setEncoderPosition(resetPos);
                node.hasCalibrated = true;
                Log.log(motorName + " has auto calibrated");
            }
        };
        node.hasCalibrated = false;
        
        ElasticGenerator.getInstance().registerAutoCalibration(this, getNode(motorName).motor);
    
        Log.putData(getName() + "/" + motorName + "/" + motorName + " manual reset", new InstantCommand(() -> {
            node.motor.setEncoderPosition(resetPos);
            node.hasCalibrated = true;
            Log.log(node.hasCalibrated);
        }).ignoringDisable(true));
    }

    /**
     * Stops all motors in this mechanism and resets their wanted values.
     */
    public void stop(){
        if (motors == null) return;
        for (MotorNode node : motors.values()){
            node.motor.stop();
        }
    }

    /**
     * Stops a specific motor by name and resets its wanted value.
     * * @param motorName The name of the motor to stop
     */
    public void stop(String motorName){
        MotorNode node = getNode(motorName);
        if (node != null) {
            node.motor.stop();
        } else {
            Log.log("Invalid motor: " + motorName);
        }
    }

    /**
     * Stops a specific motor by index and resets its wanted value.
     * * @param motorIndex The index of the motor to stop
     */
    public void stop(int motorIndex){
        stop(isValidMotor(motorIndex) ? motorNames[motorIndex] : "");
    }

    /**
     * Sets the duty cycle (power) for all motors.
     * * @param power The power to set [-1.0, 1.0]
     */
    public void setPowerAll(double power) {
        if (motors == null) return;
        for (MotorNode node : motors.values()){
            setPower(node.motor.getName(), power);
        }
    }

    /**
     * Sets the duty cycle (power) for a specific motor.
     * * @param motorName The name of the motor
     * @param power The power to set [-1.0, 1.0]
     */
    public void setPower(String motorName, double power){
        MotorNode node = getNode(motorName);
        if (node != null) {
            if (getIsCalibration(motorName)) {
                if (node.motor.getCurrentPosition() >= node.maxLimit) {
                    node.motor.setDuty(Math.min(power, 0));
                    return;
                } else if (node.motor.getCurrentPosition() <= node.minLimit) {
                    node.motor.setDuty(Math.max(power, 0));
                    return;
                }
            }
            node.motor.setDuty(power);
        }
    }

    /**
     * Sets the duty cycle (power) for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param power The power to set [-1.0, 1.0]
     */
    public void setPower(int motorIndex, double power){
        setPower(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", power);
    }

    /**
     * Sets the voltage for a specific motor.
     * * @param motorName The name of the motor
     * @param voltage The voltage to set
     */
    public void setVoltage(String motorName, double voltage){
        MotorNode node = getNode(motorName);
        if (node != null) {
            if (getIsCalibration(motorName)) {
                if (node.motor.getCurrentPosition() >= node.maxLimit) {
                    node.motor.setVoltage(Math.min(voltage, 0));
                    return;
                } else if (node.motor.getCurrentPosition() <= node.minLimit) {
                    node.motor.setVoltage(Math.max(voltage, 0));
                    return;
                }
            }
            node.motor.setVoltage(voltage);
        }
    }

    /**
     * Sets the voltage for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param voltage The voltage to set
     */
    public void setVoltage(int motorIndex, double voltage){
        setVoltage(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", voltage);
    }

    /**
     * Sets the velocity for a specific motor.
     * * @param motorName The name of the motor
     * @param velocity The velocity to set
     */
    public void setVelocity(String motorName, double velocity){
        MotorNode node = getNode(motorName);
        if (node != null) {
            if (getIsCalibration(motorName)) {
                if (node.motor.getCurrentPosition() >= node.maxLimit) {
                    node.motor.setVelocity(Math.min(velocity, 0));
                    return;
                } else if (node.motor.getCurrentPosition() <= node.minLimit) {
                    node.motor.setVelocity(Math.max(velocity, 0));
                    return;
                }
            }
            node.motor.setVelocity(velocity);
        }
    }

    /**
     * Sets the velocity for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param velocity The velocity to set
     */
    public void setVelocity(int motorIndex, double velocity){
        setVelocity(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", velocity);
    }

    /**
     * Sets the position using PositionVoltage for a specific motor.
     * Calibration is required before this command is executed.
     * * @param motorName The name of the motor
     * @param position The position to set
     */
    public void setPositionVoltage(String motorName, double position){
        MotorNode node = getNode(motorName);
        if (node != null && !node.hasCalibrated) {
            node.motor.stop();
        } else if (node != null) {
            node.motor.setPositionVoltage(clampInLimits(node, position));
        }
    }

    /**
     * Sets the position using PositionVoltage for a specific motor by index.
     * Calibration is required before this command is executed.
     * * @param motorIndex The index of the motor
     * @param position The position to set
     */
    public void setPositionVoltage(int motorIndex, double position){
        setPositionVoltage(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", position);
    }

    /**
     * Sets the motion (Magic Motion / Smart Motion) target for a specific motor.
     * Calibration is required before this command is executed.
     * * @param motorName The name of the motor
     * @param position The position to set
     */
    public void setMotion(String motorName, double position){
        MotorNode node = getNode(motorName);
        if (node != null && !node.hasCalibrated) {
            node.motor.stop();
        } else if (node != null) {
            node.motor.setMotion(clampInLimits(node, position));
        }
    }

    /**
     * Sets the motion target for a specific motor by index.
     * Calibration is required before this command is executed.
     * * @param motorIndex The index of the motor
     * @param position The position to set
     */
    public void setMotion(int motorIndex, double position){
        setMotion(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", position);
    }

    /**
     * Sets the angle for a specific motor using continuous wrap logic if configured.
     * Calibration is required before this command is executed.
     * * @param motorName The name of the motor
     * @param angle The angle to set
     */
    public void setAngle(String motorName, double angle){
        MotorNode node = getNode(motorName);
        if (node != null && !node.hasCalibrated) {
            node.motor.stop();
        } else if (node != null) {
            double targetAngle = clampAngleInLimits(node, angle);
            if (Double.isInfinite(node.minLimit) && Double.isInfinite(node.maxLimit)) {
                node.motor.setAngle(targetAngle);
            } else {
                node.motor.setMotion(targetAngle);
            }

        }
    }

    /**
     * Sets the angle for a specific motor by index.
     * Calibration is required before this command is executed.
     * * @param motorIndex The index of the motor
     * @param angle The angle to set
     */
    public void setAngle(int motorIndex, double angle){
        setAngle(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", angle);
    }

    /**
     * Clamps a linear position value within the min and max limits of the motor node.
     * * @param node The MotorNode containing the limits
     * @param position The requested position
     * @return The clamped position
     */
    private double clampInLimits(MotorNode node, double position) {
        return Math.clamp(position, node.minLimit, node.maxLimit);
    }

    /**
     * Clamps a rotational angle within limits, applying continuous input modulus if necessary.
     * * @param node The MotorNode containing the limits
     * @param angle The requested angle
     * @return The clamped and/or wrapped angle
     */
    private double clampAngleInLimits(MotorNode node, double angle) {
        double min = node.minLimit;
        double max = node.maxLimit;
        double range = max - min;

        if (Double.isInfinite(min) || Double.isInfinite(max)) {
            return Math.min(max, Math.max(min, angle));
        }
    
        return Math.clamp(
            MathUtil.inputModulus(
                angle,
                min - (2*Math.PI - range) / 2.0,
                max + (2*Math.PI - range) / 2.0),
            min,
            max);
    }
    
    /**
     * Checks if a specific motor has reached its target value within a specified tolerance.
     * * @param motorName The name of the motor
     * @param allowedError The allowable tolerance
     * @return true if the motor is within tolerance, false otherwise
     */
    public boolean isReady(String motorName, double allowedError){
        MotorNode node = getNode(motorName);
        if (node == null){
            Log.log("Invalid motor: " + motorName);
            return false;
        }
        
        MotorInterface motor = node.motor;

        return motor.isReady(allowedError) || !node.hasCalibrated;
    }

    /**
     * Checks if a specific motor has reached its target value within a specified tolerance by index.
     * * @param motorIndex The index of the motor
     * @param allowedError The allowable tolerance
     * @return true if the motor is within tolerance, false otherwise
     */
    public boolean isReady(int motorIndex ,double allowedError){
        return isReady(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", allowedError);
    }

    /**
     * Sets the neutral mode (Brake or Coast) for all motors.
     * * @param isBrake true for Brake mode, false for Coast mode
     */
    public void setNeutralMode(boolean isBrake) {
        if (motors == null) return;
        for (MotorNode node : motors.values()) {
            if (node.motor != null) node.motor.setNeutralMode(isBrake);
        }
    }

    /**
     * Sets the neutral mode (Brake or Coast) for a specific motor.
     * * @param motorName The name of the motor
     * @param isBrake true for Brake mode, false for Coast mode
     */
    public void setNeutralMode(String motorName, boolean isBrake){
        MotorNode node = getNode(motorName);
        if (node != null) {
            node.motor.setNeutralMode(isBrake);
        }
    }

    /**
     * Sets the neutral mode (Brake or Coast) for a specific motor by index.
     * * @param motorIndex The index of the motor
     * @param isBrake true for Brake mode, false for Coast mode
     */
    public void setNeutralMode(int motorIndex, boolean isBrake){
        setNeutralMode(isValidMotor(motorIndex) ? motorNames[motorIndex] : "", isBrake);
    }

    /**
     * Triggers the electronics check for all motors and sensors.
     */
    public void checkElectronics() {
        checkElectronicsMotors();
        checkElectronicsSensors();
    }

    /**
     * Triggers the electronics check for all motors and sensors.
     */
    public void checkElectronicsMotors() {
        if (motors == null) return;
        for (MotorNode node : motors.values()) {
            if (node.motor != null) node.motor.checkElectronics();
        }
    }

    /**
     * Triggers the electronics check for all motors and sensors.
     */
    public void checkElectronicsSensors() {
        if (sensors == null) return;
        for (SensorInterface sensor : sensors.values()) {
            if (sensor != null) sensor.checkElectronics();
        }
    }

    /**
     * Checks electronics for a specific motor.
     * * @param motorName The name of the motor
     */
    public void checkElectronicsMotor(String motorName){
        MotorNode node = getNode(motorName);
        if (node != null) {
            node.motor.checkElectronics();
        } else {
            Log.log("Invalid motor: " + motorName);
        }
    }

    /**
     * Checks electronics for a specific motor by index.
     * * @param motorIndex The index of the motor
     */
    public void checkElectronicsMotor(int motorIndex){
        checkElectronicsMotor(isValidMotor(motorIndex) ? motorNames[motorIndex] : "");
    }

    /**
     * Checks electronics for a specific sensor.
     * * @param sensorName The name of the sensor
     */
    public void checkElectronicsSensor(String sensorName){
        SensorInterface sensor = sensors.get(sensorName);
        if (sensor != null){
            sensor.checkElectronics();
        } else {
            // Log.alert("Invalid sensor: " + sensorName + "in " + getName());
        }
    }

    /**
     * Checks electronics for a specific sensor by index.
     * * @param sensorIndex The index of the sensor
     */
    public void checkElectronicsSensor(int sensorIndex){
        checkElectronicsSensor(isValidSensor(sensorIndex) ? sensorNames[sensorIndex] : "");
    }

    /**
     * Retrieves a motor object by its name.
     * * @param motorName The name of the motor
     * @return The MotorInterface object, or null if not found
     */
    public MotorInterface getMotor(String motorName) {
        MotorNode node = getNode(motorName);
        if (node == null){
            // Log.alert("Invalid motor: " + motorName + "in " + getName());
            return null;
        }
        return node.motor;
    }

    /**
     * Retrieves a motor object by its index.
     * * @param motorIndex The index of the motor
     * @return The MotorInterface object, or null if not found
     */
    public MotorInterface getMotor(int motorIndex) {
        return getMotor(isValidMotor(motorIndex) ? motorNames[motorIndex] : "");
    }

    /**
     * Retrieves an array of all registered motors.
     * * @return An array of MotorInterface objects
     */
    public MotorInterface[] getMotors() {
        MotorInterface[] motorArray = new MotorInterface[motorsAmount];
        for (int i = 0; i < motorsAmount; i++){
            motorArray[i] = getNode(motorNames[i]).motor;
        }
        return motorArray;
    }

    /**
     * Retrieves a sensor object by its name.
     * * @param sensorName The name of the sensor
     * @return The SensorInterface object, or null if not found
     */
    public SensorInterface getSensor(String sensorName) {
        SensorInterface sensor = sensors.get(sensorName);
        if (sensor == null){
            // Log.alert("Invalid sensor: " + sensorName + " in " + getName());
            return null;
        }
        return sensor;
    }

    /**
     * Retrieves a sensor object by its index.
     * * @param sensorIndex The index of the sensor
     * @return The SensorInterface object, or null if not found
     */
    public SensorInterface getSensor(int sensorIndex) {
        return getSensor(isValidSensor(sensorIndex) ? sensorNames[sensorIndex] : "");
    }
    
    /**
     * Retrieves an array of all registered sensors.
     * * @return An array of SensorInterface objects
     */
    public SensorInterface[] getSensors() {
        SensorInterface[] sensorArray = new SensorInterface[sensorsAmount];
        for (int i = 0; i < sensorsAmount; i++){
            sensorArray[i] = sensors.get(sensorNames[i]);
        }
        return sensorArray;
    }

    /**
     * Checks if a motor name exists in the map.
     * * @param motorName The name to check
     * @return true if valid, false otherwise
     */
    protected boolean isValidMotor(String motorName) {
        return motors.containsKey(motorName);
    }

    /**
     * Checks if a motor index exists.
     * * @param motorIndex The index to check
     * @return true if valid, false otherwise
     */
    protected boolean isValidMotor(int motorIndex) {
        if (motorIndex < 0 || motorIndex >= motorsAmount) {
            return false;
        }
        return isValidMotor(motorNames[motorIndex]);
    }

    /**
     * Checks if a sensor name exists in the map.
     * * @param sensorName The name to check
     * @return true if valid, false otherwise
     */
    protected boolean isValidSensor(String sensorName) {
        return sensors.containsKey(sensorName);
    }

    /**
     * Checks if a sensor index exists in the map.
     * * @param sensorIndex The index to check
     * @return true if valid, false otherwise
     */
    protected boolean isValidSensor(int sensorIndex) {
        if (sensorIndex < 0 || sensorIndex >= sensorsAmount) {
            return false;
        }
        return isValidSensor(sensorNames[sensorIndex]);
    }

    @Override
    public void periodic() {
        for (MotorNode node : motors.values()) {
            node.autoCalibration.run();
        }

        for (int i = 0; i < motorsAmount; i++){
        Log.putData(getName() + "/" + motorNames[i] + "/" + motorNames[i] + " has Calibrated", getIsCalibration(i));
        Log.putData(getName() + "/" + motorNames[i] + "/" + motorNames[i] + " wanted value", getNode(motorNames[i]).motor.getWantedValue());
        Log.putData(getName() + "/" + motorNames[i] + "/" + motorNames[i] + " current Value", getNode(motorNames[i]).motor.getCurrentValue());
        }
    }
    @Override
    public String logType() {
        return "Subsystem";
    }
    @Override
    public void log(LogTable Table){

    }
}