package first.demacia.utils.elastic;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

import org.wpilib.math.util.Pair;
import org.wpilib.net.WebServer;
import org.wpilib.networktables.NetworkTableInstance;
import org.wpilib.framework.Filesystem;
import org.wpilib.framework.RobotBase;
import org.wpilib.command2.InstantCommand;
import first.demacia.RobotPose.Vision.VisionSource;
import first.demacia.RobotPose.Vision.VisionTypes.LimelightTagCamera2d;
import first.demacia.RobotPose.Vision.VisionTypes.LimelightTagCamera3d;
import first.demacia.RobotPose.Vision.VisionTypes.Quest;
import first.demacia.utils.chassis.Chassis;
import first.demacia.utils.log.Log;
import first.demacia.utils.mechanisms.BaseMechanism;
import first.demacia.utils.mechanisms.StateBaseMechanism;
import first.demacia.utils.motors.MotorInterface;
import first.demacia.utils.sensors.SensorInterface;
import first.demacia.utils.sensors.Cancoder;

public class ElasticGenerator {
    private static ElasticGenerator instance;

    private static final String pathOnRobot = "/home/lvuser/elastic_layouts";

    private static final int MAX_COLS = 10;
    private static final int MAX_ROWS = 4;

    private List<MotorInterface> motors = new ArrayList<>();
    private List<SensorInterface> sensors = new ArrayList<>();
    private List<VisionSource> visionSources = new ArrayList<>();
    private List<BaseMechanism> mechanisms = new ArrayList<>();
    private List<Pair<BaseMechanism, MotorInterface>> powerCmds = new ArrayList<>();
    private List<Pair<BaseMechanism, MotorInterface>> autoCalibration = new ArrayList<>();

    private Cancoder[] chassisCancoders = new Cancoder[4];

    private ElasticGenerator() {
        SmartDashboard.putData("elastic/Generate Layout", new InstantCommand(this::generateAndPublishLayout).ignoringDisable(true));
        
        File dir;
        if (RobotBase.isSimulation()) {
            dir = Filesystem.getDeployDirectory();
        } else {
            dir = new File(pathOnRobot);
        }
        try {
            WebServer.start(5800, dir.getPath());
        } catch (Exception e) {
            Log.alert("Failed to start WebServer for Elastic: " + e.getMessage());
        }
    }

    public static ElasticGenerator getInstance() {
        if (instance == null) {
            instance = new ElasticGenerator();
        }
        return instance;
    }

    public void registerMotor(MotorInterface motor) {
        if (!motors.contains(motor)) {
            motors.add(motor);
        }
    }

    public void registerSensor(SensorInterface sensor) {
        if (!sensors.contains(sensor)) {
            sensors.add(sensor);
        }
    }

    public void registerVisionSource(VisionSource visionSource) {
        if (!visionSources.contains(visionSource)) {
            visionSources.add(visionSource);
        }
    }

    public void registerMechanism(BaseMechanism mech) {
        if (!mechanisms.contains(mech)) {
            mechanisms.add(mech);
        }
    }

    public void registerPowerCommand(BaseMechanism mech, MotorInterface motor) {
        powerCmds.add(new Pair<>(mech, motor));
    }

    public void registerAutoCalibration(BaseMechanism mech, MotorInterface motor) {
        autoCalibration.add(new Pair<>(mech, motor));
    }

    public void generateAndPublishLayout() {
        StringBuilder json = new StringBuilder();
        
        json.append("{\n");
        json.append("  \"version\": 1.0,\n");
        json.append("  \"grid_size\": 128,\n");
        json.append("  \"tabs\": [\n");

        json.append(buildTunerTabs());
        if (Chassis.getInstance() != null) {
            json.append(buildChassisTab());
        }
        json.append(buildVisionTab());
        json.append(buildSysidTabs());
        json.append(buildMechanismTabs());
        json.append(buildRobotTab());

        json.append("\n  ]\n");
        json.append("}\n");

        File dir;
        if (RobotBase.isSimulation()) {
            dir = Filesystem.getDeployDirectory();
        } else {
            dir = new File(pathOnRobot);
        }
        File file = new File(dir, "Generated_Elastic_Layout.json");

        try {
            if (!dir.exists()) {
                dir.mkdirs();
            }

            Files.writeString(
                file.toPath(), 
                json.toString(), 
                StandardOpenOption.CREATE, 
                StandardOpenOption.TRUNCATE_EXISTING, 
                StandardOpenOption.WRITE
            );
            
            SmartDashboard.putString("elastic/Status", "Saved at: " + file.getAbsolutePath());
            Log.log("Elastic layout saved successfully at: " + file.getAbsolutePath());  
        } catch (IOException e) {
            Log.alert("Failed to save Elastic layout: " + e.getMessage());
            SmartDashboard.putString("elastic/Status", "Failed to save: " + e.getMessage());
        }
    }

