// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package first.demacia.utils.chassis;

import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.geometry.Translation2d;
import org.wpilib.math.kinematics.ChassisVelocities;
import org.wpilib.math.kinematics.SwerveModulePosition;
import org.wpilib.math.kinematics.SwerveModuleVelocity;
import org.wpilib.framework.RobotBase;
import org.wpilib.system.Timer;
import org.wpilib.command2.InstantCommand;
import org.wpilib.command2.SubsystemBase;
import first.demacia.RobotPose.RobotPose;
import first.demacia.kinematics.DemaciaKinematics;
import first.demacia.utils.log.Log;
import first.demacia.utils.sensors.Cancoder;
import first.demacia.utils.sensors.Pigeon;

public class Chassis extends SubsystemBase {

    private static Chassis instance;

    public static void initialize(ChassisConfig chassisConfig) {
        if (instance == null)
            instance = new Chassis(chassisConfig);
    }

    public static Chassis getInstance() {
        return instance;
    }

    private final ChassisConfig chassisConfig;

    public SwerveModule[] modules;
    public Pigeon gyro;
    
    private DemaciaKinematics demaciaKinematics;

    private ChassisVelocities lastSpeedsFieldRel = new ChassisVelocities();
    private double lastAccelTime = Timer.getTimestamp();

    private double lastOmega = 0;
    private double lastOmegaTime = Timer.getTimestamp();

    private Rotation2d[] lastAngles;

    private Chassis(ChassisConfig chassisConfig) {
        setName(getName());

        this.chassisConfig = chassisConfig;
        modules = new SwerveModule[4];
        Translation2d[] modulePositions = new Translation2d[4];
        for (int i = 0; i < 4; i++) {
            modules[i] = new SwerveModule(chassisConfig.swerveModuleConfig[i]);
            modulePositions[i] = chassisConfig.swerveModuleConfig[i].position;
            if (modulePositions[i].getNorm() == 0) {
                Log.alert(getName() + " module location on the robot is 0");
            }

            if (chassisConfig.swerveModuleConfig[i].steerOffset == 0) {
                Log.alert(getName() + " steer offset is 0");
            }
        }
        lastAngles = new Rotation2d[4];
        for (int i = 0; i < lastAngles.length; i++) {
            lastAngles[i] = new Rotation2d(modules[i].getSteerAngle());
        }
        gyro = new Pigeon(chassisConfig.pigeonConfig);

        demaciaKinematics = new DemaciaKinematics(modulePositions);

        addLog();
    }

    public void addLog() {
        Log.putData("chassis/gyro angle", () -> getGyroAngle().getDegrees());

        Log.putData("chassis/set coast",
                new InstantCommand(() -> setNeutralMode(false)).ignoringDisable(true));
        Log.putData("chassis/set brake",
                new InstantCommand(() -> setNeutralMode(true)).ignoringDisable(true));
        Log.putData("chassis/reset moduls", new InstantCommand(()-> resetMudolse()).ignoringDisable(true));
    }

    public void checkElectronics() {
        for (SwerveModule module : modules) {
            module.checkElectronics();
        }
    }

    public void setNeutralMode(boolean isBrake) {
        for (SwerveModule module : modules) {
            module.setNeutralMode(isBrake);
        }
    }

    public ChassisConfig getConfig() {
        return chassisConfig;
    }

    public void resetMudolse(){
        for (int i = 0; i < modules.length; i++) {
            modules[i].resetModule();
        }
    }

    public Cancoder[] getCancoders() {
        Cancoder[] cancoders = new Cancoder[modules.length];
        for (int i = 0; i < modules.length; i++) {
            cancoders[i] = modules[i].getCancoder();
        }
        return cancoders;
    }

    public Rotation2d getGyroAngle() {
        return gyro.getGyroAngle();
    }

    public double getGyroAngularVelocity() {
        return gyro.getZVelocity();
    }

    public void setGyroYaw(Rotation2d angle) {
        if (angle != null) {
            gyro.setYaw(angle.getDegrees());
        }
    }

    public void stop() {
        for (SwerveModule i : modules) {
            i.stop();
        }
    }

    public void setSteerPower(double pow, int id) {
        modules[id].setSteerPower(pow);
    }

    public double getSteerVelocity(int id) {
        return modules[id].getSteerVel();
    }

    public double getSteerAcceleration(int id) {
        return modules[id].getSteerAccel();
    }

    public void setSteerPositions(double position) {
        setSteerPositions(new double[]{position, position, position, position});
    }

    public void setDrivePower(double pow, int id) {
        modules[id].setDrivePower(pow);
    }

    public void setDrivePower(double pow) {
        for (int i = 0; i < 4; i++)
            setDrivePower(pow, i);
    }

    public void setDriveVelocities(double[] velocities) {
        for (int i = 0; i < velocities.length; i++) {
            modules[i].setDriveVelocity(velocities[i]);
        }
    }

