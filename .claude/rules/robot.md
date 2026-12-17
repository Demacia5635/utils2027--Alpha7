---
paths:
  - "src/main/java/first/robot/**"
---

# Test robot (`first/robot`)

This repo is a library port, so `first.robot` is only a test bench for it.

- `Main.java`: entry point. Don't touch it.
- `Robot.java` (`TimedRobot`): `robotPeriodic()` runs `CommandScheduler.getInstance().run()`. The constructor's chassis and motor setup is commented out; uncomment only what you are testing, and don't commit a robot that needs hardware you don't have in sim.
- 2027 mode methods: `utilityInit()` / `utilityPeriodic()` replace `testInit()` / `testPeriodic()`.
- Controllers are `org.wpilib.driverstation.Gamepad`.
- `chassis/RobotChassisConstants.java`: the full `ChassisConfig` (CAN IDs, gear ratios, PID, offsets). Confirm which physical robot it matches before changing values.

## Conventions for real season code (when it starts)

- One package per mechanism, in the team's 2026 style: `first/robot/<name>/` with `<Name>Constants.java` (state enum inside), `subsystems/<Name>Subsystem.java` (singleton `SubsystemBase`) and `commands/`. `/new-mechanism` has the template. Use `StateBaseMechanism` only when asked.
- Subsystems are singletons (`getInstance()`), as in the 2026 code. Get them here and pass them into command constructors.
