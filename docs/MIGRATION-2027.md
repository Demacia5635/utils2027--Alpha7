# Dashboard migration to WPILib 2027 (alpha-8)

In 2027, `SmartDashboard`, `Sendable`, `SendableBuilder`, `SendableRegistry` and `SendableChooser` were removed. They are replaced by two APIs:

- **Telemetry** (`org.wpilib.telemetry`) publishes read-only values.
- **Tunables** (`org.wpilib.tunable`) handles editable values, commands, fields and choosers.

Both use `/Log` in NetworkTables. Pass relative paths to `Log`. For example, `Log.putData("chassis/gyro angle", this::getAngle)` appears at `/Log/chassis/gyro angle`. The recorded file keeps its existing `Telemetry/...` and `Tunables/...` entries.

## Conventions in this library

| 2026 | 2027 |
| --- | --- |
| `implements Sendable` with read-only properties | `implements Loggable` with `log(LogTable table)` |
| `builder.setSmartDashboardType("X")` | Override `logType()` |
| `SmartDashboard.putData(name, sendable)` | `Log.putData(name, loggable)` |
| `builder.addDoubleProperty(key, getter, setter)` | `Log.putData(path, getter, setter)` |
| `SmartDashboard.putData(name, command)` | `Log.putData(name, command)` |
| `SendableChooser<T>` | `Chooser<T> chooser = Log.chooser(name)` with `addDefault` and `add` |
| `SmartDashboard.putData(name, field2d)` | `Log.putData(name, field2d)` |

Register sensors and motors once. `Log.periodic()` refreshes each registered `Loggable`. When simulation makes a sensor value editable, register the tunable before the first telemetry write so only the tunable publishes that topic.

### Elastic layout

Use `/Log/elastic/Generate Layout` to rebuild `Generated_Elastic_Layout.json`, then import the updated layout in Elastic. The saved path appears at `/Log/elastic/Status`. The generator serves the file on port 5800. Simulation writes to `src/main/deploy` and SystemCore writes to `/home/systemcore/elastic_layouts`.

Use an Elastic version with `Selectable` support. `Log.chooser` publishes the native chooser under `/Log` without WPILib's legacy chooser mirror. Elastic pop-ups still use the protocol topic `/Elastic/RobotNotifications` when an alert is sent.

## References

- [Telemetry design and migration guide](https://github.com/wpilibsuite/allwpilib/blob/v2027.0.0-alpha-7/telemetry/doc/telemetry.md)
- [Tunables design and migration guide](https://github.com/wpilibsuite/allwpilib/blob/v2027.0.0-alpha-7/tunables/doc/tunables.md)
- [New for 2027](https://docs.wpilib.org/en/latest/docs/yearly-overview/yearly-changelog.html)