    public void setSpeedsRobotRel(ChassisVelocities robotRelSpeeds) {
        boolean isStopped = Math.abs(robotRelSpeeds.vx) < 0.01 &&
            Math.abs(robotRelSpeeds.vy) < 0.01 &&
            Math.abs(robotRelSpeeds.omega) < 0.01;

        SwerveModuleVelocity[] states = new SwerveModuleVelocity[4];
        if (isStopped) {
            for (int i = 0; i < states.length; i++) {
                states[i] = new SwerveModuleVelocity(0, lastAngles[i]);
            }
        } else {
            states = demaciaKinematics.toSwerveModuleStates(robotRelSpeeds);

            for (int i = 0; i < lastAngles.length; i++) {
                lastAngles[i] = states[i].angle;
            }
        }
        setModuleStates(states);

        if (RobotBase.isSimulation()) {
            gyro.getSimState().addYaw(Math.toDegrees(robotRelSpeeds.omega * 0.02));
        }
    }

    public void setSpeedsFieldRel(ChassisVelocities fieldRelSpeeds) {
        setSpeedsRobotRel(fieldRelSpeeds.toRobotRelative(getGyroAngle()));
    }

    public void setSteerPositions(double[] positions) {
        for (int i = 0; i < positions.length; i++) {
            modules[i].setSteerPosition(positions[i]);
        }
    }

    public void setModuleStates(SwerveModuleVelocity[] states) {
        for (int i = 0; i < states.length; i++) {
            modules[i].setState(states[i]);
        }
    }

    public double getMaxDriveVelocity() {
        return chassisConfig.maxDriveVelocity;
    }

    public double getMaxRotationalVelocity() {
        return chassisConfig.maxRotationalVelocity;
    }

    public Translation2d getVelocityAsVector() {
        return new Translation2d(
                getChassisSpeedsFieldRel().vx,
                getChassisSpeedsFieldRel().vy);
    }

    public ChassisVelocities getSpeedsRobotRel() {
        return getChassisSpeedsFieldRel().toRobotRelative(getGyroAngle());
    }

    /**
     * Returns linear acceleration [ax, ay] in m/s² (field-relative)
     * and angular acceleration [alpha] in rad/s², derived from velocity delta.
     */
    public double[] getAcceleration() {
        double now = Timer.getTimestamp();
        double dt = now - lastAccelTime;

        ChassisVelocities currentSpeedsFieldRel = getChassisSpeedsFieldRel();

        double ax = (currentSpeedsFieldRel.vx - lastSpeedsFieldRel.vx) / dt;
        double ay = (currentSpeedsFieldRel.vy - lastSpeedsFieldRel.vy) / dt;
        double aOmga = (currentSpeedsFieldRel.omega - lastSpeedsFieldRel.omega) / dt;

        lastSpeedsFieldRel = currentSpeedsFieldRel;
        lastAccelTime = now;

        return new double[]{ax, ay, aOmga};
    }

    /**
     * Returns angular acceleration (alpha) in rad/s² from the gyro.
     */
    public double getAngularAcceleration() {
        double now = Timer.getTimestamp();
        double dt = now - lastOmegaTime;

        double currentOmega = getGyroAngularVelocity();
        double alpha = (currentOmega - lastOmega) / dt;

        lastOmega = currentOmega;
        lastOmegaTime = now;

        return alpha;
    }

    public ChassisVelocities getChassisSpeedsRobotRel() {
        return demaciaKinematics.toChassisSpeeds(
                getModuleStates(),
                getGyroAngularVelocity());
    }

    public ChassisVelocities getChassisSpeedsFieldRel() {
        return getChassisSpeedsRobotRel().toFieldRelative(getGyroAngle());
    }

    public Translation2d getChassisSpeedsVector() {
        ChassisVelocities s = getChassisSpeedsFieldRel();
        return new Translation2d(s.vx, s.vy);
    }

    public SwerveModulePosition[] getModulePositions() {
        SwerveModulePosition[] res = new SwerveModulePosition[modules.length];
        for (int i = 0; i < modules.length; i++) {
            res[i] = modules[i].getModulePosition();
        }
        return res;
    }

    public Translation2d[] getModuleLocations() {
        Translation2d[] res = new Translation2d[modules.length];
        for (int i = 0; i < modules.length; i++) {
            res[i] = chassisConfig.swerveModuleConfig[i].position;
        }
        return res;
    }

    public SwerveModuleVelocity[] getModuleStates() {
        SwerveModuleVelocity[] res = new SwerveModuleVelocity[modules.length];
        for (int i = 0; i < modules.length; i++) {
            res[i] = modules[i].getState();
        }
        return res;
    }

    @Override
    public void periodic() {
        if (RobotPose.getInstance() != null) {
            RobotPose.getInstance().periodic();
        }
    }
}