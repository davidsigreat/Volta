package io.github.davidsigreat.volta.commands;

/**
 * Speeds up or slows down at a steady rate, starting from the measured speed, then holds. kA gets
 * the rate, so the motors get the extra volts they need on the way. For flywheels and shooters.
 * <pre>
 *   flywheel.set(new Ramp(3200).atRate(6000));
 * </pre>
 */
public class Ramp extends MotorCommand {
    /** Speed to end up at, in velocity units. */
    public double velocity;
    /** How fast to change speed, in velocity units per second. 0 uses glideLimits.maxAcceleration. */
    public double rate;
    /** Which set of gains to use: 0, 1 or 2. 0 by default. */
    public int gainSet;

    /** Speed to end up at, in velocity units. */
    public Ramp(double velocity) {
        this.velocity = velocity;
    }

    /** Changes the target and returns this command, for {@code motor.set(command.to(x))}. */
    public Ramp to(double velocity) {
        this.velocity = velocity;
        return this;
    }

    /** Sets how fast to change speed and returns this command. 0 uses glideLimits.maxAcceleration. */
    public Ramp atRate(double rate) {
        this.rate = rate;
        return this;
    }

    /** Picks the set of gains, 0, 1 or 2, and returns this command. */
    public Ramp withGains(int gainSet) {
        this.gainSet = gainSet;
        return this;
    }

    @Override
    public CommandType getType() {
        return CommandType.RAMP;
    }

    @Override
    public double getTarget() {
        return velocity;
    }

    @Override
    public double getAcceleration() {
        return rate;
    }

    @Override
    public int getGainSet() {
        return gainSet;
    }
}
