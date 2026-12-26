package first.demacia.utils.sensors;

import java.util.ArrayDeque;
import java.util.Timer;
import java.util.TimerTask;

import org.wpilib.hardware.discrete.DigitalOutput;
import org.wpilib.hardware.rotation.DutyCycle;

/** Ping/echo sensor whose echo width represents the sound's round-trip time. */
public class Ultrasonic implements AutoCloseable {
    private static final long PING_NANOS = 10_000;
    private static final long PING_INTERVAL_MS = 100;
    private static final double SOUND_INCHES_PER_SECOND = 1130.0 * 12;

    private static final ArrayDeque<Ultrasonic> sensors = new ArrayDeque<>();
    private static Timer timer;

    private final DigitalOutput pingOutput;
    private final DutyCycle echoInput;
    private boolean enabled = true;
    private boolean closed;

    public Ultrasonic(int pingChannel, int echoChannel) {
        pingOutput = new DigitalOutput(pingChannel);
        try {
            pingOutput.set(false);
            echoInput = new DutyCycle(echoChannel);
        } catch (RuntimeException e) {
            pingOutput.close();
            throw e;
        }
        synchronized (Ultrasonic.class) {
            sensors.addLast(this);
        }
    }

    /** Stagger automatic pings so nearby sensors don't hear each other's echoes. */
    public static synchronized void setAutomaticMode(boolean automatic) {
        if (automatic == (timer != null)) {
            return;
        }
        if (!automatic) {
            timer.cancel();
            timer = null;
            return;
        }

        Timer worker = new Timer("Ultrasonic", true);
        timer = worker;
        worker.schedule(new TimerTask() {
            @Override
            public void run() {
                synchronized (Ultrasonic.class) {
                    if (timer != worker || sensors.isEmpty()) {
                        return;
                    }
                    Ultrasonic sensor = sensors.removeFirst();
                    sensors.addLast(sensor);
                    if (sensor.enabled) {
                        sensor.sendPing();
                    }
                }
            }
        }, 0, PING_INTERVAL_MS);
    }

    private void sendPing() {
        // Systemcore alpha 8 does not implement DigitalOutput.pulse().
        pingOutput.set(true);
        try {
            long start = System.nanoTime();
            while (System.nanoTime() - start < PING_NANOS) {
                Thread.onSpinWait();
            }
        } finally {
            pingOutput.set(false);
        }
    }

    /** Stop automatic mode for all sensors and trigger one measurement. */
    public void ping() {
        synchronized (Ultrasonic.class) {
            if (closed) {
                throw new IllegalStateException("Ultrasonic sensor is closed");
            }
            setAutomaticMode(false);
            sendPing();
        }
    }

    public int getEchoChannel() {
        return echoInput.getSourceChannel();
    }

    public boolean isEnabled() {
        synchronized (Ultrasonic.class) {
            return enabled;
        }
    }

    public void setEnabled(boolean enabled) {
        synchronized (Ultrasonic.class) {
            this.enabled = enabled;
        }
    }

    private int echoNanos() {
        synchronized (Ultrasonic.class) {
            return closed ? 0 : echoInput.getHighTimeNanoseconds();
        }
    }

    /** DutyCycle reports the last pulse width without a timestamp. */
    public boolean isRangeValid() {
        return echoNanos() > 0;
    }

    public double getRangeInches() {
        return Math.max(0, echoNanos()) * 1e-9 * SOUND_INCHES_PER_SECOND / 2;
    }

    public double getRangeMM() {
        return getRangeInches() * 25.4;
    }

    @Override
    public void close() {
        synchronized (Ultrasonic.class) {
            if (closed) {
                return;
            }
            closed = true;
            sensors.remove(this);
            if (sensors.isEmpty()) {
                setAutomaticMode(false);
            }
            pingOutput.close();
            echoInput.close();
        }
    }
}
