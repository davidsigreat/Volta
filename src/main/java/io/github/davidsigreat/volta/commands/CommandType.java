package io.github.davidsigreat.volta.commands;

/** The kinds of {@link MotorCommand}. */
public enum CommandType {
    /** No power, braking or coasting as the settings say. */
    STOP,
    /** No power, turning freely. */
    COAST,
    /** No power, resisting being turned. */
    BRAKE,
    /** Plain motor power, -1 to 1. */
    POWER,
    /** A fixed number of volts. */
    VOLTS,
    /** Hold a speed. */
    SPIN,
    /** Change speed at a steady rate, then hold it. */
    RAMP,
    /** Hold a position. */
    HOLD,
    /** Move smoothly to a position, then hold it. */
    GLIDE
}
