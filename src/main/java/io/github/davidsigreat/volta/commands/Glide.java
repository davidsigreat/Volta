package io.github.davidsigreat.volta.commands;

/**
 * Moves smoothly to a position and stays there: speeds up, travels at a steady speed, then slows
 * down to stop on target. How fast comes from glideLimits in the motor's settings. The target can
 * change on the way, and the move bends toward the new one without stopping.
 * <pre>
 *   lift.set(new Glide(28));
 * </pre>
 */
public class Glide extends MotorCommand {
    /** Position to end up at, in position units. */
    public double position;
    /** Which set of gains to use: 0, 1 or 2. 0 by default. */
    public int gainSet;

    /** Position to end up at, in position units. */
    public Glide(double position) {
        this.position = position;
    }

    /** Changes the target and returns this command, for {@code motor.set(command.to(x))}. */
    public Glide to(double position) {
        this.position = position;
        return this;
    }

    /** Picks the set of gains, 0, 1 or 2, and returns this command. */
    public Glide withGains(int gainSet) {
        this.gainSet = gainSet;
        return this;
    }

    @Override
    public CommandType getType() {
        return CommandType.GLIDE;
    }

    @Override
    public double getTarget() {
        return position;
    }

    @Override
    public int getGainSet() {
        return gainSet;
    }
}
