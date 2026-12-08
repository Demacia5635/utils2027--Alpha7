package first.demacia.utils.motors;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.wpilib.math.util.MathUtil;
import org.wpilib.system.Timer;
import org.wpilib.command2.Command;
import org.wpilib.command2.CommandScheduler;
import org.wpilib.command2.InstantCommand;
import org.wpilib.command2.RunCommand;
import first.demacia.sysid.Sysid;
import first.demacia.utils.Data;
import first.demacia.utils.RobotCommon;
import first.demacia.utils.elastic.ElasticGenerator;
import first.demacia.utils.log.Log;
import first.demacia.utils.log.Log.LogLevel;

public abstract class BaseMotor implements MotorInterface {
  protected BaseMotorConfig<?> config;
  private String name;

  protected int slot = 0;

  protected Data<?> positionSignal;
  protected Data<?> velocitySignal;
  protected Data<?> accelerationSignal;
  protected Data<?> voltageSignal;
  protected Data<?> currentSignal;
  protected Data<?> closedLoopSPSignal;
  protected Data<?> closedLoopErrorSignal;

  private double wantedValue;
  private double testValue;

  private ControlMode controlMode = ControlMode.DISABLE;

  private ControlMode valueControlMode = ControlMode.DUTYCYCLE;
  private SendableChooser<ControlMode> valueControlModeChooser = new SendableChooser<>();

  private boolean[] kFlags = { true, true, true, false, false, false };

  private Supplier<Double> displayPositionOverride = null;
  private Supplier<Double> displayVelocityOverride = null;

  // DetectStallInMotor
  private static final List<BaseMotor> stallMonitoredMotors = new ArrayList<>();
  private static boolean stallDetectionScheduled = false;

  private boolean isStuck;
  private Timer stallConfirmTimer;
  private Timer stuckDurationTimer;

  private double allowedError = 0;
  
  protected double lastSimVelocity = 0;
  protected static final double MAX_SIM_VEL = 50;

  /**
   * Creates a new TalonFX motor wrapper.
   * 
   * @param config The configuration object for this motor
   */
  public BaseMotor(BaseMotorConfig<?> config) {
    this.config = config;
    name = config.name;
    setName(name);
    if (config.id <= 0) {
      Log.alert("the " + name + " id is 0 or less").withDescription(name);
    }
    createMotor();
    configMotor();
    setSignals();
    addLog();
    configureStallDetection();

    SmartDashboard.putData("motors/" + name, this);
    Log.log(name + " motor initialized");
    ElasticGenerator.getInstance().registerMotor(this);
    Sysid.registerMotor(this);
  }

  public BaseMotorConfig<?> getConfig() {
    return config;
  }

  // /**
  // * Applies the initial configuration to the motor.
  // * Sets limits, ramps, PIDFF, and Motion Magic parameters.
  // */
  private void configMotor() {
    createMotorConfig();
    configMaxCurrent(config.maxCurrent);
    configRampUpTime(config.rampUpTime);
    configIsInverted(config.inverted);
    configNeutralMode(config.brake);
    configMaxVolt(config.maxVolt);
    configMinVolt(config.minVolt);
    configMotorRatio(config.motorRatio);
    configPidFf(config.pidFfParams);
    configMotionMagic(config.maxVelocity, config.maxAcceleration, config.maxJerk);

    applyConfigs();
  }

  public boolean isRio() {
    return config.canbus.equals(Canbus.Rio);
  }

  @Override
  public void setName(String name) {
    MotorInterface.super.setName(name);
    this.name = name;
  }

  @Override
  public String getName() {
    return name;
  }

