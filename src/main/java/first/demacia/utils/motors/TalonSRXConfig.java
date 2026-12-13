// package first.demacia.utils.motors;

// /**
//  * * Configuration class specifically for TalonSRX motors (Phoenix 5).
//  * Extends the base configuration to support SRX-specific parameters.
//  */
// public class TalonSRXConfig extends BaseMotorConfig<TalonSRXConfig> {

//     /**
//      * * Creates a new Talon SRX Configuration.
//      * 
//      * @param id   The CAN bus ID of the motor
//      * @param name The name of the motor for logging and dashboard
//      */
//     public TalonSRXConfig(String name, int id) {
//         super(name, id);
//         motorClass = MotorControllerType.TalonSRX;
//     }
// }