---
name: port-from-2026
description: Port a class, feature or mechanism from the 2026 code (DemaciaCode, RobotC2026, Season2026; frc.*, WPILib 2026) into this 2027 alpha repo (first.*). Use when the user asks to bring over, migrate or convert 2026 code.
argument-hint: <file or feature, e.g. utils/controller/CommandController.java>
---

# Port from 2026

Sources: `Demacia5635/DemaciaCode` (2026 library, `frc.demacia` → `first.demacia`), and `Demacia5635/RobotC2026` / `Demacia5635/Season2026` (robot mechanisms, `frc.robot.<mech>` → `first.robot.<mech>`). Keep the team's structure and names (`<Mech>Constants`, `subsystems/`, `commands/`, singleton `getInstance()`, state enum, `checkElectronics`): change the API, not the style.

## Steps

1. Get the 2026 file. If the user didn't paste it, ask for the path, or read it from a local clone of DemaciaCode if one exists next to this repo.
2. Check whether the target already exists here (codebase-memory `search_graph`, or search `src/main/java/first`). Many files were already ported and changed since; merge, don't overwrite.
3. Convert:
   - package `frc.demacia...` → `first.demacia...`; `frc.robot` → `first.robot`.
   - every `edu.wpi.first...` import → its `org.wpilib...` equivalent from the Packages table in the WPILib 2027 section of `AGENTS.md`. For anything not in that table, use frc-mcp (its migrate tool if available) and confirm the class exists in alpha-7.
   - `Sendable` / `SmartDashboard` / `SendableChooser` → Telemetry / Tunables / `Selectable` per `docs/MIGRATION-2027.md`.
   - Config constructors → the 2027 argument order in `hardware.md`.
   - `ChassisSpeeds` → `ChassisVelocities`, `SwerveModuleState` → `SwerveModuleVelocity`, `XboxController`/`CommandController` → `Gamepad`.
   - The team's own 2026 patterns:

     | 2026 | 2027 |
     |---|---|
     | `LogManager.log("...")` | `Log.log("...")` |
     | `SmartDashboard.putData("X", this)` + read-only `initSendable` | `Log.publishTelemetry("X", this)` + `@Override logTo(TelemetryTable table) { super.logTo(table); table.log(...); }` |
     | `builder.addDoubleProperty(name, getter, setter)` | `Tunables.publishDouble("X/name", getter, setter)` in the constructor (`publishBoolean` for booleans) |
     | `SmartDashboard.putData("X/set brake", new InstantCommand(...))` | `Tunables.publish("X/set brake", new InstantCommand(...).ignoringDisable(true))` |
     | `SendableChooser` (`addOption`) | `Selectable` (`add`), `Tunables.publish(name, chooser)` |
     | `CommandController` (`getLeftY()`, `controller.a()`) | `Gamepad` (`getLeftY()`, `new Trigger(controller::getFaceDownButton)`) |
     | `new TalonFXConfig(ID, CANBUS, NAME)` | `new TalonFXConfig(NAME, ID, CANBUS)` |
     | `withPID(kP, kI, kD, kS, kV, kA, kG)` | 9 values: add `kSin, kV2` (0 if unused) |
     | `!limitSwitch.get()` | `limitSwitch.get()` (true when pressed) |
     | `new DigitalInput(7)` in a subsystem | `LimitSwitch` from a `LimitSwitchConfig` in the constants |
     | `motor.configSoftwareLimit(min, max)` | not in the 2027 wrappers: `MathUtil.clamp` the target |
4. Don't carry over 2026 game code (reef, hub, speaker...) into `first.demacia`.
5. Compile with `./gradlew compileJava` and fix only what the port broke.
6. Reply with: what was ported, every API that had no direct 2027 equivalent and what you chose instead, and anything left as `// TODO: verify on alpha-7`.

File or feature: $ARGUMENTS