  @SuppressWarnings({ "unchecked" })
  private void addLog() {
    Log.putData(name + ": Position, Velocity, Acceleration, Voltage, Current, CloseLoopError, CloseLoopSP",
        new Data[] {
            positionSignal,
            velocitySignal,
            accelerationSignal,
            voltageSignal,
            currentSignal, 
            closedLoopErrorSignal,
            closedLoopSPSignal },
        LogLevel.LOG_ONLY, "motors", false);

    Log.putData("motors/" + name + "/wanted value", this::getWantedValue);
    Log.putData("motors/" + name + "/current value", this::getCurrentValue);
    Log.putData("motors/" + name + "/is Connected", this::isConnected);

    SmartDashboard.putData("motors/" + getName() + "/test value command",
        new RunCommand(() -> applyControlModeValue(valueControlMode, testValue))
            .finallyDo(interrupted -> stop()));

    valueControlModeChooser.setDefaultOption(ControlMode.DUTYCYCLE.name(), ControlMode.DUTYCYCLE);
    for (ControlMode mode : ControlMode.class.getEnumConstants()) {
      if (mode == ControlMode.DISABLE)
        continue;
      valueControlModeChooser.addOption(mode.name(), mode);
    }
    valueControlModeChooser.onChange(mode -> this.valueControlMode = mode);
    SmartDashboard.putData("motors/" + getName() + "/Value Control Mode Chooser", valueControlModeChooser);
    
    if (config.highCurrentThreshold > 0) {
      SmartDashboard.putData("motors/" + getName() + "/releaseStuck", new InstantCommand(() -> releaseStuck()).ignoringDisable(true));
    }

    configPidFf(0);
    configPidFf(1);
    configPidFf(2);
    configPidFf(3);
    configMotionMagic();
  }

  private void configureStallDetection() {
    if (config.highCurrentThreshold > 0) {
      if (!stallDetectionScheduled) {
        stallDetectionScheduled = true;
        new RunCommand(BaseMotor::updateAllStuckStates).ignoringDisable(true).schedule();
      }

      stallMonitoredMotors.add(this);
      isStuck = false;
      stallConfirmTimer = new Timer();
      stuckDurationTimer = new Timer();
    }
  }

  private static void updateAllStuckStates() {
    for (BaseMotor motor : stallMonitoredMotors) {
      motor.updateIsStuck();
      if (motor.isStuck()) {
        motor.stop();
      }
    }
  }

  private void updateIsStuck() {
    boolean isStuckNow = Math.abs(getCurrentCurrent()) >= config.highCurrentThreshold && 
      Math.abs(getCurrentVelocity()) <= config.lowVelocityThreshold;

    if (isStuckNow && !isStuck && !stallConfirmTimer.isRunning() && !stuckDurationTimer.isRunning()){
      stallConfirmTimer.reset();    
      stallConfirmTimer.start();
    }

    if (stallConfirmTimer.isRunning() && !isStuckNow && !isStuck) {
      stallConfirmTimer.stop();
      stallConfirmTimer.reset();
    }

    if (stallConfirmTimer.isRunning() && !isStuck && stallConfirmTimer.hasElapsed(config.stallConfirmSeconds) && !stuckDurationTimer.isRunning()) {
        stallConfirmTimer.stop();
        stallConfirmTimer.reset();
        stuckDurationTimer.reset();
        stuckDurationTimer.start();
        isStuck = true;
        Log.log("the motor " + getName() + " is stuck");
        // Log.alert("the motor " + getName() + " is stuck")
        // .withDescription("you can use releaseStuck in elastic to release it, if it is not stuck think about changing the DetectStall Config");
    }

    if (isStuck && stuckDurationTimer.hasElapsed(config.stuckDurationSeconds)) {
        stuckDurationTimer.stop();
        stuckDurationTimer.reset();
        isStuck = false;
    }
  }

  public void releaseStuck() {
    if (config.highCurrentThreshold > 0) {
      isStuck = false;
      stallConfirmTimer.stop();
      stallConfirmTimer.reset();
      stuckDurationTimer.stop();
      stuckDurationTimer.reset();
    }
  }

  @Override
  public void setSlot(int slot) {
    if (slot < 0 || slot > 3) {
      Log.log("Slot must be between 0 and 3", AlertType.kError);
      return;
    }
    this.slot = slot;
    changeMotorSlot(slot);
  }

  @Override
  public int getSlot() {
    return slot;
  }

  @Override
  public void setNeutralMode(boolean isBrake) {
    config.brake = isBrake;
    configNeutralMode(isBrake);
    applyNeutralModeConfigs();
  }

  @Override
  public double getWantedValue() {
    return wantedValue;
  }

  @Override
  public void stop() {
    stopMotor();
    wantedValue = 0;
    controlMode = ControlMode.DISABLE;
  }

  @Override
  public void setDuty(double power) {
    if(isStuck()) {
      stop();
      return;
    }
    setMotorDuty(power);
    wantedValue = power;
    if (power == 0) {
      controlMode = ControlMode.DISABLE;
    } else {
      controlMode = ControlMode.DUTYCYCLE;
    }
  }

  @Override
  public void setVoltage(double voltage) {
    if(isStuck()) {
      stop();
      return;
    }
    setMotorVoltage(voltage);
    wantedValue = voltage;
    controlMode = ControlMode.VOLTAGE;
  }