    private String buildTunerTabs() {
        StringBuilder sb = new StringBuilder();
        int tabIndex = 1;
        boolean firstTab = true;
        final int MOTOR_WIDTH = 5;

        int motorIndex = 0;
        int sensorIndex = 0;

        while (motorIndex < motors.size() || sensorIndex < sensors.size() || (motors.isEmpty() && sensors.isEmpty())) {
            if (!firstTab) sb.append(",\n");
            
            String tabName = "Tuner" + (tabIndex > 1 ? " " + tabIndex : "");
            sb.append("    {\n");
            sb.append("      \"name\": \"").append(tabName).append("\",\n");
            sb.append("      \"grid_layout\": {\n        \"layouts\": [],\n        \"containers\": [\n");
            
            List<String> widgets = new ArrayList<>();
            int row = 0;
            int col = 0;

            while (motorIndex < motors.size() && row < MAX_ROWS) {
                MotorInterface motor = motors.get(motorIndex);
                String motorPath = "/SmartDashboard/motors/" + motor.getName();
                String logManagerMotorPath = "/Log/motors/" + motor.getName();
                
                widgets.add(createWidget("Boolean Box", motor.getName(), col, row, 1, 1, logManagerMotorPath + "/is Connected", "\"data_type\": \"boolean\""));
                col++;
                widgets.add(createWidget("ComboBox Chooser", "Value Control", col, row, 1, 1, motorPath + "/Value Control Mode Chooser", ""));
                col++;
                widgets.add(createWidget("Text Display", "Values", col, row, 1, 1, motorPath + "/test Value", "\"data_type\": \"double\", \"show_submit_button\": true"));
                col++;
                widgets.add(createWidget("Number Slider", "value", col, row, 2, 1, motorPath + "/test Value", "\"data_type\": \"double\", \"update_continuously\": true"));
                col += 2;
                widgets.add(createWidget("Command", "Run", col, row, 1, 1, motorPath + "/test value command", "\"show_type\": true"));
                col++;
                widgets.add(createWidget("Text Display", "Current Values", col, row, 1, 1, logManagerMotorPath + "/current value", "\"data_type\": \"double\", \"show_submit_button\": true"));
                col++;
                widgets.add(createWidget("Text Display", "Current", col, row, 1, 1, motorPath + "/Current", "\"data_type\": \"double\""));
                col++;
                widgets.add(createWidget("Text Display", "Velocity", col, row, 1, 1, motorPath + "/Velocity", "\"data_type\": \"double\""));
                col++;
                widgets.add(createWidget("Text Display", "Position", col, row, 1, 1, motorPath + "/Position", "\"data_type\": \"double\""));
                col++;

                if (col > MAX_COLS - MOTOR_WIDTH) { 
                    col = 0;
                    row++;
                }
                motorIndex++;
            }

            while (sensorIndex < sensors.size() && row < MAX_ROWS) {
                SensorInterface sensor = sensors.get(sensorIndex);
                String sensorTopic = "/SmartDashboard/sensors/" + sensor.getName() + "/is Connected";
                
                if (SmartDashboard.containsKey("sensors/" + sensor.getName() + "/is Connected")) {
                    widgets.add(createWidget("Boolean Box", sensor.getName(), col, row, 1, 1, sensorTopic, "\"data_type\": \"boolean\""));
                    col++;
                }
                
                if (col >= MAX_COLS) { 
                    col = 0;
                    row++;
                }
                sensorIndex++;
            }
            
            if (motors.isEmpty() && sensors.isEmpty()) {
                widgets.add(createWidget("Text Display", "Status", 0, 0, 4, 1, "", "\"data_type\": \"string\""));
                sb.append(String.join(",\n", widgets));
                sb.append("\n        ]\n      }\n    }");
                break;
            }

            sb.append(String.join(",\n", widgets));
            sb.append("\n        ]\n      }\n    }");
            
            tabIndex++;
            firstTab = false;
        }
        return sb.toString();
    }

