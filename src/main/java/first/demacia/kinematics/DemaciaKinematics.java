// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package first.demacia.kinematics;

import org.wpilib.math.util.MathUtil;
import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.geometry.Translation2d;
import org.wpilib.math.kinematics.ChassisVelocities;
import org.wpilib.math.kinematics.SwerveModuleVelocity;

import static first.demacia.kinematics.KinematicsConstants.*;

/** Add your docs here. */
public class DemaciaKinematics {

    private SwerveModuleVelocity[] swerveStates = new SwerveModuleVelocity[4];
    private Pose2d startRobotPosition;
    private Translation2d[] modulePositionOnTheRobot;
    private SwerveModuleVelocity[] lastStates = new SwerveModuleVelocity[4];

    public DemaciaKinematics(Translation2d... modulePositionOnTheRobot) {
        this.startRobotPosition = Pose2d.ZERO;
        this.modulePositionOnTheRobot = modulePositionOnTheRobot;
        for (int i = 0; i < 4; i++) {
            swerveStates[i] = new SwerveModuleVelocity();
            lastStates[i] = new SwerveModuleVelocity();
        }

    }

    // public SwerveModuleVelocity[] udiTest(ChassisVelocities wantedSpeeds, ChassisVelocities
    // currentSpeeds) {
    // if(Math.abs(wantedSpeeds.vx) < 0.05 &&
    // Math.abs(wantedSpeeds.vy) < 0.05 &&
    // Math.abs(wantedSpeeds.omega)>0.01){
    // SwerveModuleVelocity[] rotationStates = new SwerveModuleVelocity[4];
    // for(int i = 0; i < 4; i++){
    // rotationStates[i] = new SwerveModuleVelocity(wantedSpeeds.omega
    // * modulePositionOnTheRobot[i].getNorm(),
    // modulePositionOnTheRobot[i].getAngle().plus(Rotation2d.kCW_90deg));
    // }
    // return rotationStates;
    // }

    // if(KinematicsUtilities.isInRange(currentSpeeds, 0.03) &&
    // KinematicsUtilities.isInRange(wantedSpeeds, 0.03)){
    // for (SwerveModuleVelocity swerveModuleState : lastStates) {
    // swerveModuleState.velocity = 0;
    // };
    // return lastStates;
    // }
    // swerveStates = toSwerveModuleStates(wantedSpeeds);
    // lastStates = swerveStates;
    // return swerveStates;
    // }

    /**
     * transforms from chassis speeds to swerve module states (speeds in field
     * relative)
     * 
     * @param fieldRelWantedSpeeds  in field relative speeds
     * @param fieldRelCurrentSpeeds in field relative speeds
     * @param currentGyroAngle      in Rotation2d
     * 
     */
    public SwerveModuleVelocity[] toSwerveModuleStatesWithLimit(ChassisVelocities fieldRelWantedSpeeds,
            ChassisVelocities fieldRelCurrentSpeeds, Rotation2d currentGyroAngle) {

        ChassisVelocities limitedWantedVel = limitVelocities(fieldRelWantedSpeeds, fieldRelCurrentSpeeds);
        limitedWantedVel = limitedWantedVel.toRobotRelative(currentGyroAngle);
        swerveStates = toSwerveModuleStates(limitedWantedVel);
        return swerveStates;
    }

    private ChassisVelocities chassisFromRest(double currentV, double wantedV, ChassisVelocities wantedSpeeds) {

        if (wantedV < MIN_VELOCITY) { // target is standing
            return new ChassisVelocities(0, 0, wantedSpeeds.omega);
        } else { // target is moving
            // we are moving to the required heading and accelerating, no radial limit
            double ratio = Math.clamp(wantedV, currentV, currentV + MAX_DELTA_V) / wantedV;
            return new ChassisVelocities(wantedSpeeds.vx * ratio, wantedSpeeds.vy * ratio,
                    wantedSpeeds.omega);
        }
    }

    private double optimizeAngleChange(double alpha) {
        return alpha > MIN_REVERSE_ANGLE ? alpha - Math.PI : alpha + Math.PI;

    }