  @Override
  public void setVelocity(double velocity, double feedForward) {
    if(isStuck()) {
      stop();
      return;
    }
    if (isPidFfParamsZero(config.pidFfParams[getSlot()])) {
      // Log.alert(getName() + " pid and FF are all zero")
      //   .withDescription("you used setVelocity in" + getName() + " but the pid and FF are all zero");
    }

    setMotorVelocity(velocity, feedForward + velocityFeedForward(velocity));
    wantedValue = velocity;
    controlMode = ControlMode.VELOCITY;
  }

  @Override
  public void setVelocity(double velocity) {
    setVelocity(velocity, 0);
  }

  @Override
  public void setVelocityWithAcceleration(double velocity, Supplier<Double> wantedAccelerationSupplier) {
    setVelocity(velocity, wantedAccelerationSupplier.get() * config.pidFfParams[slot].kA());
  }

  @Override
  public void setPositionVoltage(double position, double feedForward) {
    if(isStuck()) {
      stop();
      return;
    }
    if (isPidFfParamsZero(config.pidFfParams[getSlot()])) {
      // Log.alert(getName() + " pid and FF are all zero")
      //   .withDescription("you used setPositionVoltage in" + getName() + " but the pid and FF are all zero");
    }

    setMotorPositionVoltage(position, feedForward + positionFeedForward(position));
    wantedValue = position;
    controlMode = ControlMode.POSITION_VOLTAGE;
  }

  @Override
  public void setPositionVoltage(double position) {
    setPositionVoltage(position, 0);
  }

  @Override
  public void setMotion(double position, double feedForward) {
    if(isStuck()) {
      stop();
      return;
    }
    if (isPidFfParamsZero(config.pidFfParams[getSlot()])) {
      // Log.alert(getName() + " pid and FF are all zero")
      //   .withDescription("you used setMotion in" + getName() + " but the pid and FF are all zero");
    }

    if (config.maxVelocity == 0) {
      // Log.alert(getName() + " max velocity is zero")
      //   .withDescription("you used setMotion in" + getName() + " but max velocity is zero");
    }

    setMotorMotionMagic(position, feedForward + positionFeedForward(position));
    wantedValue = position;
    controlMode = ControlMode.MAGIC_MOTION;
  }

  @Override
  public void setMotion(double position) {
    setMotion(position, 0.0);
  }

  @Override
  public void setAngle(double angle, double feedForward) {
    if(isStuck()) {
      stop();
      return;
    }
    if (config.isRadiansMotor) {
      setMotion(getCurrentPosition() + MathUtil.angleModulus(angle - getCurrentAngle()), feedForward);
      wantedValue = MathUtil.angleModulus(angle);
      controlMode = ControlMode.ANGLE;
    } else {
      setMotion(angle, feedForward);
      Log.log(name + " cant use setAngle without being in Radians");
    }
  }

  @Override
  public void setAngle(double angle) {
    setAngle(angle, 0);
  }

  private double velocityFeedForward(double velocity) {
    return velocity * velocity * Math.signum(velocity) * config.pidFfParams[slot].kV2();
  }

  private double positionFeedForward(double position) {
    return Math.cos(position * config.posToRad) * config.pidFfParams[slot].kCos();
  }

  private boolean isPidFfParamsZero(CloseLoopParam param) {
    return param.kP() == 0 && param.kI() == 0 && param.kD() == 0 && param.kP() == 0 && param.kS() == 0 && param.kV() == 0 && param.kA() == 0 && param.kG() == 0 && param.kV2() == 0 && param.kCos() == 0;
  }

  @Override
  public int getCurrentControlModeInteger() {
    return controlMode.ordinal();
  }

  @Override
  public ControlMode getCurrentControlMode() {
    return controlMode;
  }

  @Override
  public double getCurrentPosition() {
    return positionSignal.getDouble();
  }

  @Override
  public double getCurrentVelocity() {
    return velocitySignal.getDouble();
  }

  @Override
  public double getCurrentAcceleration() {
    return accelerationSignal.getDouble();
  }

  @Override
  public double getCurrentAngle() {
    if (config.isRadiansMotor) {
      return MathUtil.angleModulus(getCurrentPosition());
    }
    // Log.alert(getName() + " cant use getCurrentAngle")
    //   .withDescription(getName() + " is not in Radians so you cant use getCurrentAngle");
    return 0;
  }

  @Override
  public double getCurrentVoltage() {
    return voltageSignal.getDouble();
  }

