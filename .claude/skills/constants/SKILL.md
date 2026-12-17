---
name: constants
description: Create a <Mechanism>Constants.java template in the team's style, with every motor, sensor and tuning value as a named constant and TODO placeholders to fill in. Runs only when the user types /constants.
argument-hint: <mechanism and its hardware, e.g. elevator, 2 TalonFX, limit switch at the bottom>
disable-model-invocation: true
---

# New mechanism constants

Build a constants file for one mechanism that the user only has to fill in, written like the team's own constants (`IntakeConstants` in `RobotC2026` branch `development`, `ShooterConstans` and `TurretConstants` in `Season2026`). Never invent a hardware value.

## No mechanism given

If the request at the bottom of this file is empty, create nothing. Ask in one short message, in the user's language: the mechanism name, its motors (controller, and whether each one spins, rotates to an angle or moves in a line), its sensors, and its states. A short answer is fine; missing details become TODOs.

## Learn this repo first

1. Read `BaseMotorConfig.java`, the config class of each controller you will use and each sensor config. Use only constructors and `with...` methods that exist, with their real argument order. In 2027 motor configs take the name first (`new TalonFXConfig(NAME, ID, CANBUS)`, `new SparkMaxConfig(NAME, ID, CANPort.CAN_D0)`) and sensor configs take it last (`new LimitSwitchConfig(CHANNEL, NAME)`). Copy the imports from this repo, never from memory.
2. Collect every CAN ID and DIO channel already used in the repo's constants, so the new file doesn't collide.

## Layout

`src/main/java/first/robot/<mechanism>/<Mechanism>Constants.java` (folder lowercase, class PascalCase, 4-space indentation). If it exists, stop and ask before touching it.

```java
package first.robot.intake;

import first.demacia.utils.motors.BaseMotorConfig.Canbus;
import first.demacia.utils.motors.TalonFXConfig;
import first.demacia.utils.sensors.LimitSwitchConfig;

public class IntakeConstants {

    public static final Canbus INTAKE_CANBUS = Canbus.Rio; // TODO: Rio or CANIvore

    // constants for roller motor
    public static final int ROLLER_ID = 0; // TODO: CAN ID
    public static final String ROLLER_NAME = "Intake/Roller";
    public static final boolean ROLLER_INVERTED = false; // TODO: check direction on the robot
    public static final boolean ROLLER_BRAKE = false;
    public static final double ROLLER_CURRENT_LIMIT = 0; // TODO: amps

    public static final TalonFXConfig ROLLER_CONFIG = new TalonFXConfig(ROLLER_NAME, ROLLER_ID, INTAKE_CANBUS)
            .withBrake(ROLLER_BRAKE)
            .withInvert(ROLLER_INVERTED)
            .withCurrent(ROLLER_CURRENT_LIMIT);

    // constants for deploy motor
    public static final int DEPLOY_ID = 0; // TODO: CAN ID
    public static final String DEPLOY_NAME = "Intake/Deploy";
    public static final boolean DEPLOY_INVERTED = false; // TODO: check direction on the robot
    public static final boolean DEPLOY_BRAKE = true;
    public static final double DEPLOY_CURRENT_LIMIT = 0; // TODO: amps
    public static final double DEPLOY_GEAR_RATIO = 0; // TODO: motor turns per arm turn

    public static final double DEPLOY_KP = 0;
    public static final double DEPLOY_KI = 0;
    public static final double DEPLOY_KD = 0;
    public static final double DEPLOY_KS = 0;
    public static final double DEPLOY_KV = 0;
    public static final double DEPLOY_KA = 0;
    public static final double DEPLOY_KG = 0;
    public static final double DEPLOY_KSIN = 0;
    public static final double DEPLOY_KV2 = 0;

    public static final double DEPLOY_MAX_VELOCITY = 0; // TODO: rad/s
    public static final double DEPLOY_MAX_ACCELERATION = 0; // TODO: rad/s^2
    public static final double DEPLOY_MAX_JERK = 0; // TODO: rad/s^3

    public static final double DEPLOY_CLOSED_ANGLE = Math.toRadians(0); // TODO: degrees
    public static final double DEPLOY_OPEN_ANGLE = Math.toRadians(0); // TODO: degrees
    public static final double DEPLOY_ALLOWED_ERROR = Math.toRadians(0); // TODO: degrees
    public static final double CALIBRATION_POWER = 0; // TODO: small duty toward the limit switch

    public static final TalonFXConfig DEPLOY_CONFIG = new TalonFXConfig(DEPLOY_NAME, DEPLOY_ID, INTAKE_CANBUS)
            .withRadiansMotor(DEPLOY_GEAR_RATIO)
            .withPID(DEPLOY_KP, DEPLOY_KI, DEPLOY_KD, DEPLOY_KS, DEPLOY_KV, DEPLOY_KA, DEPLOY_KG, DEPLOY_KSIN, DEPLOY_KV2)
            .withMotionParam(DEPLOY_MAX_VELOCITY, DEPLOY_MAX_ACCELERATION, DEPLOY_MAX_JERK)
            .withBrake(DEPLOY_BRAKE)
            .withInvert(DEPLOY_INVERTED)
            .withCurrent(DEPLOY_CURRENT_LIMIT);

    // constants for limit switch
    public static final int LIMIT_SWITCH_CHANNEL = 0; // TODO: DIO channel
    public static final String LIMIT_SWITCH_NAME = "Intake/Limit Switch";
    public static final LimitSwitchConfig LIMIT_SWITCH_CONFIG = new LimitSwitchConfig(LIMIT_SWITCH_CHANNEL, LIMIT_SWITCH_NAME);
}
```

- Every constant is prefixed with its motor's name (`ROLLER_`, `DEPLOY_`), one constant per line, and the config is built only from the named constants above it.
- Names are `"<Mechanism>/<Part>"` so the dashboard groups them.
- Unit method: rotates to an angle → `withRadiansMotor(GEAR_RATIO)`; moves in a line, or a roller with velocity control → `withMeterMotor(GEAR_RATIO, DIAMETER)` (add `// must not stay 0` next to a diameter TODO, it divides by it); only spins on duty → neither, and no PID or motion profile.
- Motion profile only for position control. Angles in radians, written `Math.toRadians(...)`.
- Sensors: a block per sensor (`_CHANNEL` or `_ID`, `_NAME`, config). A CANcoder offset is its own constant in radians.
- States: if the mechanism has states, add the `public static enum <Mechanism>State` at the bottom as shown in `/new-mechanism` (one field per motor, `TESTING` first and `IDLE` last).

## Placeholder rules

- Unknown value → `0` (or `false`) with `// TODO: <what to measure and its unit>`. Never guess a CAN ID, gear ratio, diameter, current limit or gain, even a "typical" one.
- A value the user gave goes in as given, no TODO.
- Spell names correctly (`GEAR_RATIO`, `DIAMETER`, `CONSTANTS`), even where older files don't.

## After writing

Run `./gradlew compileJava` if it's available and fix errors in the new file only. Reply with the file path, a table of the TODOs (constant, what to measure, unit), and any CAN ID or channel the user gave that is already taken. Don't create the subsystem or commands unless asked.

Mechanism: $ARGUMENTS
