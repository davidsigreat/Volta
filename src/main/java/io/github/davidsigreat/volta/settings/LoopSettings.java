package io.github.davidsigreat.volta.settings;

/**
 * Feedback settings shared by every set of gains: where an arm is level, the kS deadband, and limits on
 * the integral and derivative.
 */
public class LoopSettings {
    /**
     * With FrictionMode.ERROR, no kS inside this error, so the output doesn't chatter at the target.
     * In position units.
     */
    public double staticDeadband = 0;
    /** COSINE gravity: the position where the arm is level. */
    public double armHorizontalPosition = 0;
    /** COSINE gravity: radians per unit of position. Math.PI / 180 for degrees. */
    public double positionToRadians = 1;
    /** Only integrates while the error is smaller than this, so a big move doesn't wind it up. */
    public double integralZone = Double.POSITIVE_INFINITY;
    /** The most volts the kI term can add. */
    public double maxIntegralVolts = 2;
    /** Smoothing on the error rate for kD, 0 to 1. 1 is no smoothing. Noisy sensors need less. */
    public double derivativeFilter = 1;

    /** Sets staticDeadband and returns these settings. */
    public LoopSettings withStaticDeadband(double staticDeadband) {
        this.staticDeadband = staticDeadband;
        return this;
    }

    /**
     * Sets where the arm is level, for COSINE gravity, and returns these settings.
     *
     * @param armHorizontalPosition the position where the arm is level
     * @param positionToRadians     radians per unit of position, Math.PI / 180 for degrees
     */
    public LoopSettings withArmHorizontal(double armHorizontalPosition, double positionToRadians) {
        this.armHorizontalPosition = armHorizontalPosition;
        this.positionToRadians = positionToRadians;
        return this;
    }

    /** Sets the integral zone and cap and returns these settings. */
    public LoopSettings withIntegralLimits(double integralZone, double maxIntegralVolts) {
        this.integralZone = integralZone;
        this.maxIntegralVolts = maxIntegralVolts;
        return this;
    }

    /** Sets derivativeFilter and returns these settings. */
    public LoopSettings withDerivativeFilter(double derivativeFilter) {
        this.derivativeFilter = derivativeFilter;
        return this;
    }
}