    private String buildChassisTab() {
        StringBuilder sb = new StringBuilder();
        sb.append(",\n");
        sb.append("    {\n");
        sb.append("      \"name\": \"Chassis\",\n");
        sb.append("      \"grid_layout\": {\n        \"layouts\": [],\n        \"containers\": [\n");
        
        sb.append(createWidget("Field", "Field", 0, 0, 2, 4, "/SmartDashboard/chassis/field", "\"field_rotation\": 90.0"));
        
        String gyroName = Chassis.getInstance().gyro.getName();
        if (Chassis.getInstance().gyro != null) {
            sb.append(",\n");
            sb.append(createWidget("Large Text Display", gyroName, 2, 0, 2, 2, "/SmartDashboard/sensors/" + gyroName + "/yaw Degree", "\"data_type\": \"double\""));
        }

        sb.append(",\n");
        sb.append(createWidget("Command", "Reset Gyro", 4, 0, 2, 1, "/SmartDashboard/chassis/reset gyro", "\"show_type\": true"));
        sb.append(",\n");
        sb.append(createWidget("Command", "Reset 180", 4, 1, 2, 1, "/SmartDashboard/chassis/reset gyro 180", "\"show_type\": true"));

        sb.append(",\n");
        sb.append(createWidget("Command", "Reset Pose", 6, 0, 2, 1, "/SmartDashboard/chassis/reset pose", "\"show_type\": true"));

        chassisCancoders = Chassis.getInstance().getCancoders();
        if (chassisCancoders != null) {
            for (Cancoder cancoder : chassisCancoders) {
                if (cancoder.getName().contains("Front Left") || cancoder.getName().contains("FrontLeft") || cancoder.getName().contains("FL")) {
                    sb.append(",\n");
                    sb.append(createWidget("Text Display", "Front Left Abs", 2, 2, 1, 1, "/SmartDashboard/sensors/" + chassisCancoders[0].getName() + "/Abs Position", "\"data_type\": \"double\""));
                }
                if (cancoder.getName().contains("Front Right") || cancoder.getName().contains("FrontRight") || cancoder.getName().contains("FR")) {
                    sb.append(",\n");
                    sb.append(createWidget("Text Display", "Front Right Abs", 3, 2, 1, 1, "/SmartDashboard/sensors/" + chassisCancoders[1].getName() + "/Abs Position", "\"data_type\": \"double\""));
                }
                if (cancoder.getName().contains("Back Left") || cancoder.getName().contains("BackLeft") || cancoder.getName().contains("BL")) {
                    sb.append(",\n");
                    sb.append(createWidget("Text Display", "Back Left Abs", 2, 3, 1, 1, "/SmartDashboard/sensors/" + chassisCancoders[2].getName() + "/Abs Position", "\"data_type\": \"double\""));
                }
                if (cancoder.getName().contains("Back Right") || cancoder.getName().contains("BackRight") || cancoder.getName().contains("BR")) {
                    sb.append(",\n");
                    sb.append(createWidget("Text Display", "Back Right Abs", 3, 3, 1, 1, "/SmartDashboard/sensors/" + chassisCancoders[3].getName() + "/Abs Position", "\"data_type\": \"double\""));
                }
            }
        }

        sb.append(",\n");
        sb.append(createWidget("Command", "Coast Chassis", 4, 2, 2, 1, "/SmartDashboard/chassis/set coast", "\"show_type\": true"));
        sb.append(",\n");
        sb.append(createWidget("Command", "Brake Chassis", 4, 3, 2, 1, "/SmartDashboard/chassis/set brake", "\"show_type\": true"));

        sb.append("\n        ]\n      }\n    }");
        return sb.toString();
    }

