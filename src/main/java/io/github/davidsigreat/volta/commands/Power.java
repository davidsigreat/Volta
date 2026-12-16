package io.github.davidsigreat.volta.commands;

/**
 * Plain motor power from -1 to 1, like setPower(), so it does change with the battery. Output and
 * travel limits still apply. For matching old code and quick tests.
 * <pre>
 *   motor.set(new Power(0.5));
 * </pre>
 */
public class Power extends MotorCommand {
    /** Motor power, -1 to 1. */
    public double power;

    /** Motor power, -1 to 1. */
    public Power(double power) {
        this.power = power;
    }

    /** Changes the target and returns this command, for {@code motor.set(command.to(x))}. */
    public Power to(double power) {
        this.power = power;
        return this;
    }

    @Override
    public CommandType getType() {
        return CommandType.POWER;
    }

    @Override
    public double getTarget() {
        return power;
    }
}
