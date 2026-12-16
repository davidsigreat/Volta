package io.github.davidsigreat.volta.settings;

/** Which way kS pushes. */
public enum FrictionMode {
    /**
     * The direction of the target velocity. For velocity control and profiled motion, where
     * friction opposes the commanded motion. No kS while the target velocity is 0, so a
     * Hold gets none unless movingAt() is set; use ERROR for that.
     */
    VELOCITY,
    /**
     * The direction of the error. For holding a position with no profile, so kS helps the last
     * bit of error break static friction.
     */
    ERROR
}
