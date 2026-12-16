package io.github.davidsigreat.volta.settings;

/** Stop mode, voltage range and write skipping. */
public class OutputLimits {
    /** What Stop does, and how the motors behave at zero output while running. BRAKE by default. */
    public StopMode stopMode = StopMode.BRAKE;
    /** The most forward volts the motors get. */
    public double maxVolts = Double.POSITIVE_INFINITY;
    /**
     * The most reverse volts the motors get, as a negative number. 0 for a flywheel that should
     * coast down, not be driven backwards.
     */
    public double minVolts = Double.NEGATIVE_INFINITY;
    /**
     * Power changes smaller than this aren't sent, since each write costs loop time. Stopping and
     * full power always go through.
     */
    public double powerDeadband = 0.002;

    /** Sets stopMode and returns these settings. */
    public OutputLimits withStopMode(StopMode stopMode) {
        this.stopMode = stopMode;
        return this;
    }

    /** Sets minVolts and maxVolts and returns these settings. minVolts is negative, or 0 for no reverse. */
    public OutputLimits withVoltRange(double minVolts, double maxVolts) {
        this.minVolts = minVolts;
        this.maxVolts = maxVolts;
        return this;
    }

    /** Sets powerDeadband and returns these settings. */
    public OutputLimits withPowerDeadband(double powerDeadband) {
        this.powerDeadband = powerDeadband;
        return this;
    }
}
