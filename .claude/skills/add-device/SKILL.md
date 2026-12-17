---
name: add-device
description: Add a motor or sensor using the Demacia config/wrapper classes on WPILib 2027, or write a new wrapper type (sensor or motor controller) for the library. Use when the user asks to add, configure or support a motor, encoder, gyro, limit switch, beam break or other hardware device.
---

# Add a device (2027)

Read `.claude/rules/hardware.md` first if it is not loaded. The 2027 API traps are in the WPILib 2027 section of `AGENTS.md`.

## A. An existing device type (most common)

1. Find the constructor in the table in `hardware.md`. The order is not uniform: `new TalonFXConfig("Arm Motor", 12, Canbus.Rio)`, `new SparkMaxConfig("Roller", 7, CANPort.CAN_D0)`, but `new LimitSwitchConfig(0, "Arm Limit")` and `new CancoderConfig(21, Canbus.CANIvore, "FL Cancoder")`.
2. Put the config in the mechanism's `<Mechanism>Constants` the way `/constants` does (`.claude/skills/constants/SKILL.md`): a `// constants for <device>` block, `<DEVICE>_ID` / `_CHANNEL`, `<DEVICE>_NAME` as `"<Mechanism>/<Part>"`, then the config built only from those constants. Unknown IDs or ports → `0 // TODO: real value`, and tell the user.
3. Units first: `withRadiansMotor(GEAR_RATIO)` or `withMeterMotor(GEAR_RATIO, DIAMETER)`. Then `withPID(KP, KI, KD, KS, KV, KA, KG, KSIN, KV2)` (9 values), `withMotionParam`, `withBrake`, `withInvert`, `withCurrent`.
4. In the subsystem, the team's way: a `private final TalonFXMotor <part>Motor;` (or `LimitSwitch <part>LimitSwitch;`) field, created in the constructor from the config, added to `checkElectronics()` and (motors) `setNeutralMode(boolean isBrake)`, plus the setters and getters it needs (`set<Part>Duty`, `stop<Part>`, `get<Part>Angle`, `is...`). See `/new-mechanism` for the full layout. If the mechanism is a `BaseMechanism` / `StateBaseMechanism`, pass it in the motor or sensor array instead.
5. 2027 `LimitSwitch.get()` is already true when pressed; don't copy the 2026 `!get()`.
6. Don't add logging, Telemetry, Elastic or SysId registration for the device itself: the wrappers do it.

## B. A new sensor type

Follow an existing pair exactly, for example `LimitSwitch` + `LimitSwitchConfig`:

- `XxxConfig extends BaseSensorConfig<XxxConfig>` (or `AnalogSensorConfig`) with the same constructor order as its closest sibling, setting `sensorType = Xxx.class`.
- `Xxx extends <WPILib or vendor class> implements DigitalSensorInterface | AnalogSensorInterface | SensorInterface`.
- In the constructor: store the name, `Log.publishTelemetry("sensors/" + name, this)`, `ElasticGenerator.getInstance().registerSensor(this)`, and add file logging like the sibling does.
- Implement `getName()`, `get()`, `checkElectronics()` and the sibling's log method (`log(LogTable table)` with the `log-infrastructure` `Log`, `logTo(TelemetryTable table)` with the old one).
- WPILib hardware classes are under `org.wpilib.hardware.*` (see the WPILib 2027 section of `AGENTS.md`). Verify the class exists in alpha-7 with frc-mcp before extending it.

## C. A new motor controller

Extend `BaseMotor`, implement only the abstract hooks (`createMotor`, `configXxx`, `applyXxx`, `setMotorXxx`, `setSignals`...), add a `XxxConfig extends BaseMotorConfig<XxxConfig>` and an entry in `BaseMotorConfig.MotorControllerType`. Don't re-implement control logic. The vendor library must have a 2027 build.

## Check

`./gradlew compileJava`, then reply with what was added and any TODO values.
