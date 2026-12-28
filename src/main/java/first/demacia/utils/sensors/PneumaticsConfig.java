package first.demacia.utils.sensors;

import org.wpilib.hardware.bus.CANPort;
import org.wpilib.hardware.pneumatic.PneumaticsModuleType;

public class PneumaticsConfig {
    public final CANPort canbus;
    public final int module;
    public final PneumaticsModuleType moduleType;
    public final String name;


    public PneumaticsConfig(String name, int module, PneumaticsModuleType moduleType) {
        this(name, module, moduleType, CANPort.CAN_D0);
    }

    public PneumaticsConfig(String name, int module, PneumaticsModuleType moduleType, CANPort canbus) {
        this.canbus = canbus;
        this.module = module;
        this.moduleType = moduleType;
        this.name = name;
    }
}