    private String buildVisionTab() {
        StringBuilder sb = new StringBuilder();
    
        sb.append(",\n");
        sb.append("    {\n");
        sb.append("      \"name\": \"Vision\",\n");
        sb.append("      \"grid_layout\": {\n");
        sb.append("        \"layouts\": [],\n");
        sb.append("        \"containers\": [\n");
    
        List<String> visionWidgets = new ArrayList<>();
    
        if (visionSources.isEmpty()) {
            sb.append("\n");
            sb.append("        ]\n");
            sb.append("      }\n");
            sb.append("    }");
            return sb.toString();
        }
    
        final int VISION_SOURCE_WIDTH = 2;
    
        int visionSourceIndex = 0;
        int tabIndex = 1;
        
        int col = 0;
    
        while (visionSourceIndex < visionSources.size()) {
            if (tabIndex > 1) {
                sb.append(",\n");
                sb.append("    {\n");
                sb.append("      \"name\": \"Vision");
                sb.append(" ").append(tabIndex);
                sb.append("\",\n");
                sb.append("      \"grid_layout\": {\n");
                sb.append("        \"layouts\": [],\n");
                sb.append("        \"containers\": [\n");    
            }        
    
            List<String> widgets = new ArrayList<>();
    
            while (visionSourceIndex < visionSources.size() && col < MAX_COLS) {
                VisionSource visionSource = visionSources.get(visionSourceIndex);
                
                int requiredWidth = visionSource instanceof Quest ? 4 : 2;

                if (col + requiredWidth > MAX_COLS) {
                    break;
                }
                
                String visionSourcePath = "/SmartDashboard/vision/" + visionSource.getName();
    
                widgets.add(createWidget("Field", visionSource.getName() + " Field", col, 0, 2, 3, visionSourcePath + "/field", "\"field_rotation\": 90.0"));

                boolean isLimelight = visionSource instanceof LimelightTagCamera2d || visionSource instanceof LimelightTagCamera3d;
                boolean isQuest = visionSource instanceof Quest;

                widgets.add(createWidget("Boolean Box", "connected " + visionSource.getName(), col + (isQuest ? 2 : 0), isQuest ? 0 : 3, 1, 1, visionSourcePath + "/is Connected", "\"data_type\": \"boolean\""));

                if (isLimelight) {
                    widgets.add(createWidget("Boolean Box", "see " + visionSource.getName(), col + 1, 3, 1, 1, visionSourcePath + "/is see", "\"data_type\": \"boolean\""));
                }

                if (isQuest) {
                    widgets.add(createWidget("Command", "Reset Quest Pose", col, 3, 2, 1, visionSourcePath + "/Reset Quest Pose", "\"show_type\": true"));
                    col += 2;
                    widgets.add(createWidget("Boolean Box", "should update " + visionSource.getName(), col + 1, 0, 1, 1, visionSourcePath + "/should update", "\"data_type\": \"boolean\""));
                    widgets.add(createWidget("Text Display", "battery " + visionSource.getName(), col, 1, 1, 1, visionSourcePath + "/battery", "\"data_type\": \"double\""));
                }

                col += VISION_SOURCE_WIDTH;
                visionSourceIndex++;
            }

            if (!visionWidgets.isEmpty() && tabIndex == 1) {
                sb.append(",\n");
            }
            sb.append(String.join(",\n", widgets));
            
            sb.append("\n");
            sb.append("        ]\n");
            sb.append("      }\n");
            sb.append("    }");
    
            col = 0;
            tabIndex++;
        }
    
        return sb.toString();
    }