    private ChassisVelocities limitVelocities(ChassisVelocities wantedSpeeds, ChassisVelocities currentSpeeds) {
        double currentVelocity = Math.hypot(currentSpeeds.vx, currentSpeeds.vy);
        double wantedVelocity = Math.hypot(wantedSpeeds.vx, wantedSpeeds.vy);

        if (currentVelocity < MIN_VELOCITY) { // we are standing
            return chassisFromRest(currentVelocity, wantedVelocity, wantedSpeeds);
        }

        if (wantedVelocity < MIN_VELOCITY) { // target is stop
            // just deaccelrate to stop
            double ratio = Math.max(currentVelocity - MAX_DELTA_V, wantedVelocity) / currentVelocity;
            return new ChassisVelocities(currentSpeeds.vx * ratio, currentSpeeds.vy * ratio,
                    wantedSpeeds.omega);
        }
        // we are moving and target is moving
        double currentVelocityHeading = Math.atan2(currentSpeeds.vy, currentSpeeds.vx);
        double targetVelocityHeading = Math.atan2(wantedSpeeds.vy, wantedSpeeds.vx);
        double velocityHeadingDiff = MathUtil.angleModulus(targetVelocityHeading - currentVelocityHeading);
        double targetVelocity = wantedVelocity;

        if (Math.abs(velocityHeadingDiff) < MAX_FAST_TURN_ANGLE) { // small heading change
            // accelerate to target v
            targetVelocity = Math.clamp(targetVelocity, currentVelocity - MAX_DELTA_V, currentVelocity + MAX_DELTA_V);
        } else if (Math.abs(velocityHeadingDiff) > MIN_REVERSE_ANGLE) { // optimization - deaccdelerate and turn the other way

            targetVelocity = currentVelocity - MAX_DELTA_V;
            velocityHeadingDiff = optimizeAngleChange(velocityHeadingDiff);

        } else {
            targetVelocity = Math.clamp(Math.min(MAX_ROTATION_VELOCITY, targetVelocity), currentVelocity - MAX_DELTA_V, currentVelocity + MAX_DELTA_V);
        }

        if (targetVelocity < MIN_VELOCITY) {
            return new ChassisVelocities(0, 0, wantedSpeeds.omega);
        }
        // calculate the maximum heading change using the target velocity and allowed
        // radial acceleration
        double maxAngleChange = (MAX_RADIAL_ACCEL / targetVelocity) * CYCLE_DT;
        // set the target angle
        velocityHeadingDiff = Math.clamp(velocityHeadingDiff, -maxAngleChange, maxAngleChange);
        targetVelocityHeading = currentVelocityHeading + velocityHeadingDiff;

        // return the speeds - using target velocity and target angle
        return new ChassisVelocities(targetVelocity * Math.cos(targetVelocityHeading), targetVelocity * Math.sin(targetVelocityHeading),
                wantedSpeeds.omega);
    }

    public ChassisVelocities toChassisSpeeds(SwerveModuleVelocity[] swerveStates, double omegaFromGyro) {
        double sumVx = 0;
        double sumVy = 0;

        for (int i = 0; i < 4; i++) {
            double angleFromCenter = modulePositionOnTheRobot[i].getAngle().orElse(Rotation2d.ZERO).getRadians();
            double distanceFromCenter = modulePositionOnTheRobot[i].getNorm();
            double currentAngle = swerveStates[i].angle.getRadians();
            double moduleVx = swerveStates[i].velocity * Math.cos(currentAngle);
            double moduleVy = swerveStates[i].velocity * Math.sin(currentAngle);

            double chassisVx = moduleVx - (omegaFromGyro * distanceFromCenter
                    * Math.sin(currentAngle + (omegaFromGyro * 0.02) + angleFromCenter));
            double chassisVy = moduleVy + (omegaFromGyro * distanceFromCenter
                    * Math.cos(currentAngle + (omegaFromGyro * 0.02) + angleFromCenter));

            sumVx += chassisVx;
            sumVy += chassisVy;
        }
        return new ChassisVelocities(sumVx / 4.0, sumVy / 4.0, omegaFromGyro);
    }

    public SwerveModuleVelocity[] toSwerveModuleStates(ChassisVelocities wantedSpeeds) {

        double omega = wantedSpeeds.omega;

        for (int i = 0; i < 4; i++) {
            double moduleAngleFromCenter = modulePositionOnTheRobot[i].getAngle().orElse(Rotation2d.ZERO).getRadians();
            double moduleCurrentAngle = startRobotPosition.getRotation().getRadians();
            Translation2d velocityVector = new Translation2d(
                    wantedSpeeds.vx + omega * modulePositionOnTheRobot[i].getNorm()
                            * Math.sin(moduleCurrentAngle + omega * 0.02 + moduleAngleFromCenter),
                    wantedSpeeds.vy - omega * modulePositionOnTheRobot[i].getNorm()
                            * Math.cos(moduleCurrentAngle + omega * 0.02 + moduleAngleFromCenter));
            swerveStates[i] = new SwerveModuleVelocity(velocityVector.getNorm(), new Rotation2d(
                    KinematicsUtilities.getAngleFromVector(velocityVector.getX(), velocityVector.getY())));
        }

        swerveStates = factorModuleVelocities(swerveStates);
        return swerveStates;
    }

    private SwerveModuleVelocity[] factorModuleVelocities(SwerveModuleVelocity[] swerveStates) {
        double maxVelocityCalculated = 0;
        for (int i = 0; i < swerveStates.length; i++) {
            double cur = Math.abs(swerveStates[i].velocity);
            if (cur == 0)
                return swerveStates;
            if (cur > maxVelocityCalculated)
                maxVelocityCalculated = cur;
        }
        double factor = MAX_ALLOWED_MODULE_VELOCITY / maxVelocityCalculated;

        if (factor >= 1)
            return swerveStates;

        for (SwerveModuleVelocity state : swerveStates) {
            state.velocity = state.velocity * factor;
        }
        return swerveStates;

    }

}