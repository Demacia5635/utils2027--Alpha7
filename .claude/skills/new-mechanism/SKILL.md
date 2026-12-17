---
name: new-mechanism
description: Create a new robot subsystem (arm, elevator, intake, shooter, turret, climber...) in the team's style on WPILib 2027, with a constants file, a state enum, a singleton subsystem, a state command and a calibration command. Use when the user asks to add or scaffold a mechanism or subsystem.
---

# New mechanism (2027, team style)

Write the code the way the team writes its mechanisms in `RobotC2026` (branch `development`) and `Season2026` (`main`): a `SubsystemBase` singleton, a state enum inside the constants, and a command that switches on the state. Same structure, same order, same names; only the API changes to 2027:

- Commands stay **Commands v2** (`org.wpilib.command2`). Never use Commands v3.
- Dashboard, log and tuning go only through the team's `Log` (the `log-infrastructure` API: `Log.putData`, `Log.chooser`, `Log.log`, `Loggable`). Never import `org.wpilib.telemetry` or `org.wpilib.tunable` in robot code.
- Hardware through the team's wrappers (`.claude/rules/hardware.md`), WPILib names from the WPILib 2027 section of `AGENTS.md`.

Use the library's `StateBaseMechanism` only if the user asks for it by name.

**Before writing:** if `src/main/java/first/demacia/utils/log/Loggable.java` doesn't exist, this branch still has the old `Log`. Then replace: `implements Loggable` + `log(LogTable)` + `table.put` → `logTo(TelemetryTable)` + `super.logTo(table)` + `table.log`, `Log.putData(path, this)` → `Log.publishTelemetry(path, this)`, `Log.putData(path, command)` → `Tunables.publish(path, command)`, `Log.putData(path, getter, setter)` → `Tunables.publishDouble(path, getter, setter)`, `Log.chooser(path)` → `new Selectable<>()` + `Tunables.publish(path, chooser)`.

## 1. Ask or decide

- Name, motors (controller, CAN ID, CAN bus, gear ratio, what it does: spins, rotates to an angle, moves in a line), sensors (type, channel).
- States, and what each motor does in each state (duty, angle, velocity, position).
- How the encoder is zeroed: limit switch, manual dashboard button, or none.

Never invent CAN IDs, channels, gear ratios, limits or gains. Unknown → `0` with `// TODO: <what and unit>`, and list them in the reply.

## 2. Files and layout

```
src/main/java/first/robot/<mechanism>/
├── <Mechanism>Constants.java
├── subsystems/<Mechanism>Subsystem.java
└── commands/<Mechanism>Command.java, <Mechanism>Calibration.java (only if it calibrates)
```

Folder lowercase, classes PascalCase. Constants use 4-space indentation; subsystem and commands use 2 spaces and start with the WPILib copyright header. Code and comments in English.

## 3. Constants

Build it with the rules in `.claude/skills/constants/SKILL.md` (one block per motor under a `// constants for <motor> motor` comment, every number named, config built from the named constants). Put the state enum at the bottom of the same file:

```java
    public static enum IntakeState {
        TESTING(0, 0),
        INTAKING(0, DEPLOY_OPEN_ANGLE), // TODO: roller duty
        EJECTING(0, DEPLOY_OPEN_ANGLE), // TODO: roller duty
        CLOSED(0, DEPLOY_CLOSED_ANGLE),
        IDLE(0, 0);

        public final double duty;
        public final double angle;

        IntakeState(double duty, double angle) {
            this.duty = duty;
            this.angle = angle;
        }
    }
```

One field per motor, named by what it commands (`duty`, `angle`, `velocity`, `position`). Always include `TESTING` (first) and `IDLE` (last).

## 4. Subsystem

Example: an intake with a roller, a deploy arm and a limit switch.

