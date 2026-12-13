package first.demacia.utils.motors;

import com.ctre.phoenix6.controls.MotionMagicVoltage;
import com.ctre.phoenix6.controls.PositionVoltage;
import com.ctre.phoenix6.controls.VelocityVoltage;
import com.revrobotics.PersistMode;
import com.revrobotics.ResetMode;
import com.revrobotics.sim.SparkFlexSim;
import com.revrobotics.sim.SparkRelativeEncoderSim;
import com.revrobotics.spark.ClosedLoopSlot;
import com.revrobotics.spark.SparkBase.Faults;
import com.revrobotics.spark.SparkLowLevel.ControlType;
import com.revrobotics.spark.SparkLowLevel.MotorType;
import com.revrobotics.spark.SparkFlex;
import com.revrobotics.spark.config.SparkBaseConfig.IdleMode;
import com.revrobotics.util.Signal;
import org.wpilib.system.Timer;
import org.wpilib.framework.RobotBase;
import org.wpilib.math.system.DCMotor;
import first.demacia.utils.Data;
import first.demacia.utils.RobotCommon;
import first.demacia.utils.log.Log;

/**
 * Wrapper class for the REV Spark Max motor controller.
 * <p>
 * Handles configuration, PID control, logging, and on-the-fly tuning via
 * SmartDashboard.
 * Uses the REV Lib 2025 API.
 * </p>
 */
public class SparkFlexMotor extends BaseMotor {
  private SparkFlex motor;
  private com.revrobotics.spark.config.SparkFlexConfig cfg;

  private double lastVelocity = 0;
  private double lastAcceleration = 0;
  private double lastTime = 0;

  private ClosedLoopSlot closedLoopSlot;

  private SparkRelativeEncoderSim encoderSim;
  private SparkFlexSim sparkSim;

  protected static final double SECONDS_PER_MINUTE = 60.0;

  /**
   * Creates a new TalonFX motor wrapper.
   * 
   * @param config The configuration object for this motor
   */
  @SuppressWarnings({ "rawtypes", "unchecked" })
  public SparkFlexMotor(SparkFlexConfig config) {
    super(config);

    closedLoopSlot = ClosedLoopSlot.kSlot0;

    if (RobotBase.isSimulation()) {
      sparkSim = new SparkFlexSim(motor, DCMotor.getNEO(1));
      encoderSim = new SparkRelativeEncoderSim(motor);
      
      new Data(() -> {
        double pos = getCurrentPosition();
        sparkSim.iterate(getCurrentVelocity() * config.motorRatio * SECONDS_PER_MINUTE, 12.0, RobotCommon.CYCLE_DT);

        double simVoltage = sparkSim.getAppliedOutput() * 12.0;
        double velocity = calculateSimVelocity(simVoltage);

        encoderSim.setVelocity(velocity * config.motorRatio * SECONDS_PER_MINUTE);

        double newPos = pos + velocity * RobotCommon.CYCLE_DT;
        encoderSim.setPosition(newPos * config.motorRatio);
        
        return 0;
      });
    }
  }

  protected void createMotor() {
    motor = new SparkFlex(config.canbus ,config.id, MotorType.kBrushless);
  }

  protected void createMotorConfig() {
    cfg = new com.revrobotics.spark.config.SparkFlexConfig();
  }

  protected void configMaxCurrent(double maxCurrent) {
    cfg.smartCurrentLimit((int) maxCurrent);
  }

  protected void configRampUpTime(double rampUpTime) {
    cfg.openLoopRampRate(rampUpTime);
    cfg.closedLoopRampRate(rampUpTime);
  }

  protected void configIsInverted(boolean isInverted) {
    cfg.inverted(isInverted);
  }

  protected void configNeutralMode(boolean isBrake) {
    cfg.idleMode(isBrake ? IdleMode.kBrake : IdleMode.kCoast);
  }

  protected void configMaxVolt(double maxVolt) {
    cfg.voltageCompensation(config.maxVolt);
  }

  protected void configMinVolt(double minVolt) {

  }

  protected void configMotorRatio(double motorRatio) {
  }

