package io.github.davidsigreat.volta.settings;

/**
 * How fast a Glide moves, in the mechanism's units: inches per second and inches per second squared
 * for a lift, degrees per second and degrees per second squared for an arm.
 * <p>
 * Keep maxVelocity under what kV says the motors can reach on a low battery, about
 * (10 V - kS - kG) / kV. Otherwise the profile asks for more than the motors have and falls behind.
 */
public class GlideLimits {
    /** The fastest the profile moves, in position units per second. */
    public double maxVelocity;
    /**
     * How fast the profile speeds up and slows down, in position units per second squared. Also
     * the default rate for Ramp, in velocity units per second.
     */
    public double maxAcceleration;

    /** Both limits 0, which makes Glide jump straight to the goal. */
    public GlideLimits() {
    }

    /** Top speed and acceleration, in position units per second and per second squared. */
    public GlideLimits(double maxVelocity, double maxAcceleration) {
        this.maxVelocity = maxVelocity;
        this.maxAcceleration = maxAcceleration;
    }

    /** Sets maxVelocity and returns these settings. */
    public GlideLimits withMaxVelocity(double maxVelocity) {
        this.maxVelocity = maxVelocity;
        return this;
    }

    /** Sets maxAcceleration and returns these settings. */
    public GlideLimits withMaxAcceleration(double maxAcceleration) {
        this.maxAcceleration = maxAcceleration;
        return this;
    }
}