    private String buildSysidTabs() {
        StringBuilder sb = new StringBuilder();
        int tabIndex = 1;
        boolean firstTab = true;
        int MOTOR_WIDTH = 2;

        int motorIndex = 0;

        sb.append(",\n");

        while (motorIndex < motors.size() || firstTab) {
            if (!firstTab) sb.append(",\n");
            
            String tabName = "Sysid" + (tabIndex > 1 ? " " + tabIndex : "");
            sb.append("    {\n");
            sb.append("      \"name\": \"").append(tabName).append("\",\n");
            sb.append("      \"grid_layout\": {\n        \"layouts\": [\n");
            
            List<String> widgets = new ArrayList<>();
            int row = 0;
            int col = 2;

            while (motorIndex < motors.size() && col < MAX_COLS) {
                MotorInterface motor = motors.get(motorIndex);
                
                String motorPath = "/SmartDashboard/motors/" + motor.getName();
                
                StringBuilder listLayout = new StringBuilder();
                double xPos = col * 128.0;
                double yPos = row * 128.0;
                double w = MOTOR_WIDTH * 128.0;
                double h = (MAX_ROWS - row) * 128.0;

                listLayout.append("          {\n");
                listLayout.append("            \"type\": \"List Layout\",\n");
                listLayout.append("            \"title\": \"").append(motor.getName()).append("\",\n");
                listLayout.append("            \"x\": ").append(xPos).append(",\n");
                listLayout.append("            \"y\": ").append(yPos).append(",\n");
                listLayout.append("            \"width\": ").append(w).append(",\n");
                listLayout.append("            \"height\": ").append(h).append(",\n");
                listLayout.append("            \"properties\": {\n");
                listLayout.append("              \"label_position\": \"TOP\"\n");
                listLayout.append("            },\n");
                listLayout.append("            \"children\": [\n");

                Pair<BaseMechanism, MotorInterface> powerCmdPair = powerCmds.stream()
                    .filter(pair -> pair.getSecond().equals(motor))
                    .findFirst()
                    .orElse(null);

                if (powerCmdPair != null) {
                    BaseMechanism mech = powerCmdPair.getFirst();
                    String motorName = motor.getName();
                    String commandName = mech.getName() + " Power Command";
                    String Topic = "/SmartDashboard/" + mech.getName() + "/" + motorName + "/set power command " + motorName;

                    listLayout.append("              {\n");
                    listLayout.append("                \"title\": \"").append(commandName).append("\",\n");
                    listLayout.append("                \"x\": 0.0,\n");
                    listLayout.append("                \"y\": 0.0,\n");
                    listLayout.append("                \"width\": 128.0,\n");
                    listLayout.append("                \"height\": 128.0,\n");
                    listLayout.append("                \"type\": \"Command\",\n");
                    listLayout.append("                \"properties\": {\n");
                    listLayout.append("                  \"topic\": \"").append(Topic).append("\",\n"); 
                    listLayout.append("                  \"show_type\": true,\n");
                    listLayout.append("                  \"maximize_button_space\": false\n");
                    listLayout.append("                }\n");
                    listLayout.append("              },\n");
                }

                String[] pidffParams = {"KP", "KI", "KD", "KS", "KV", "KA", "KG", "KCOS", "KV2"};
                for (int i = 0; i < pidffParams.length; i++) {
                    String param = pidffParams[i];
                    
                    if (!param.equals("KP") && !param.equals("KI") && !param.equals("KD")) {
                        listLayout.append("              {\n");
                        listLayout.append("                \"title\": \"USE_").append(param).append("\",\n");
                        listLayout.append("                \"x\": 0.0,\n");
                        listLayout.append("                \"y\": 0.0,\n");
                        listLayout.append("                \"width\": 128.0,\n");
                        listLayout.append("                \"height\": 128.0,\n");
                        listLayout.append("                \"type\": \"Toggle Switch\",\n");
                        listLayout.append("                \"properties\": {\n");
                        listLayout.append("                  \"topic\": \"").append(motorPath).append("/PID+FF config slot 0/USE_").append(param).append("\",\n");
                        listLayout.append("                  \"period\": 0.06,\n");
                        listLayout.append("                  \"data_type\": \"boolean\"\n");
                        listLayout.append("                }\n");
                        listLayout.append("              },\n");
                    }

                    listLayout.append("              {\n");
                    listLayout.append("                \"title\": \"").append(param).append("\",\n");
                    listLayout.append("                \"x\": 0.0,\n");
                    listLayout.append("                \"y\": 0.0,\n");
                    listLayout.append("                \"width\": 128.0,\n");
                    listLayout.append("                \"height\": 128.0,\n");
                    listLayout.append("                \"type\": \"Text Display\",\n");
                    listLayout.append("                \"properties\": {\n");
                    listLayout.append("                  \"topic\": \"").append(motorPath).append("/PID+FF config slot 0/").append(param).append("\",\n");
                    listLayout.append("                  \"period\": 0.06,\n");
                    listLayout.append("                  \"data_type\": \"double\",\n");
                    listLayout.append("                  \"show_submit_button\": true\n");
                    listLayout.append("                }\n");
                    listLayout.append("              },\n");
                }

                listLayout.append("              {\n");
                listLayout.append("                \"title\": \"Update\",\n");
                listLayout.append("                \"x\": 0.0,\n");
                listLayout.append("                \"y\": 0.0,\n");
                listLayout.append("                \"width\": 128.0,\n");
                listLayout.append("                \"height\": 128.0,\n");
                listLayout.append("                \"type\": \"Toggle Button\",\n");
                listLayout.append("                \"properties\": {\n");
                listLayout.append("                  \"topic\": \"").append(motorPath).append("/PID+FF config slot 0/Update\",\n");
                listLayout.append("                  \"period\": 0.06,\n");
                listLayout.append("                  \"data_type\": \"boolean\"\n");
                listLayout.append("                }\n");
                listLayout.append("              }\n");
                
                listLayout.append("            ]\n");
                listLayout.append("          }");

                widgets.add(listLayout.toString());

                row = 0;
                col += MOTOR_WIDTH;
                motorIndex++;
            }

            sb.append(String.join(",\n", widgets));
            sb.append("\n        ],\n");

            sb.append("        \"containers\": [\n");
            List<String> containers = new ArrayList<>();
            
            if (motors.isEmpty()) {
                containers.add(createWidget("Text Display", "Status", 0, 0, 4, 1, "", "\"data_type\": \"string\""));
            } else {
                containers.add(createWidget("Command", "sysid Command", 0, 0, 2, 1, "/SmartDashboard/sysID/sysidCommand", "\"show_type\": true, \"maximize_button_space\": false"));
            }

            sb.append(String.join(",\n", containers));
            sb.append("\n        ]\n");
            sb.append("      }\n");
            sb.append("    }");
            
            tabIndex++;
            firstTab = false;
        }
        return sb.toString();
    }

