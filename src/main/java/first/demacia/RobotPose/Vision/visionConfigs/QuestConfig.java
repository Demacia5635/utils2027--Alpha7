package first.demacia.RobotPose.Vision.visionConfigs;

import org.wpilib.math.util.Matrix;
import org.wpilib.math.util.geometry.Transform3d;
import org.wpilib.math.util.numbers.N1;
import org.wpilib.math.util.numbers.N3;

/**
 * Config for a {@link first.demacia.RobotPose.Vision.VisionTypes.Quest}. The offset is robot
 * center to headset. The name is only used for the dashboard.
 */
public class QuestConfig extends BaseVisionSourceConfig {
    public QuestConfig(String name, Transform3d offset, Matrix<N3, N1> std) {
        super(name, offset, std);
        visionSourceType = VisionSourceType.Quest;
    }
}
