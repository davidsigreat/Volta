package io.github.davidsigreat.volta.commands;

/**
 * Gets to a speed as fast as the gains allow, and stays there. Best when the mechanism is already
 * close to that speed; use Ramp to spin up from a stop.
 * <pre>
 *   flywheel.set(new Spin(3200));
 * </pre>
 */
public class Spin extends MotorCommand {
    /** Speed to hold, in velocity units. */
    public double velocity;
    /** How fast the target itself is changing, for kA and kD. In velocity units per second, usually 0. */
    public double acceleration;
    /** Which set of gains to use: 0, 1 or 2. 0 by default. */
    public int gainSet;

    /** Speed to hold, in velocity units. */
    public Spin(double velocity) {
        this.velocity = velocity;
    }

    /** Changes the target and returns this command, for {@code motor.set(command.to(x))}. */
    public Spin to(double velocity) {
        this.velocity = velocity;
        return this;
    }

    /** Says how fast the target is changing, for kA and kD, and returns this command. */
    public Spin acceleratingAt(double acceleration) {
        this.acceleration = acceleration;
        return this;
    }

    /** Picks the set of gains, 0, 1 or 2, and returns this command. */
    public Spin withGains(int gainSet) {
        this.gainSet = gainSet;
        return this;
    }

    @Override
    public CommandType getType() {
        return CommandType.SPIN;
    }

    @Override
    public double getTarget() {
        return velocity;
    }

    @Override
    public double getAcceleration() {
        return acceleration;
    }

    @Override
    public int getGainSet() {
        return gainSet;
    }
}