    private String buildMechanismTabs() {
        if (mechanisms.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();

        final int WIDGET_WIDTH = 2;

        for (int i = 0; i < mechanisms.size(); i++) {
            sb.append(",\n");
            BaseMechanism mech = mechanisms.get(i);
            
            int tabIndex = 1;
            String mechPath = "/SmartDashboard/" + mech.getName();
            int motorIndex = 0;
            int sensorIndex = 0;
            boolean firstTab = true;
            
            while (motorIndex < mech.getMotors().length || sensorIndex < mech.getSensors().length) {
                if (!firstTab) sb.append(",\n");
            
                String tabName = mech.getName() + (tabIndex > 1 ? " " + tabIndex : "");
                sb.append("    {\n");
                sb.append("      \"name\": \"").append(tabName).append("\",\n");
                sb.append("      \"grid_layout\": {\n        \"layouts\": [],\n        \"containers\": [\n");
            
                List<String> widgets = new ArrayList<>();
                int xOffset = 0;
                int yOffset = 0;

                if (tabIndex == 1 && mech instanceof StateBaseMechanism) {
                    widgets.add(createWidget("ComboBox Chooser", mech.getName() + " State Chooser", xOffset, 0, 1, 1, mechPath + "/" + mech.getName() + " State Chooser", "\"sort_options\": false"));
                    widgets.add(createWidget("Text Display", "State", xOffset + 1, 0, 1, 1, mechPath + "/" + mech.getName() + " State", "\"data_type\": \"string\", \"show_submit_button\": false"));
                    widgets.add(createWidget("Text Display", "Test Values", xOffset, 1, WIDGET_WIDTH, 1, mechPath + "/" + mech.getName() + " Test Values", "\"data_type\": \"double[]\", \"show_submit_button\": true"));
                    xOffset += WIDGET_WIDTH;
                }

                while (motorIndex < mech.getMotors().length) {
                    MotorInterface motor = mech.getMotor(motorIndex);

                    String motorName = motor.getName();
                    
                    int requiredRows = 7;
                    if (powerCmds.contains(new Pair<>(mech, motor))) requiredRows++;
                    if (autoCalibration.contains(new Pair<>(mech, motor))) requiredRows++;
                    if (NetworkTableInstance.getDefault().getTable("SmartDashboard").getSubTable(mech.getName()).containsSubTable(motorName + " Calibration Command")) requiredRows++;
                    
                    int requiredWidth = ((requiredRows + MAX_ROWS - 1) / MAX_ROWS) * WIDGET_WIDTH;

                    if (xOffset + requiredWidth > MAX_COLS) {
                        break;
                    }
                    
                    String baseTopic = mechPath + "/" + motorName + "/";
                    
                    widgets.add(createWidget("Text Display", motorName + " wanted", xOffset, yOffset, 1, 1, baseTopic + motorName + " wanted value", "\"data_type\": \"double\", \"show_submit_button\": false"));
                    widgets.add(createWidget("Text Display", motorName + " value", xOffset + 1, yOffset, 1, 1, baseTopic + motorName + " current Value", "\"data_type\": \"double\", \"show_submit_button\": false"));
                    yOffset++;
                    
                    if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                    widgets.add(createWidget("Command", "Coast " + motorName, xOffset, yOffset, WIDGET_WIDTH, 1, baseTopic + "set coast " + motorName, "\"show_type\": true"));
                    yOffset++;
                    
                    if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                    widgets.add(createWidget("Command", "Brake " + motorName, xOffset, yOffset, WIDGET_WIDTH, 1, baseTopic + "set brake " + motorName, "\"show_type\": true"));
                    yOffset++;
                    
                    if (powerCmds.contains(new Pair<>(mech, motor))) {
                        if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                        widgets.add(createWidget("Command", "Power " + motorName, xOffset, yOffset, WIDGET_WIDTH, 1, baseTopic + "set power command " + motorName, "\"show_type\": true"));
                        yOffset++;
                    }

                    if (NetworkTableInstance.getDefault().getTable("SmartDashboard").getSubTable(mech.getName()).containsSubTable(motorName + " Calibration Command")) {
                        if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                        widgets.add(createWidget("Command", "Calibration Command " + motorName, xOffset, yOffset, WIDGET_WIDTH, 1, mechPath + "/" + motorName + " Calibration Command", "\"show_type\": true"));
                        yOffset++;
                    }
                    
                    if (autoCalibration.contains(new Pair<>(mech, motor))) {
                        if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                        widgets.add(createWidget("Command", "Reset " + motorName, xOffset, yOffset, WIDGET_WIDTH, 1, baseTopic + motorName + " manual reset", "\"show_type\": true"));
                        yOffset++;
                    }
                    
                    if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                    widgets.add(createWidget("Boolean Box", "Calibrated", xOffset, yOffset, WIDGET_WIDTH, 1, baseTopic + motorName + " has Calibrated", "\"data_type\": \"boolean\", \"true_color\": 4283215696, \"false_color\": 4294198070"));
                    yOffset++;
                    
                    if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                    widgets.add(createWidget("Boolean Box", "is ready", xOffset, yOffset, 1, 1, "/SmartDashboard/motors/" + motorName + "/Is Ready", "\"data_type\": \"boolean\", \"true_color\": 4283215696, \"false_color\": 4294198070"));
                    if (NetworkTableInstance.getDefault().getTable("SmartDashboard").getSubTable("motors/" + motorName).containsKey("Is Stuck")) {
                        widgets.add(createWidget("Boolean Box", "is stuck", xOffset + 1, yOffset, 1, 1, "/SmartDashboard/motors/" + motorName + "/Is Stuck", "\"data_type\": \"boolean\", \"true_color\": 4283215696, \"false_color\": 4294198070"));
                    }
                    yOffset++;

                    if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                    widgets.add(createWidget("Text Display", "Current", xOffset, yOffset, 1, 1, "/SmartDashboard/motors/" + motorName + "/Current", "\"data_type\": \"double\""));
                    widgets.add(createWidget("Text Display", "Velocity", xOffset+1, yOffset, 1, 1, "/SmartDashboard/motors/" + motorName + "/Velocity", "\"data_type\": \"double\""));
                    yOffset++;
                    if (yOffset >= MAX_ROWS) { yOffset = 0; xOffset += WIDGET_WIDTH; }
                    widgets.add(createWidget("Text Display", "Position", xOffset, yOffset, 1, 1, "/SmartDashboard/motors/" + motorName + "/Position", "\"data_type\": \"double\""));
                    yOffset++;

                    xOffset += WIDGET_WIDTH;
                    yOffset = 0;
                    motorIndex++;
                }

                if (motorIndex >= mech.getMotors().length) {
                    while (sensorIndex < mech.getSensors().length) {
                        if (yOffset >= MAX_ROWS) {
                            yOffset = 0;
                            xOffset += WIDGET_WIDTH;
                        }
                        
                        if (xOffset >= MAX_COLS) {
                            break; 
                        }
                        
                        SensorInterface sensor = mech.getSensor(sensorIndex);
                        String sensorTopic = "/SmartDashboard/sensors/" + sensor.getName() + "/Value";
                        
                        if (sensor instanceof first.demacia.utils.sensors.DigitalSensorInterface) {
                            widgets.add(createWidget("Boolean Box", sensor.getName(), xOffset, yOffset, WIDGET_WIDTH, 1, sensorTopic, "\"data_type\": \"boolean\""));
                        } else {
                            widgets.add(createWidget("Text Display", sensor.getName(), xOffset, yOffset, WIDGET_WIDTH, 1, sensorTopic, "\"data_type\": \"double\", \"show_submit_button\": false"));
                        }
                        
                        yOffset++;
                        sensorIndex++;
                    }
                }

                sb.append(String.join(",\n", widgets));
                sb.append("\n        ]\n      }\n    }");
                
                tabIndex++;
                firstTab = false;
            }
        }
        return sb.toString();
    }

    private String buildRobotTab() {
        if (mechanisms.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();

        final int WIDGET_WIDTH = 2;
        int col = 0;

        sb.append(",\n");
        sb.append("    {\n");
        sb.append("      \"name\": \"Robot\",\n");
        sb.append("      \"grid_layout\": {\n        \"layouts\": [],\n        \"containers\": [\n");
        List<String> widgets = new ArrayList<>();

        for (int i = 0; i < mechanisms.size(); i++) {
            BaseMechanism mech = mechanisms.get(i);

            if (mech instanceof StateBaseMechanism) {
                String mechPath = "/SmartDashboard/" + mech.getName();

                widgets.add(createWidget("ComboBox Chooser", mech.getName() + " State Chooser", col, 0, 1, 1, mechPath + "/" + mech.getName() + " State Chooser", "\"sort_options\": false"));
                widgets.add(createWidget("Text Display", "State", col + 1, 0, 1, 1, mechPath + "/" + mech.getName() + " State", "\"data_type\": \"string\", \"show_submit_button\": false"));
                widgets.add(createWidget("Text Display", "Test Values", col, 1, WIDGET_WIDTH, 1, mechPath + "/" + mech.getName() + " Test Values", "\"data_type\": \"double[]\", \"show_submit_button\": true"));
                col += WIDGET_WIDTH;
            }
        }

        widgets.add(createWidget("Command", "Reset Gyro", 0, 2, 2, 1, "/SmartDashboard/chassis/reset gyro", "\"show_type\": true"));
        widgets.add(createWidget("Command", "Reset 180", 0, 3, 2, 1, "/SmartDashboard/chassis/reset gyro 180", "\"show_type\": true"));

        sb.append(String.join(",\n", widgets));
        sb.append("\n        ]\n      }\n    }");

        return sb.toString();   
    }

    private String createWidget(String type, String title, double gridX, double gridY, double gridWidth, double gridHeight, String topic, String extraProps) {
        double x = gridX * 128.0;
        double y = gridY * 128.0;
        double width = gridWidth * 128.0;
        double height = gridHeight * 128.0;

        StringBuilder w = new StringBuilder();
        w.append("          {\n");
        w.append("            \"type\": \"").append(type).append("\",\n");
        w.append("            \"title\": \"").append(title).append("\",\n");
        w.append("            \"x\": ").append(x).append(",\n");
        w.append("            \"y\": ").append(y).append(",\n");
        w.append("            \"width\": ").append(width).append(",\n");
        w.append("            \"height\": ").append(height).append(",\n");
        w.append("            \"properties\": {\n");
        w.append("              \"topic\": \"").append(topic).append("\",\n");
        w.append("              \"period\": 0.06");
        if (extraProps != null && !extraProps.isEmpty()) {
            w.append(",\n              ").append(extraProps);
        }
        w.append("\n            }\n");
        w.append("          }");
        return w.toString();
    }
}