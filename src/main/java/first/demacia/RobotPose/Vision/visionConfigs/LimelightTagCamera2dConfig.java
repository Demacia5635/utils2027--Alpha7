package first.demacia.RobotPose.Vision.visionConfigs;

import org.wpilib.math.util.Matrix;
import org.wpilib.math.util.geometry.Transform3d;
import org.wpilib.math.util.numbers.N1;
import org.wpilib.math.util.numbers.N3;

/**
 * Config for a {@link first.demacia.RobotPose.Vision.VisionTypes.LimelightTagCamera2d}. The
 * offset's height, pitch and yaw are used in the distance math, so they have to be accurate.
 * Pitch is taken as positive = camera tilted up.
 */
public class LimelightTagCamera2dConfig extends BaseVisionSourceConfig {
    public LimelightTagCamera2dConfig(String name, Transform3d offset, Matrix<N3, N1> std) {
        super(name, offset, std);
        visionSourceType = VisionSourceType.Limelight2d;
    }
}
