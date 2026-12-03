# utils2027--Alpha7: Demacia library on WPILib 2027 (FRC 5635)

Java 25 · **WPILib 2027.0.0-alpha-7** (GradleRIO `org.wpilib.GradleRIO`) · SystemCore · Commands v2 · CTRE Phoenix 6 `26.70.0-alpha-2` · REVLib 2027 alpha · team 5635.

This repo is the team's library (`first.demacia`) ported from the 2026 code in `Demacia5635/DemaciaCode` to the 2027 alpha. **The 2027 API is not the 2026 API.** Most of what you remember about WPILib (`edu.wpi.first.*`, `SmartDashboard`, `Sendable`, `XboxController`, `ChassisSpeeds`) is from 2026 and does not compile here. Read the **WPILib 2027** section below before writing or reviewing any code, and check every WPILib signature you are not sure of (see Tools).

- `src/main/java/first/demacia/`: **the library**: motors, sensors, mechanisms, swerve, kinematics, odometry, vision, log, Elastic, SysId, LEDs.
- `src/main/java/first/robot/`: a thin test robot (`Robot`, `RobotChassisConstants`). Most of `Robot()` is commented out.
- `docs/MIGRATION-2027.md`: how the dashboard code moved from `SmartDashboard`/`Sendable` to Telemetry and Tunables. Read it before touching dashboard code.
- `docs/ai/ARCHITECTURE.md`: Mermaid diagrams of the packages and the 20 ms loop. Open the section you need only.

## Module map: read the area's rule file before working there

Before you plan, edit or review code in an area, read that area's rule file (once per session is enough). Claude Code loads these files automatically when you open a file in the area; Codex does not, so read them yourself.

| Area | Code under `src/main/java/first/` | Rule file |
|------|------|-----------|
| 2027 API traps (applies everywhere) | all | the **WPILib 2027** section of this file (always loaded) |
| Motors & sensors | `demacia/utils/motors`, `demacia/utils/sensors` | `.claude/rules/hardware.md` |
| Mechanisms (subsystem base classes, states) | `demacia/utils/mechanisms` | `.claude/rules/mechanisms.md` |
| Swerve, kinematics, odometry, path geometry | `demacia/utils/chassis`, `demacia/kinematics`, `demacia/odometry`, `demacia/path` | `.claude/rules/drive-and-pose.md` |
| Vision (Limelight tags, objects) | `demacia/vision` | `.claude/rules/vision.md` |
| Log, Telemetry/Tunables, Elastic, SysId, replay | `demacia/utils/log`, `demacia/utils/Data.java`, `demacia/utils/elastic`, `demacia/utils/sysid`, `demacia/sysid` | `.claude/rules/logging.md` |
| LEDs, `LookUpTable`, `RobotCommon` | `demacia/utils/leds`, `demacia/utils/*.java` | `.claude/rules/utilities.md` |
| Test robot | `robot` | `.claude/rules/robot.md` |

## Team workflows

Use `$name` in Codex and `/name` in Claude Code. Available workflows are `new-mechanism`, `add-device`, `port-from-2026`, `constants`, `cr`, `safety`, `teach` and `teacher`. Run the safety review before merging a mechanism or config change.

In Codex, read the team response style in `.claude/output-styles/demacia.md` before your first reply in a session and follow it for the whole session, including teacher mode. Read its `/name` examples as `$name` skills. Claude Code loads this style from its settings.

## Code Review Rules

Use the checklist and scope selection in `.claude/skills/cr/SKILL.md` for reviews, including Codex's built-in review. In Codex, use the review request as the scope. Apply the safety reviewer's checklist to the same changes and combine overlapping findings.

## Commands

