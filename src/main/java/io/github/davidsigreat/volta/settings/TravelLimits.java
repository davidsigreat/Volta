package io.github.davidsigreat.volta.settings;

/**
 * Position limits. At or past one, output that would push further is cut, except kG holding it up
 * against gravity, and the mechanism can always drive back. Hold and Glide targets past a limit
 * go to the limit instead. In position units. Infinite (off) by default.
 */
public class TravelLimits {
    /** At or past this position, forward output is cut. */
    public double max = Double.POSITIVE_INFINITY;
    /** At or past this position, reverse output is cut. */
    public double min = Double.NEGATIVE_INFINITY;

    /** Sets min and max and returns these settings. */
    public TravelLimits withRange(double min, double max) {
        this.min = min;
        this.max = max;
        return this;
    }
}
