package io.github.davidsigreat.volta.commands;

/**
 * No power, and the motors resist being turned.
 * <pre>
 *   arm.set(new Brake());
 * </pre>
 */
public class Brake extends MotorCommand {

    @Override
    public CommandType getType() {
        return CommandType.BRAKE;
    }

    @Override
    public double getTarget() {
        return 0;
    }
}
