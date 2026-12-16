package io.github.davidsigreat.volta.commands;

/**
 * No power, and the motors turn freely. For letting a flywheel spin down.
 * <pre>
 *   flywheel.set(new Coast());
 * </pre>
 */
public class Coast extends MotorCommand {

    @Override
    public CommandType getType() {
        return CommandType.COAST;
    }

    @Override
    public double getTarget() {
        return 0;
    }
}