  @Override
  public double getCurrentCurrent() {
    return currentSignal.getDouble();
  }

  public double getCurrentValue() {
    ControlMode mode = getCurrentControlMode();

    switch (mode) {
      case VOLTAGE:
        return getCurrentVoltage();
      case VELOCITY:
        return getCurrentVelocity();
      case MAGIC_MOTION, POSITION_VOLTAGE:
        return getCurrentPosition();
      case ANGLE:
        return getCurrentAngle();
      default:
        return 0.0;
    }
  }

  public double getDisplayValue() {
    ControlMode mode = getCurrentControlMode();

    switch (mode) {
      case VOLTAGE:
        return getCurrentVoltage();
      case VELOCITY:
        return getDisplayVelocity();
      case MAGIC_MOTION, POSITION_VOLTAGE:
        return getDisplayPosition();
      case ANGLE:
        return getCurrentAngle();
      default:
        return 0.0;
    }
  }

  @Override
  public double getCurrentClosedLoopSP() {
    return closedLoopSPSignal.getDouble();
  }

  /**
   * Calculates the software-based closed-loop error.
   */
  protected double getCalculatedError() {
    ControlMode mode = getCurrentControlMode();

    if (mode == ControlMode.VOLTAGE || mode == ControlMode.DUTYCYCLE || mode == ControlMode.DISABLE) {
      return 0.0;
    }

    double error = getWantedValue() - getCurrentValue();

    if (mode == ControlMode.ANGLE) {
      return MathUtil.angleModulus(error);
    }

    return error;
  }

  @Override
  public double getCurrentClosedLoopError() {
    if (getCurrentControlMode() == ControlMode.ANGLE) {
      return getCalculatedError();
    }

    // double hardwareError = closedLoopErrorSignal.getDouble();

    return getCalculatedError();
  }

  @Override
  public boolean[] getSysidFlags() {
    return kFlags;
  }

  @Override
  public void setConfigPidFf(CloseLoopParam newParams, int slot) {
    config.pidFfParams[slot] = newParams;
    configPidFf(config.pidFfParams);
    applyPidFfConfigs(slot);
  }

  @Override
  public void setConfigMotionParam(double maxVelocity, double maxAcceleration, double maxJerk) {
    config.maxVelocity = maxVelocity;
    config.maxAcceleration = maxAcceleration;
    config.maxJerk = maxJerk;
    configMotionMagic(maxVelocity, maxAcceleration, maxJerk);
    applyMotionMagicConfigs();
  }

  /**
   * Creates a command to configure PIDFF and FeedForward parameters via the
   * Dashboard.
   * 
   * @param slot The slot index to tune
   */
  private void configPidFf(int slot) {
    Command configPidFfCmd = new InstantCommand(() -> {
      configPidFf(config.pidFfParams);
      applyPidFfConfigs(slot);
    }).ignoringDisable(true);

    SmartDashboard.putData("motors/" + getName() + "/PID+FF config slot " + slot, new Sendable() {
      @Override
      public void initSendable(SendableBuilder builder) {
        builder.setSmartDashboardType("PID+FF Config");
        boolean[] flags = getSysidFlags();

        builder.addDoubleProperty("KP", () -> config.pidFfParams[slot].kP(), (v) -> config.pidFfParams[slot].setKP(v));
        builder.addDoubleProperty("KI", () -> config.pidFfParams[slot].kI(), (v) -> config.pidFfParams[slot].setKI(v));
        builder.addDoubleProperty("KD", () -> config.pidFfParams[slot].kD(), (v) -> config.pidFfParams[slot].setKD(v));
        builder.addBooleanProperty("USE_KS", () -> flags[0], (v) -> flags[0] = v);
        builder.addDoubleProperty("KS", () -> config.pidFfParams[slot].kS(), (v) -> config.pidFfParams[slot].setKS(v));
        builder.addBooleanProperty("USE_KV", () -> flags[1], (v) -> flags[1] = v);
        builder.addDoubleProperty("KV", () -> config.pidFfParams[slot].kV(), (v) -> config.pidFfParams[slot].setKV(v));
        builder.addBooleanProperty("USE_KA", () -> flags[2], (v) -> flags[2] = v);
        builder.addDoubleProperty("KA", () -> config.pidFfParams[slot].kA(), (v) -> config.pidFfParams[slot].setKA(v));
        builder.addBooleanProperty("USE_KG", () -> flags[3], (v) -> flags[3] = v);
        builder.addDoubleProperty("KG", () -> config.pidFfParams[slot].kG(), (v) -> config.pidFfParams[slot].setKG(v));
        builder.addBooleanProperty("USE_KCOS", () -> flags[4], (v) -> flags[4] = v);
        builder.addDoubleProperty("KCOS", () -> config.pidFfParams[slot].kCos(), (v) -> config.pidFfParams[slot].setKCos(v));
        builder.addBooleanProperty("USE_KV2", () -> flags[5], (v) -> flags[5] = v);
        builder.addDoubleProperty("KV2", () -> config.pidFfParams[slot].kV2(), (v) -> config.pidFfParams[slot].setKV2(v));

        builder.addBooleanProperty("Update", () -> configPidFfCmd.isScheduled(),
            value -> {
              if (value && !configPidFfCmd.isScheduled()) {
                CommandScheduler.getInstance().schedule(configPidFfCmd);
              } else if (!value && configPidFfCmd.isScheduled()) {
                configPidFfCmd.cancel();
              }
            });
      }
    });
  }

