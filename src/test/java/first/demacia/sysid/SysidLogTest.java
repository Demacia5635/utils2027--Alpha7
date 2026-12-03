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

/** The laptop SysId (SysidApp) on a log read the way SysidApp reads it. */
class SysidLogTest {
  @TempDir Path dir;

  private Sysid.BucketResult analyze(boolean grouped) throws Exception {
    File file = dir.resolve("sysid.wpilog").toFile();
    SysidRunLog.write(file, grouped);

    // The same filter SysidApp uses
    Map<String, List<LogReader.Entry>> groups =
        LogReader.getGroups(file, info -> info.name().startsWith("Telemetry/motors/"));
    Sysid.BucketResult result = Sysid.getResult(groups).get("Telemetry/motors/arm");

    assertNotNull(result, "no result for the motor; groups: " + groups.keySet());
    System.out.printf("%s: kS=%.4f kV=%.4f kA=%.4f points=%d%n",
        grouped ? "grouped" : "per value", result.ks, result.kv, result.ka, result.points);
    return result;
  }

  private static void assertFindsTheMotor(Sysid.BucketResult result) {
    assertEquals(SysidRunLog.KS, result.ks, 0.05 * SysidRunLog.KS + 0.02, "kS");
    assertEquals(SysidRunLog.KV, result.kv, 0.05 * SysidRunLog.KV, "kV");
    assertEquals(SysidRunLog.KA, result.ka, 0.10 * SysidRunLog.KA, "kA");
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
