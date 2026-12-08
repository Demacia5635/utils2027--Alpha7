package first.demacia.RobotPose.Vision.visionConfigs;

import org.wpilib.math.util.Matrix;
import org.wpilib.math.util.geometry.Transform3d;
import org.wpilib.math.util.numbers.N1;
import org.wpilib.math.util.numbers.N3;

/**
 * Config for a {@link first.demacia.RobotPose.Vision.VisionTypes.LimelightTagCamera3d}. The
 * offset is sent to the Limelight at startup as its camera pose in robot space.
 */
public class LimelightTagCamera3dConfig extends BaseVisionSourceConfig {
    public LimelightTagCamera3dConfig(String name, Transform3d offset, Matrix<N3, N1> std) {
        super(name, offset, std);
        visionSourceType = VisionSourceType.Limelight3d;
    }
}