  /**
   * Creates a command to configure Motion Magic parameters via the Dashboard.
   */
  private void configMotionMagic() {
    Command configMotionMagicCmd = new InstantCommand(()-> {
      configMotionMagic(config.maxVelocity, config.maxAcceleration, config.maxJerk);
      applyMotionMagicConfigs();
  }).ignoringDisable(true);

    SmartDashboard.putData("motors/" + getName() + "/Motion Magic Config", new Sendable() {
      @Override
      public void initSendable(SendableBuilder builder) {
        builder.setSmartDashboardType("Motion Magic Config");

        builder.addDoubleProperty("Vel", () -> config.maxVelocity, (maxVelocity) -> config.maxVelocity = maxVelocity);
        builder.addDoubleProperty("Acc", () -> config.maxAcceleration,
            (maxAcceleration) -> config.maxAcceleration = maxAcceleration);
        builder.addDoubleProperty("Jerk", () -> config.maxJerk, (maxJerk) -> config.maxJerk = maxJerk);
        builder.addBooleanProperty("Update", () -> configMotionMagicCmd.isScheduled(),
            value -> {
              if (value && !configMotionMagicCmd.isScheduled()) {
                CommandScheduler.getInstance().schedule(configMotionMagicCmd);
              } else if (!value && configMotionMagicCmd.isScheduled()) {
                configMotionMagicCmd.cancel();
              }
            });
      }
    });
  }

  public void applyControlModeValue(ControlMode mode, double value) {
    switch (mode) {
      case VOLTAGE:
        setVoltage(value);
        break;
      case VELOCITY:
        setVelocity(value);
        break;
      case POSITION_VOLTAGE:
        setPositionVoltage(value);
        break;
      case MAGIC_MOTION:
        setMotion(value);
        break;
      case ANGLE:
        setAngle(value);
        break;
      case DUTYCYCLE:
        setDuty(value);
        break;
      case DISABLE:
      default:
        stop();
        break;
    }
  }

  private boolean isReady() {
    if (allowedError == 0 || isStuck() || getCurrentControlMode() == ControlMode.DISABLE) {
      return false;
    }
    
    return Math.abs(getCurrentClosedLoopError()) < allowedError;
  }

  @Override
  public boolean isReady(double allowedError) {
    this.allowedError = allowedError;
    return isReady();
  }

  public boolean isStuck() {
    return isStuck;
  }

  @Override
  public boolean isRadiansMotor() {
    return config.isRadiansMotor;
  }

  @Override
  public double getTestValue() {
    return testValue;
  }

  @Override
  public void setTestValue(double testValue) {
    this.testValue = testValue;
  }

  public double gearRatio() {
    return config.motorRatio;
  }

  @Override
  public void initSendable(SendableBuilder builder) {
    builder.setSmartDashboardType("Motor");
    builder.addBooleanProperty("Is Connected", this::isConnected, null);
    builder.addDoubleProperty("CloseLoopError", this::getCurrentClosedLoopError, null);
    builder.addDoubleProperty("Position", this::getDisplayPosition, null);
    builder.addDoubleProperty("Velocity", this::getDisplayVelocity, null);
    builder.addDoubleProperty("Acceleration", this::getCurrentAcceleration, null);
    builder.addDoubleProperty("Voltage", this::getCurrentVoltage, null);
    builder.addDoubleProperty("Current", this::getCurrentCurrent, null);
    if (isRadiansMotor()) {
      builder.addDoubleProperty("Angle", this::getCurrentAngle, null);
    }
    builder.addDoubleProperty("Value", this::getDisplayValue, null);
    builder.addDoubleProperty("ControlMode", this::getCurrentControlModeInteger, null);
    builder.addDoubleProperty("Wanted Value", this::getWantedValue, null);

    builder.addDoubleProperty("test Value", this::getTestValue, (value) -> setTestValue(value));
  
    builder.addBooleanProperty("Is Ready", () -> isReady(), null);
    if (config.highCurrentThreshold > 0) {
      builder.addBooleanProperty("Is Stuck", this::isStuck, null);
    }
  }

