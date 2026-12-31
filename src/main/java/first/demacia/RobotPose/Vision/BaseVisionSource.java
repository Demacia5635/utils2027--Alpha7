package first.demacia.RobotPose.Vision;

import org.wpilib.math.linalg.Matrix;
import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Transform3d;
import org.wpilib.math.numbers.N1;
import org.wpilib.math.numbers.N3;
import org.wpilib.smartdashboard.Field2d;
import first.demacia.RobotPose.Vision.visionConfigs.BaseVisionSourceConfig;
import first.demacia.utils.elastic.ElasticGenerator;
import first.demacia.utils.log.Log;
import first.demacia.utils.log.LogTable;
import first.demacia.utils.log.Loggable;

/**
 * Common base for every vision source: holds the config values and sets up the dashboard
 * entries ({@code vision/<name>}, {@code vision/<name>/field}, and the Elastic layout).
 */
public abstract class BaseVisionSource implements VisionSource, Loggable {
    /** Name from the config. */
    protected final String name;
    /** Where the device is mounted relative to the robot center (robot to device). */
    protected Transform3d offset;
    /** Base measurement std devs from the config (x meters, y meters, theta radians). */
    protected Matrix<N3, N1> std;

    /** Robot pose from the newest frame (heading copied from the estimate). */
    protected Pose2d pose;

    private Field2d field;

    /** Copies the config and registers this source with Log and Elastic. */
    public BaseVisionSource(BaseVisionSourceConfig config) {
        name = config.name;
        offset = config.offset;
        std = config.std;
        field = new Field2d();
        pose = Pose2d.ZERO;

        addLog();
        ElasticGenerator.getInstance().registerVisionSource(this);
        Log.putData("vision/" + name, this);
    }

    /** Puts dashboard entries. Subclasses can override to add their own (call super). */
    protected void addLog() {
        Log.putData("vision/" + name + "/field", field);
    }

    public String getName() {
        return name;
    }

    @Override
    public void periodic() {
        field.setRobotPose(pose);
    }

    @Override
    public void log(LogTable table) {
        table.put("is Connected", isConnected());
    }
}
