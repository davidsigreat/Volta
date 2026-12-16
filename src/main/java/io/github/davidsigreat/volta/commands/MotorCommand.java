package io.github.davidsigreat.volta.commands;

/**
 * One thing a VoltageMotor can be told to do. Pass it to {@code motor.set(command)}.
 * <p>
 * Keep one command object per mechanism and update it with {@code to()}, so the loop makes no
 * garbage:
 * <pre>
 *   private final Glide liftGlide = new Glide(0);
 *
 *   lift.set(liftGlide.to(28));
 * </pre>
 * set() reads the values right then. Changing the object later has no effect until the next set().
 */
public abstract class MotorCommand {

    MotorCommand() {
    }

    /** What kind of command this is. */
    public abstract CommandType getType();

    /** The number to aim for: power, volts, a velocity or a position. 0 for Stop, Coast and Brake. */
    public abstract double getTarget();

    /** How fast a position target is moving, in velocity units. 0 unless Hold.movingAt() set it. */
    public double getFeedforwardVelocity() {
        return 0;
    }

    /** How fast a velocity target changes, in velocity units per second. Only Spin and Ramp use it. */
    public double getAcceleration() {
        return 0;
    }

    /** Which set of gains to use: 0, 1 or 2. */
    public int getGainSet() {
        return 0;
    }
}