  // Raw data Accessors
  public Data<?> getClosedLoopErrorSignal() {
    return closedLoopErrorSignal;
  }

  public Data<?> getClosedLoopSPSignal() {
    return closedLoopSPSignal;
  }

  public Data<?> getPositionSignal() {
    return positionSignal;
  }

  public Data<?> getVelocitySignal() {
    return velocitySignal;
  }

  public Data<?> getAccelerationSignal() {
    return accelerationSignal;
  }

  public Data<?> getVoltageSignal() {
    return voltageSignal;
  }

  public Data<?> getCurrentSignal() {
    return currentSignal;
  }

  @Override
  public void setDisplayPositionOverride(Supplier<Double> displayPositionOverride) {
      this.displayPositionOverride = displayPositionOverride;
  }

  @Override
  public void setDisplayVelocityOverride(Supplier<Double> displayVelocityOverride) {
      this.displayVelocityOverride = displayVelocityOverride;
  }

  private double getDisplayPosition() {
      return displayPositionOverride != null ? displayPositionOverride.get() : getCurrentPosition();
  }

  private double getDisplayVelocity() {
      return displayVelocityOverride != null ? displayVelocityOverride.get() : getCurrentVelocity();
  }

  protected double calculateSimVelocity(double voltage) {
    double accTerm = config.pidFfParams[slot].kA() / RobotCommon.CYCLE_DT;
    double kVTotal = config.pidFfParams[slot].kV() + accTerm;

    double net = voltage +
      accTerm * lastSimVelocity -
      config.pidFfParams[slot].kG() -
      Math.cos(getCurrentPosition() * config.posToRad) * config.pidFfParams[slot].kCos();
    double effective = Math.abs(net) - config.pidFfParams[slot].kS();

    double velocity;
    if (kVTotal == 0 && config.pidFfParams[slot].kV2() == 0) {
      velocity = voltage / 12 * MAX_SIM_VEL;
    } else if (effective <= 0) {
      velocity = 0;
    } else if (config.pidFfParams[slot].kV2() == 0) {
      velocity = Math.signum(net) * effective / kVTotal;
    } else {
      velocity = Math.signum(net) *
        (-kVTotal + Math.sqrt(kVTotal * kVTotal + 4 * config.pidFfParams[slot].kV2() * effective)) /
        (2 * config.pidFfParams[slot].kV2());
    }
    lastSimVelocity = velocity;

    return velocity;
  }

  protected abstract void createMotor();

  protected abstract void createMotorConfig();

  protected abstract void configMaxCurrent(double maxCurrent);

  protected abstract void configRampUpTime(double rampUpTime);

  protected abstract void configIsInverted(boolean isInverted);

  protected abstract void configNeutralMode(boolean isBrake);

  protected abstract void configMaxVolt(double maxVolt);

  protected abstract void configMinVolt(double minVolt);

  protected abstract void configMotorRatio(double motorRatio);

  protected abstract void configPidFf(CloseLoopParam[] pidFfParams);

  protected abstract void configMotionMagic(double maxVelocity, double maxAcceleration, double maxJerk);

  protected abstract void applyConfigs();

  protected abstract void applyPidFfConfigs(int slot);

  protected abstract void applyMotionMagicConfigs();

  protected abstract void applyNeutralModeConfigs();

  // protected abstract void configSoftwareLimit(double min, double max);

  protected abstract void setSignals();

  protected abstract void changeMotorSlot(int slot);

  protected abstract void stopMotor();

  protected abstract void setMotorDuty(double power);

  protected abstract void setMotorVoltage(double voltage);

  protected abstract void setMotorVelocity(double velocity, double feedForward);

  protected abstract void setMotorPositionVoltage(double position, double feedForward);

  protected abstract void setMotorMotionMagic(double position, double feedForward);
}