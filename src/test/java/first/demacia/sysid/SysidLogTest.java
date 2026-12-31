package first.demacia.sysid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import first.demacia.utils.log.LogReader;
import first.demacia.utils.log.SysidRunLog;
import first.demacia.utils.motors.CloseLoopParam;

/** The laptop SysId (SysidApp) on a log read the way SysidApp reads it. */
class SysidLogTest {
  @TempDir Path dir;

  private CloseLoopParam analyze(boolean grouped) throws Exception {
    File file = dir.resolve("sysid.wpilog").toFile();
    SysidRunLog.write(file, grouped);

    Map<String, List<LogReader.Entry>> groups = LogReader.getGroups(file, Sysid::isMotorEntry);
    String motor = "Telemetry/motors/arm";
    assertNotNull(groups.get(motor), "missing motor in " + groups.keySet());
    Sysid analyzer = new Sysid(motor, groups.get(motor), new boolean[] {true, true, true, false, false, false});
    CloseLoopParam result = analyzer.getParams();
    assertNotNull(result, "no result for the motor");
    assertEquals(SysidRunLog.LOOPS, analyzer.getRawPoints(), "samples read");
    return result;
  }

  private static void assertFindsTheMotor(CloseLoopParam result) {
    assertEquals(SysidRunLog.KS, result.kS(), 0.05 * SysidRunLog.KS + 0.02, "kS");
    assertEquals(SysidRunLog.KV, result.kV(), 0.05 * SysidRunLog.KV, "kV");
    assertEquals(SysidRunLog.KA, result.kA(), 0.10 * SysidRunLog.KA, "kA");
  }

  @Test
  void findsTheMotorConstantsInAGroupedLog() throws Exception {
    assertFindsTheMotor(analyze(true));
  }

  @Test
  void findsTheMotorConstantsInAPerValueLog() throws Exception {
    assertFindsTheMotor(analyze(false));
  }
}
