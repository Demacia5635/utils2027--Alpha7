package first.demacia.utils;

import first.demacia.utils.log.Log;

public class RobotCommon {
    public static final double CYCLE_DT = 0.02;
    
    private static boolean isRed = true;
    private static boolean isComp = false;

    static {
        Log.putData("is red", () -> getIsRed(), (val) -> setIsRed(val));
        Log.putData("is comp", () -> getIsComp(), (val) -> setIsComp(val));
    }

    public static void init() {}

    public static boolean getIsRed(){
        return isRed;
    }

    public static void setIsRed(boolean newIsRed){
        isRed = newIsRed;
    }

    public static boolean getIsComp(){
        return isComp;
    }

    public static void setIsComp(boolean newIsComp){
        isComp = newIsComp;
    }
}