```java
// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package first.robot.intake.subsystems;

import org.wpilib.command2.InstantCommand;
import org.wpilib.command2.SubsystemBase;

import first.demacia.utils.log.Chooser;
import first.demacia.utils.log.Log;
import first.demacia.utils.log.LogTable;
import first.demacia.utils.log.Loggable;
import first.demacia.utils.motors.TalonFXMotor;
import first.demacia.utils.sensors.LimitSwitch;
import first.robot.intake.IntakeConstants;
import first.robot.intake.IntakeConstants.IntakeState;
import first.robot.intake.commands.IntakeCalibration;

public class IntakeSubsystem extends SubsystemBase implements Loggable {

  private static IntakeSubsystem instance;

  public static IntakeSubsystem getInstance() {
    if (instance == null)
      instance = new IntakeSubsystem();
    return instance;
  }

  private final TalonFXMotor rollerMotor;
  private final TalonFXMotor deployMotor;

  private final LimitSwitch limitSwitch;

  private IntakeState state;

  private boolean isCalibrated;

  /** Creates a new IntakeSubsystem. */
  private IntakeSubsystem() {
    rollerMotor = new TalonFXMotor(IntakeConstants.ROLLER_CONFIG);
    deployMotor = new TalonFXMotor(IntakeConstants.DEPLOY_CONFIG);
    limitSwitch = new LimitSwitch(IntakeConstants.LIMIT_SWITCH_CONFIG);

    state = IntakeState.IDLE;
    isCalibrated = false;

    setName("Intake");
    Log.putData("Intake", this);
    Log.putData("Intake/set coast", new InstantCommand(() -> setNeutralMode(false)).ignoringDisable(true));
    Log.putData("Intake/set brake", new InstantCommand(() -> setNeutralMode(true)).ignoringDisable(true));
    Log.putData("Intake/Calibration", new IntakeCalibration(this));
    addNT();

    Log.log("Intake Initialize");
  }

  private void addNT() {
    Chooser<IntakeState> stateChooser = Log.chooser("Intake/State Chooser");
    for (IntakeState intakeState : IntakeState.values()) {
      stateChooser.add(intakeState.name(), intakeState);
    }
    stateChooser.onChange(newState -> this.state = newState);
  }

  @Override
  public void log(LogTable table) {
    table.put("State", state.name());
    table.put("Is Calibrated", isCalibrated);
    table.put("Limit Switch", isAtLimit());
    table.put("Deploy Angle", Math.toDegrees(getDeployAngle()));
  }

  public void checkElectronics() {
    rollerMotor.checkElectronics();
    deployMotor.checkElectronics();
    limitSwitch.checkElectronics();
  }

  public void setNeutralMode(boolean isBrake) {
    rollerMotor.setNeutralMode(isBrake);
    deployMotor.setNeutralMode(isBrake);
  }

  public void setRollerDuty(double duty) {
    rollerMotor.setDuty(duty);
  }

  public void setDeployDuty(double duty) {
    deployMotor.setDuty(duty);
  }

  public void setDeployAngle(double angle) {
    if (!isCalibrated)
      return;

    angle = Math.clamp(angle, IntakeConstants.DEPLOY_CLOSED_ANGLE, IntakeConstants.DEPLOY_OPEN_ANGLE);
    deployMotor.setMotion(angle);
  }

  public void setDeployEncoder(double angle) {
    deployMotor.setEncoderPosition(angle);
  }

  public void stopRoller() {
    rollerMotor.stop();
  }

  public void stopDeploy() {
    deployMotor.stop();
  }

  public void stop() {
    stopRoller();
    stopDeploy();
  }

  public double getRollerCurrent() {
    return rollerMotor.getCurrentCurrent();
  }

  public double getDeployAngle() {
    return deployMotor.getCurrentPosition();
  }

  public boolean isAtLimit() {
    return limitSwitch.get();
  }

  public IntakeState getState() {
    return state;
  }

  public void setState(IntakeState state) {
    this.state = state;
  }

  public boolean isCalibrated() {
    return isCalibrated;
  }

  public void setCalibrated() {
    isCalibrated = true;
  }

  @Override
  public void periodic() {
    if (!isCalibrated && isAtLimit()) {
      setDeployEncoder(IntakeConstants.DEPLOY_CLOSED_ANGLE);
      setCalibrated();
      Log.log("Intake calibrated");
    }
  }
}
```

