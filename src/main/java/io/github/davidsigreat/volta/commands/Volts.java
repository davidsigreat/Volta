package io.github.davidsigreat.volta.commands;

/**
 * Puts a fixed number of volts on the motors, the same on a full or a low battery. No encoder
 * needed. For intakes, driving by stick, and measuring kS and kV.
 * <pre>
 *   motor.set(new Volts(6));
 * </pre>
 */
public class Volts extends MotorCommand {
    /** Volts to apply; negative runs backwards. */
    public double volts;

    /** Volts to apply; negative runs backwards. */
    public Volts(double volts) {
        this.volts = volts;
    }

    /** Changes the target and returns this command, for {@code motor.set(command.to(x))}. */
    public Volts to(double volts) {
        this.volts = volts;
        return this;
    }

    @Override
    public CommandType getType() {
        return CommandType.VOLTS;
    }

    @Override
    public double getTarget() {
        return volts;
    }
}
