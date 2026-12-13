package first.demacia.utils.mechanisms;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.function.DoubleSupplier;

import first.demacia.utils.log.Chooser;
import first.demacia.utils.log.Log;
import first.demacia.utils.log.LogTable;
import first.demacia.utils.motors.MotorInterface;
import first.demacia.utils.sensors.SensorInterface;

/**
 * An extension of BaseMechanism that introduces the concept of States.
 * <p>
 * This class allows controlling the mechanism using a State Machine approach.
 * Each state defines a set of target values (e.g., positions or velocities) for the motors.
 * It includes a {@link SendableChooser} on the dashboard to manually switch states for testing.
 * </p>
 */
public class StateBaseMechanism<S extends StateBaseMechanism.MechanismState> extends BaseMechanism {
    protected class StateMotorNode extends MotorNode{
        public DoubleSupplier valueSupplier;

        public StateMotorNode(MotorInterface motor) {
            super(motor);
            valueSupplier = () -> getStateValue(index);
        }
    }

    @Override
    protected MotorNode createNode(MotorInterface motor) {
        return new StateMotorNode(motor);
    }

    /**
     * Interface representing a state of the mechanism.
     * Usually implemented by an Enum.
     */
    public interface MechanismState {
        /** @return The target values for the motors in this state */
        double[] getValues();
        /** @return The name of the state */
        String name();
    }

    /** Chooser for selecting states via the Dashboard */
     Chooser<MechanismState> stateChooser;
    
    /** The current active state */
    public MechanismState state;

    private Class<S> stateClass;
    
    /** * Default IDLE state.
     * Sets all motor targets to 0.
     */
    public final MechanismState IDLE_STATE = new MechanismState() {
        double[] idleValues = new double[motorsAmount];
        @Override 
        public double[] getValues() { 
            return idleValues; 
        }
        @Override
        public String name() {
            return "IDLE";
        }
    };

    /**
     * Special TESTING state.
     * Uses values from a specific 'Test Values' array that can be edited on the Dashboard.
     */
    public final MechanismState TESTING_STATE = new MechanismState() {
        @Override 
        public double[] getValues() { 
            return getTestValues(); 
        }
        @Override
        public String name() {
            return "TESTING";
        }
    };

    /** Stores the values used when in TESTING state */
    protected double[] testValues;

    /**
     * Constructs a new StateBaseMechanism.
     * @param name The name of the mechanism
     * @param motors Array of motors
     * @param sensors Array of sensors
     * @param enumClass The Enum class defining the mechanism's states
     */
    @SuppressWarnings("unchecked")
    public StateBaseMechanism(String name, MotorInterface[] motors, SensorInterface[] sensors){
        super(name, motors, sensors);
        testValues = new double[motorsAmount];
        
        Type genericSuperclass = getClass().getGenericSuperclass();
        
        if (genericSuperclass instanceof ParameterizedType) {
            ParameterizedType pt = (ParameterizedType) genericSuperclass;
            
            Class<S> enumClass = (Class<S>) pt.getActualTypeArguments()[0];

            stateClass = enumClass;
            
            addNT(enumClass);
        } else {
            throw new RuntimeException("StateBaseMechanism must be extended with a generic type (e.g. <MyStateEnum>)");
        }
        
    }

    /**
     * Populates the NetworkTable (Dashboard) with the state chooser.
     * Adds TESTING, IDLE, and all values from the provided Enum.
     * @param enumClass The state Enum class
     */
    private void addNT(Class<S> enumClass) {
        stateChooser = Log.chooser(getName() + "/" + getName() + " State Chooser");
        stateChooser.add(TESTING_STATE.name(), TESTING_STATE);
        stateChooser.addDefault(IDLE_STATE.name(), IDLE_STATE);
        state = IDLE_STATE; 
        
        for (MechanismState state : enumClass.getEnumConstants()) {
            stateChooser.add(state.name(), state);
        }
        
        // Listener to update the local state variable when dashboard selection changes
        stateChooser.onChange(state -> this.state = state);
        
        Log.putData(getName() + "/" + getName() + " Test Values", this::getTestValues, this::setTestValues);

        for (int i = 0; i < getMechanismState().getValues().length; i++){
            final int index = i;
            Log.putData(getName() + "/" + motorNames[i] + "/" + motorNames[i] + " targetValue: ", () -> getValue(index));
        }
    }

    @SuppressWarnings("unchecked")
    @Override
    protected StateMotorNode getNode(String motorName) {
        return (StateMotorNode) super.getNode(motorName);
    }

    /**
     * Sets the default option selected in the dashboard chooser on startup.
     * @param state The state to be default
     */
    public void setStartingOption(MechanismState state){
        if (state == null) {
            Log.log("Starting state cannot be null");
            return;
        }

        stateChooser.addDefault(state.name(), state);
        this.state = state;
    }

    /**
     * Manually sets the current state of the mechanism.
     * @param state The new state
     */
    public void setState(MechanismState state) {
        this.state = state;
    }

    public void setStateIdle() {
        state = IDLE_STATE;
    }

    public void setStateTesting() {
        state = TESTING_STATE;
    }

    /**
     * @return The current state of the mechanism
     */
    public MechanismState getMechanismState() {
        return state != null ? state : IDLE_STATE;
    }

    @SuppressWarnings("unchecked")
    public S getState() {
        MechanismState current = getMechanismState();
        return stateClass.isInstance(current) ? (S) current : null;
    }

    public double getStateValue(int index) {
        double[] values = getValues();
        if (index < 0 || index >= values.length) {
            Log.log("State " + getMechanismState().name() + " has no value for motor index " + index
                + " in " + getName());
            return 0;
        }
        return values[index];
    }

    public Boolean getIsIdleState() {
        return getMechanismState().equals(IDLE_STATE);
    }

    public Boolean getIsTestingState() {
        return getMechanismState().equals(TESTING_STATE);
    }

    /**
     * @return The array of current state values
     */
    public double[] getValues() {
        double[] values = getMechanismState().getValues();
        return values != null ? values : new double[0];
    }

    /**
     * @return The current target value for a specific motor index from the active state.
     * @param motorName The name of the motor in the motorArray.
     */
    public double getValue(String motorName) {
        StateMotorNode node = getNode(motorName);
        return node == null ? 0 : node.valueSupplier.getAsDouble();
    }

    /**
     * @return The current target value for a specific motor index from the active state.
     * @param index The index of the motor in the motorArray.
     */
    public double getValue(int motorIndex) {
        return getValue(isValidMotor(motorIndex) ? motorNames[motorIndex] : "");
    }

    /**
     * @return The array of values used for the TESTING state
     */
    public double[] getTestValues(){
        return testValues != null? testValues : new double[0];
    }

    /**
     * Updates the values used for the TESTING state.
     * @param testValues The new values array
     */
    public void setTestValues(double[] testValues){
        if (testValues.length == motorsAmount) {
            this.testValues = testValues;
        }
    }

   /**
     * Logs the mechanism's dashboard data, adding the current state name to the
     * default subsystem telemetry. The editable 'Test Values' array is published
     * as a tunable when the state chooser is created.
     */
    @Override
    public void log(LogTable table) {
        super.log(table);
        table.put(getName() + " State", (getState() == null) ? "" : getState().name());
    }
}