  protected void configPidFf(CloseLoopParam[] pidFfParams) {
    double r = config.motorRatio;
    cfg.closedLoop.pid(config.pidFfParams[0].kP() / r, config.pidFfParams[0].kI() / r, config.pidFfParams[0].kD() / r,
      ClosedLoopSlot.kSlot0);
  cfg.closedLoop.feedForward.kV(config.pidFfParams[0].kV() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot0)
      .kA(config.pidFfParams[0].kA() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot0)
      .kS(config.pidFfParams[0].kS(), ClosedLoopSlot.kSlot0)
      .kG(config.pidFfParams[0].kG(), ClosedLoopSlot.kSlot0);

    cfg.closedLoop.pid(config.pidFfParams[1].kP() / r, config.pidFfParams[1].kI() / r, config.pidFfParams[1].kD() / r,
        ClosedLoopSlot.kSlot1);
    cfg.closedLoop.feedForward.kV(config.pidFfParams[1].kV() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot1)
        .kA(config.pidFfParams[1].kA() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot1)
        .kS(config.pidFfParams[1].kS(), ClosedLoopSlot.kSlot1)
        .kG(config.pidFfParams[1].kG(), ClosedLoopSlot.kSlot1);

    cfg.closedLoop.pid(config.pidFfParams[2].kP() / r, config.pidFfParams[2].kI() / r, config.pidFfParams[2].kD() / r,
        ClosedLoopSlot.kSlot2);
    cfg.closedLoop.feedForward.kV(config.pidFfParams[2].kV() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot2)
        .kA(config.pidFfParams[2].kA() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot2)
        .kS(config.pidFfParams[2].kS(), ClosedLoopSlot.kSlot2)
        .kG(config.pidFfParams[2].kG(), ClosedLoopSlot.kSlot2);

    cfg.closedLoop.pid(config.pidFfParams[3].kP() / r, config.pidFfParams[3].kI() / r, config.pidFfParams[3].kD() / r,
        ClosedLoopSlot.kSlot3);
    cfg.closedLoop.feedForward.kV(config.pidFfParams[3].kV() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot3)
        .kA(config.pidFfParams[3].kA() / (r * SECONDS_PER_MINUTE), ClosedLoopSlot.kSlot3)
        .kS(config.pidFfParams[3].kS(), ClosedLoopSlot.kSlot3)
        .kG(config.pidFfParams[3].kG(), ClosedLoopSlot.kSlot3);
  }

  protected void configMotionMagic(double maxVelocity, double maxAcceleration, double maxJerk) {
    cfg.closedLoop.maxMotion.cruiseVelocity(config.maxVelocity * config.motorRatio * SECONDS_PER_MINUTE)
        .maxAcceleration(config.maxAcceleration * config.motorRatio * SECONDS_PER_MINUTE);
  }

  protected void applyConfigs() {
    motor.configure(cfg, ResetMode.kNoResetSafeParameters, PersistMode.kPersistParameters);
  }

  protected void applyPidFfConfigs(int slot) {
    motor.configure(cfg, ResetMode.kNoResetSafeParameters, PersistMode.kPersistParameters);
  }

  protected void applyMotionMagicConfigs() {
    motor.configure(cfg, ResetMode.kNoResetSafeParameters, PersistMode.kPersistParameters);
  }

  protected void applyNeutralModeConfigs() {
    motor.configure(cfg, ResetMode.kNoResetSafeParameters, PersistMode.kPersistParameters);
  }

  protected void setSignals() {
    positionSignal = new Data<>(() -> motor.getEncoder().getPosition().get() / config.motorRatio);
    velocitySignal = new Data<>(() -> motor.getEncoder().getVelocity().get() / (config.motorRatio * SECONDS_PER_MINUTE));
    accelerationSignal = new Data<>(() -> {
      double currentTimestamp = Timer.getTimestamp();
      double dt = currentTimestamp - lastTime;

      if (dt < 0.001) {
        return lastAcceleration;
      }

      double currentVelocity = getCurrentVelocity();

      lastAcceleration = (currentVelocity - lastVelocity) / dt;
      lastVelocity = currentVelocity;
      lastTime = currentTimestamp;

      return lastAcceleration;
    });
    voltageSignal = new Data<>(() -> motor.getAppliedOutput().get() * motor.getBusVoltage().get());
    currentSignal = new Data<>(() -> motor.getOutputCurrent().get());
    closedLoopSPSignal = new Data<>(() -> getWantedValue());
    closedLoopErrorSignal = new Data<>(() -> getCalculatedError());
  }

  protected void changeMotorSlot(int slot) {
    closedLoopSlot = slot == 0 ? ClosedLoopSlot.kSlot0
        : slot == 1 ? ClosedLoopSlot.kSlot1 : slot == 2 ? ClosedLoopSlot.kSlot2 : ClosedLoopSlot.kSlot3;
  }

  protected void stopMotor() {
    motor.stopMotor();
  }

  protected void setMotorDuty(double power) {
    motor.getClosedLoopController().setSetpoint(power, ControlType.kDutyCycle);
  }

  protected void setMotorVoltage(double voltage) {
    motor.setVoltage(voltage);
  }

  protected void setMotorVelocity(double velocity, double feedForward) {
    motor.getClosedLoopController().setSetpoint(velocity * config.motorRatio * SECONDS_PER_MINUTE, ControlType.kVelocity, closedLoopSlot,
      feedForward);
  }

  protected void setMotorPositionVoltage(double position, double feedForward) {
    motor.getClosedLoopController().setSetpoint(position * config.motorRatio, ControlType.kPosition, closedLoopSlot, feedForward);
  }

  protected void setMotorMotionMagic(double position, double feedForward) {
    motor.getClosedLoopController().setSetpoint(position * config.motorRatio, ControlType.kMAXMotionPositionControl, closedLoopSlot,
        feedForward);
  }

  @Override
  public void checkElectronics() {
    Faults faults = motor.getFaults().get();
    boolean hasFault = faults.other || faults.motorType || faults.sensor ||
        faults.can || faults.temperature;

    if (hasFault) {
      Log.log(getName() + " Fault Detected: " + faults.toString());
    }
  }

  @Override
  public boolean isConnected() {
    return RobotBase.isSimulation() || motor.getFirmwareVersion() != 0;
  }

  @Override
  public void setEncoderPosition(double position) {
    motor.getEncoder().setPosition(position * config.motorRatio);
  }
}