- Compile: `./gradlew compileJava` (Windows: `gradlew.bat compileJava`). Run it before saying a change is done. If it can't run (no internet for the first download), say so; don't claim the code compiles.
- In Codex, commands run in a sandbox with no network and only this repo writable. On Windows the sandbox runs as a separate user (`CodexSandboxOffline`) that can't write the Gradle cache in `%USERPROFILE%\.gradle`, so Gradle always fails inside it. Don't try Gradle in the sandbox first: request approval to run `compileJava`, `build` or `test` outside the sandbox from the start, with a one-line reason. Never request this for a command that contains `deploy`. Never edit `build.gradle`, `settings.gradle`, `gradle/` or `vendordeps/` to get around a sandbox error.
- Tests: `./gradlew test` (no tests on `main` yet; the `log-infrastructure` branch adds JUnit tests under `src/test/java`).
- Simulator: `./gradlew simulateJava`. Never run a deploy task or send code to the robot from either assistant, including through aliases, scripts or combined Gradle invocations.
- Java 25 is required. Building from the WPILib VS Code commands handles this. From a terminal (including an assistant's terminal), point Gradle at the 2027 WPILib JDK, for example `gradlew.bat compileJava -Dorg.gradle.java.home=C:/Users/Public/wpilib/<2027 folder>/jdk` (check the folder name under `C:\Users\Public\wpilib`). The error `invalid source release: 25` means the wrong JDK, not broken code.

## Libraries

| Library | Version | Docs |
|---|---|---|
| WPILib | 2027.0.0-alpha-7 | https://docs.wpilib.org/en/latest/ (the `stable` docs are 2026) and the allwpilib source at tag `v2027.0.0-alpha-7` |
| Commands v2 | bundled with WPILib (`vendordeps/CommandsV2.json`) | tables in the **WPILib 2027** section below |
| CTRE Phoenix 6 | 26.70.0-alpha-2 | https://v6.docs.ctr-electronics.com/ |
| REVLib | 2027.0.0-alpha-7 | https://docs.revrobotics.com/revlib |

Online docs often lag the alpha. When they disagree with the code that compiles here, trust the code and frc-mcp.

## Golden rules

1. **2027 only.** Imports are `org.wpilib.*`, never `edu.wpi.first.*`. No `SmartDashboard`, `Sendable`, `SendableChooser`, `Shuffleboard`. If a class or method is not already used in this repo, verify it exists in alpha-7 before using it.
2. **Never block the 20 ms loop.** No `Thread.sleep`, busy-waits or file/network I/O in `periodic()`, `execute()`, or anything they call.
3. **Hardware only through the wrappers.** Create devices from an `XxxConfig` and use them as `MotorInterface` / `SensorInterface`. Don't call `TalonFX`, `SparkMax` etc. directly from mechanism or robot code.
4. **Constructor argument order is not uniform.** Motor configs take the name first, most sensor configs take it last. Use the table in `hardware.md`; don't copy the 2026 order.
5. **Units.** `withMeterMotor` → meters and m/s. `withRadiansMotor` → radians and rad/s. Neither → mechanism rotations. Angles are radians unless the name says `Degrees`.
6. **Commands own subsystems.** A command that moves hardware calls `addRequirements(...)` for every subsystem it drives.
7. **Dashboard and log through `Log`** (`first.demacia.utils.log.Log`): `Log.putData` for values, `Log.publishTelemetry` for read-only objects, `Tunables` for anything the dashboard edits. No `System.out.println` for telemetry.
8. **Library stays game-free.** `first.demacia` must not import `first.robot`. Field positions, game pieces and season names belong in `first.robot`. (The 2026 hub tag offsets in `vision/VisionConstants.java` are an existing exception; don't add more.)
9. **Match the surrounding file.** Indentation is 2 spaces in some files and 4 in others; keep each file's style. Public library methods get Javadoc. Code and comments in English.

## WPILib 2027 (alpha-7): what changed from 2026

This section applies to all code in the repo. Every row below is taken from imports that compile in this repo today. When something isn't listed, look it up with frc-mcp; don't guess from 2026 memory.

### Packages

| 2026 (`edu.wpi.first...`) | 2027 (used in this repo) |
|---|---|
| `wpilibj2.command.*` (`Command`, `SubsystemBase`, `CommandScheduler`, `InstantCommand`, `RunCommand`, `Commands`) | `org.wpilib.command2.*` |
| `wpilibj2.command.button.Trigger` | `org.wpilib.command2.button.Trigger` |
| `math.geometry.*` (`Pose2d`, `Rotation2d`, `Translation2d`, `Transform3d`...) | `org.wpilib.math.geometry.*` |
| `math.kinematics.ChassisSpeeds` | `org.wpilib.math.kinematics.ChassisVelocities` |
| `math.kinematics.SwerveModuleState` | `org.wpilib.math.kinematics.SwerveModuleVelocity` |
| `math.kinematics.SwerveModulePosition`, `SwerveDriveKinematics` | `org.wpilib.math.kinematics.*` (same names) |
| `math.estimator.SwerveDrivePoseEstimator` | `org.wpilib.math.estimator.SwerveDrivePoseEstimator` |
| `math.MathUtil` | `org.wpilib.math.util.MathUtil` |
| `math.Matrix`, `VecBuilder`, `Nat`, `numbers.N3` | `org.wpilib.math.linalg.Matrix`, `org.wpilib.math.linalg.VecBuilder`, `org.wpilib.math.util.Nat`, `org.wpilib.math.numbers.N3` |
| `wpilibj.Timer` (`getFPGATimestamp()`) | `org.wpilib.system.Timer` (`Timer.getTimestamp()`) |
| `wpilibj.DataLogManager`, `Filesystem` | `org.wpilib.system.DataLogManager`, `org.wpilib.system.Filesystem` |
| `util.datalog.*` | `org.wpilib.datalog.*` |
| `networktables.*` | `org.wpilib.networktables.*` |
| `wpilibj.DriverStation`, `RobotState` | `org.wpilib.driverstation.DriverStation`, `org.wpilib.driverstation.RobotState` |
| `wpilibj.XboxController` / `PS5Controller` / `CommandXboxController` | `org.wpilib.driverstation.Gamepad` (`getLeftX()`, `getRightTrigger()`...) |
| `wpilibj.TimedRobot`, `RobotBase` | `org.wpilib.framework.TimedRobot`, `org.wpilib.framework.RobotBase` |
| `testInit()` / `testPeriodic()` | `utilityInit()` / `utilityPeriodic()` |
| `wpilibj.DigitalInput`, `AnalogInput` | `org.wpilib.hardware.discrete.*` |
| `wpilibj.DutyCycleEncoder`, `AnalogEncoder` | `org.wpilib.hardware.rotation.*` |
| `wpilibj.Compressor`, `PneumaticsModuleType` | `org.wpilib.hardware.pneumatic.*` |
| `wpilibj.AddressableLED`, `AddressableLEDBuffer` | `org.wpilib.hardware.led.*` |
| `wpilibj.I2C` | `org.wpilib.hardware.bus.I2C` |
| CAN bus id `int` for REV / pneumatics | `org.wpilib.hardware.bus.CANPort` (for example `CANPort.CAN_D0`) |
| `wpilibj.util.Color` | `org.wpilib.util.Color` |
| `wpilibj.Alert` | `org.wpilib.util.Alert` (`Alert.Level`) |
| `units.measure.*` | `org.wpilib.units.measure.*` |
| `smartdashboard.Field2d` | `org.wpilib.smartdashboard.Field2d` (the class kept its old package) |

### Dashboard: no more `SmartDashboard` / `Sendable`

Full guide in `docs/MIGRATION-2027.md`. Short version:

- Read-only output → `TelemetryLoggable` + `logTo(TelemetryTable)`, registered once with `Log.publishTelemetry(path, obj)`.
- Values the dashboard edits → `org.wpilib.tunable.Tunables` (`addDouble`, `addBoolean`, `publish`) or a `ComplexTunable` with `publishTunable(TunableTable)`.
- Choosers → `Selectable<T>` (`addDefault` / `add` / `onChange`), published with `Tunables.publish(name, selectable)`.
- A dashboard button → a `TunableBoolean` plus `new Trigger(bool).onTrue(...)` (see `Log`'s constructor), or `Tunables.publish(name, command)`.

### Vendors

- CTRE Phoenix 6 is `26.70.0-alpha-2` (the 2027 alpha track despite the 26 number). Same `com.ctre.phoenix6` packages. `CANBus` objects come from `BaseMotorConfig.Canbus`.
- REVLib is the 2027 alpha (`com.revrobotics`). REV devices take a `CANPort`, not a CAN bus name.
- No PathPlanner, Choreo, AdvantageKit or PhotonVision here. Don't add a vendordep without asking: it must have a 2027 alpha build.

### Before you write a WPILib call

1. Is it already used in this repo? Copy that usage.
2. If not, ask frc-mcp (it reads `build.gradle` and knows the repo is 2027).
3. Still unsure → say so in the reply and leave a `// TODO: verify on alpha-7` comment. Never present an unverified 2027 signature as fact.

### Commands v2 in alpha-7

This repo uses **Commands v2** (`vendordeps/CommandsV2.json`, package `org.wpilib.command2`). 2027 also ships Commands v3 with a different API (coroutines, OpModes); the two can't be used together, so don't copy v3 examples. Everything below was checked against the alpha-7 source of `Command`, `Commands`, `Subsystem`, `Trigger` and `CommandScheduler`.

**`Command` has no `schedule()` method in 2027.** Use `CommandScheduler.getInstance().schedule(cmd)`.

#### Composition: when does it end?

| Method | Group type | Ends when |
|---|---|---|
| `a.andThen(b)` / `Commands.sequence(a, b)` | `SequentialCommandGroup` | the **last** one ends, one after another |
| `a.alongWith(b)` / `Commands.parallel(a, b)` | `ParallelCommandGroup` | **all** of them end |
| `a.raceWith(b)` / `Commands.race(a, b)` | `ParallelRaceGroup` | **any one** ends; the rest are interrupted |
| `a.deadlineFor(b)` / `Commands.deadline(a, b)` | `ParallelDeadlineGroup` | **`a`** (the deadline) ends; the rest are interrupted |
| `a.withDeadline(d)` | `ParallelDeadlineGroup` | **`d`** ends (the argument is the deadline here, the opposite of `deadlineFor`) |
| `a.withTimeout(s)` | `ParallelRaceGroup` | `a` ends or `s` seconds pass |
| `a.until(cond)` | `ParallelRaceGroup` | `a` ends or `cond` becomes true |
| `a.onlyWhile(cond)` | `ParallelRaceGroup` | `a` ends or `cond` becomes false |
| `a.repeatedly()` | `RepeatCommand` | never (restarts `a` each time it ends) |

Other decorators: `beforeStarting(...)`, `unless(cond)` / `onlyIf(cond)` (checked once at start), `ignoringDisable(true)`, `finallyDo(...)`, `handleInterrupt(...)`, `withName(...)`, `asProxy()`.

Once a command is put in a group it can't be scheduled on its own or put in another group. Create a new instance each time.

#### Factories: which ones never end on their own

Available as `Commands.xxx(..., requirements)` and as `subsystem.xxx(...)` (which adds the subsystem as a requirement).

| Factory | Behavior |
|---|---|
| `runOnce(action)` | runs once, ends right away |
| `run(action)` | every loop, **never ends** |
| `runEnd(run, end)` | every loop, `end` when interrupted, **never ends** |
| `startEnd(start, end)` | `start` once, `end` when interrupted, **never ends** |
| `startRun(start, run)` | `start` once, then `run` every loop, **never ends** |
| `idle()` | does nothing, **never ends** (holds the requirement) |
| `Commands.waitSeconds(s)`, `waitUntil(cond)` | ends after `s` seconds / when `cond` is true |
| `Commands.either(a, b, cond)`, `select(map, key)`, `defer(supplier, reqs)` | picks a command when scheduled |

A command that never ends must get an end condition (`until`, `withTimeout`, a deadline) before it goes inside a sequence, or the sequence stalls there.

#### Triggers (`org.wpilib.command2.button.Trigger`)

`onTrue`, `onFalse`, `onChange`, `whileTrue` (cancels on release), `whileFalse`, `toggleOnTrue`, `toggleOnFalse`; combine with `and`, `or`, `negate`, `debounce(seconds)`, `multiPress(count, windowSeconds)`.

## Known issues: check before relying on these

- The log system is being rewritten on the `log-infrastructure` branch (alpha-8, new `Log`, `LogTable`, `Tuning`, `Alerts`, tests). `logging.md` describes `main`. When that branch merges, update `logging.md` and this section.
- `Chassis` and `vision` depend on each other: `Chassis` calls `Vision.getInstance()`, and `Vision`/`Camera` call `Chassis.getInstance()`. Don't add more `getInstance()` calls inside the library; pass `Supplier`s instead.
- `Chassis` uses WPILib's `SwerveDrivePoseEstimator`. `odometry/DemaciaPoseEstimator` is not used by anything.
- `Log.removeInComp()` exists but nothing calls it, so `*_NOT_IN_COMP` entries are never removed.
- `withDetectStallInMotor(...)` stores thresholds that nothing reads.
- Unconfirmed: `DemaciaKinematics` may report forward speed while spinning in place (it adds the module steer angle when converting module states to chassis velocities). Test on the robot: spin in place and check the reported linear speed is zero.
- Two `Sysid` classes exist: `first.demacia.sysid.Sysid` (desktop analysis, `SysidApp`) and `first.demacia.utils.sysid.Sysid` (on-robot, used by `SysidCommand`).

## Tools

- **frc-mcp** (`frc` in `.mcp.json` for Claude Code and in `.codex/config.toml` for Codex): WPILib/vendor docs for the season this repo targets. Use it for any WPILib, Phoenix 6 or REVLib signature you are not sure of, and its migrate tool when porting 2026 code. Prefer it over memory and over web search.
- **codebase-memory-mcp** (`codebase-memory` in the same two files): a graph of this repo. Use it for structural questions (who calls X, what breaks if Y changes, call chains) before grepping: `search_graph`, `trace_path`, `get_code_snippet`, `get_architecture`. If the project isn't indexed yet, run `index_repository` on the repo root. Call resolution is by name, so `getInstance` or `periodic` match many classes; confirm surprising edges in the source.
- **Mermaid**: diagrams in `docs/` are Mermaid (GitHub renders them, and VS Code does with the Markdown Mermaid extension). In chat replies use plain-text diagrams instead, for readability in either IDE chat panel.
- Install steps for all of these on Windows: `docs/ai/SETUP-WINDOWS.md`.