Rules for the subsystem:

- Order: singleton, `private final` hardware fields, state fields, private constructor, `addNT()`, `log(LogTable)`, `checkElectronics`, `setNeutralMode`, setters, `stop...`, getters, `is...`, `periodic()`.
- Method names: `set<Motor>Duty`, `set<Motor>Angle` / `Velocity` / `Position`, `stop<Motor>`, `stop()`, `get<Motor>Angle` / `Velocity` / `Current`, `is...` for booleans.
- Every angle target is clamped to the constants' min and max with `Math.clamp` (Java 21; `MathUtil.clamp` was removed in alpha-8), and ignored until calibrated.
- 2027 `LimitSwitch.get()` is already true when pressed (it handles inversion). Don't copy the 2026 `!limitSwitch.get()`.
- No mechanism without a limit switch: drop `periodic()` and the calibration command, and add a manual reset button instead: `Log.putData("Intake/reset encoder", new InstantCommand(() -> { setDeployEncoder(...); setCalibrated(); }).ignoringDisable(true));`.

## 5. Commands

`<Mechanism>Command` runs the current state and is the default command:

```java
// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package first.robot.intake.commands;

import org.wpilib.command2.Command;

import first.demacia.utils.log.Log;
import first.robot.intake.subsystems.IntakeSubsystem;

public class IntakeCommand extends Command {

  private final IntakeSubsystem intakeSubsystem;

  private double wantedAngle;
  private double wantedDuty;

  /** Creates a new IntakeCommand. */
  public IntakeCommand(IntakeSubsystem intakeSubsystem) {
    this.intakeSubsystem = intakeSubsystem;
    wantedAngle = 0;
    wantedDuty = 0;
    addRequirements(intakeSubsystem);

    Log.putData("Intake/Testing/Wanted Angle", () -> wantedAngle, x -> wantedAngle = x);
    Log.putData("Intake/Testing/Wanted Duty", () -> wantedDuty, x -> wantedDuty = x);
  }

  // Called when the command is initially scheduled.
  @Override
  public void initialize() {}

  // Called every time the scheduler runs while the command is scheduled.
  @Override
  public void execute() {
    switch (intakeSubsystem.getState()) {
      case TESTING:
        intakeSubsystem.setRollerDuty(wantedDuty);
        intakeSubsystem.setDeployAngle(Math.toRadians(wantedAngle));
        break;

      case IDLE:
        intakeSubsystem.stop();
        break;

      default:
        intakeSubsystem.setRollerDuty(intakeSubsystem.getState().duty);
        intakeSubsystem.setDeployAngle(intakeSubsystem.getState().angle);
        break;
    }
  }

  // Called once the command ends or is interrupted.
  @Override
  public void end(boolean interrupted) {
    intakeSubsystem.stop();
  }

  // Returns true when the command should end.
  @Override
  public boolean isFinished() {
    return false;
  }
}
```

`<Mechanism>Calibration` has the same layout: `execute()` sets `CALIBRATION_POWER` on the motor, `isFinished()` returns `isAtLimit()`, and `end(interrupted)` stops the motor and, only if not interrupted, resets the encoder and calls `setCalibrated()`.

A manual command (`ControllerCommand`, the motor driven by a stick) only if the user asks: it takes the `Gamepad`, sets duty from `controller.getLeftY() * <max duty constant>` and never ends.

## 6. Wire it up

In `Robot` (or `RobotContainer` once there is one):

```java
intake = IntakeSubsystem.getInstance();
intake.setDefaultCommand(new IntakeCommand(intake));
new Trigger(controller::getFaceDownButton).onTrue(new InstantCommand(() -> intake.setState(IntakeState.INTAKING)));
```

A command that only calls `setState` has no requirements, so it doesn't interrupt the calibration. Gamepad buttons are `getFaceDownButton`, `getFaceRightButton`, `getLeftBumperButton`, ... (not `a()` / `b()`).

## 7. Check

Run `./gradlew compileJava` and fix errors in the new files only. Reply with the file list and a table of every `TODO` (constant, what to measure, unit).
