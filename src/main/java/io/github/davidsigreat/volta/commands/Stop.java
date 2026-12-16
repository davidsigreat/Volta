package io.github.davidsigreat.volta.commands;

/**
 * No power. Whether the motors brake or coast is the stopMode in the motor's settings.
 * <pre>
 *   motor.set(new Stop());
 * </pre>
 */
public class Stop extends MotorCommand {

    @Override
    public CommandType getType() {
        return CommandType.STOP;
    }

    @Override
    public double getTarget() {
        return 0;
    }
}
