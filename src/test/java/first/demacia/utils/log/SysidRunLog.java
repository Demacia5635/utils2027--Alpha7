package first.demacia.utils.log;

import java.io.File;
import java.io.IOException;

import org.wpilib.datalog.DataLogWriter;
import org.wpilib.networktables.NetworkTableInstance;
import org.wpilib.telemetry.Telemetry;
import org.wpilib.telemetry.TelemetryRegistry;

/**
 * Test helper: writes the log of a SysId run of a simulated motor named {@code arm}, through the same
 * backend the robot uses, so SysId can be tested on a real {@code .wpilog}.
 * <p>
 * The motor follows {@code V = KS sign(v) + KV v + KA a} exactly, so SysId should find these
 * constants. The run ramps the voltage up, holds a step, reverses, and ramps down, like a SysId test.
 * </p>
 */
public final class SysidRunLog {
  public static final double KS = 0.3;
  public static final double KV = 2.0;
  public static final double KA = 0.5;

  private static final double DT = 0.02;
  private static final int LOOPS = 500;

  private SysidRunLog() {}

  /**
   * Writes the run to a file.
   *
   * @param file The .wpilog file to write
   * @param grouped true for the grouped format motors use now; false for the earlier format, one
   *     entry per value with Position, Velocity, Acceleration and Voltage recorded every loop
   */
  public static void write(File file, boolean grouped) throws IOException {
    try (NetworkTableInstance inst = NetworkTableInstance.create();
        DataLogWriter writer = new DataLogWriter(file.toString())) {
      GroupPaths groupPaths = new GroupPaths();
      TelemetryRegistry.registerBackend("",
          LogBackend.create(inst, writer, new DebugPaths(), groupPaths, () -> false));
      LoggedValues values = new LoggedValues(new LogTable(Telemetry.getTable()), new DebugPaths(),
          groupPaths, s -> {}, () -> false);
      SimMotor motor = new SimMotor(grouped);
      values.add("motors/arm", motor, Log.Dashboard.ALWAYS);
      for (int i = 0; i < LOOPS; i++) {
        motor.step(voltage(i));
        values.update();
      }
      writer.flush();
      // The registry finishes its DataLog entries on reset, so it must run before the log closes
      TelemetryRegistry.reset();
    }
  }

  /** The voltage of loop i: ramp up, step forward, step backward, ramp down. */
  private static double voltage(int i) {
    if (i < 150) {
      return 6.0 * i / 150;
    } else if (i < 250) {
      return 4.0;
    } else if (i < 350) {
      return -4.0;
    }
    return -6.0 * (i - 350) / 150;
  }

  /** Writes the same values, under the same names, as BaseMotor.log. */
  private static final class SimMotor implements Loggable {
    private final boolean grouped;
    private double position;
    private double velocity;
    private double acceleration;
    private double voltage;

    SimMotor(boolean grouped) {
      this.grouped = grouped;
    }

    /** Advances by the previous loop's acceleration, then applies the new voltage. */
    void step(double volts) {
      double next = velocity + acceleration * DT;
      // Friction stops the motor at zero instead of pushing it backward
      velocity = Math.signum(next) == -Math.signum(velocity) ? 0 : next;
      position += velocity * DT;

      voltage = volts;
      if (velocity == 0 && Math.abs(volts) <= KS) {
        acceleration = 0;
        return;
      }
      double direction = velocity != 0 ? Math.signum(velocity) : Math.signum(volts);
      acceleration = (volts - KS * direction - KV * velocity) / KA;
    }

    @Override
    public void log(LogTable table) {
      table.put("Is Connected", true);
      table.put("CloseLoopError", 0.0);
      table.put("CloseLoopSP", 0.0);
      table.put("Position", position);
      table.put("Velocity", velocity);
      table.put("Acceleration", acceleration);
      table.put("Voltage", voltage);
      table.put("Current", 10.0);
      table.put("Value", 0.0);
      table.put("ControlMode", 2L);
      table.put("Wanted Value", voltage);
      if (!grouped) {
        table.recordEveryLoop("Position");
        table.recordEveryLoop("Velocity");
        table.recordEveryLoop("Acceleration");
        table.recordEveryLoop("Voltage");
      }
    }

    @Override
    public String logType() {
      return "Motor";
    }

    @Override
    public boolean groupInFile() {
      return grouped;
    }
  }
}
