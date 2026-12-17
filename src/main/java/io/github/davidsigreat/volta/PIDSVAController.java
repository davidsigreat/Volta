package io.github.davidsigreat.volta;

import io.github.davidsigreat.volta.settings.FrictionMode;
import io.github.davidsigreat.volta.settings.Gains;
import io.github.davidsigreat.volta.settings.GravityModel;
import io.github.davidsigreat.volta.settings.LoopSettings;

/**
 * Feedforward plus PID feedback, in volts:
 * <pre>
 *   volts = kS * sign + kV * velocity + kA * acceleration + kG * gravity   (feedforward)
 *         + kP * error + kI * integral + kD * errorRate                    (feedback)
 * </pre>
 * For velocity and position control, errorRate is the rate the target is meant to move at (the
 * acceleration or velocity you pass in) minus the measured rate. So a target that steps to a new
 * value doesn't kick through kD.
 * <p>
 * Send the result through BatteryVoltage.toPower(), so the gains hold on any battery charge. Most
 * mechanisms are easier through VoltageMotor, which does that and runs this every loop.
 * <p>
 * Velocity control (flywheel): calculateVelocity(targetRpm, measuredRpm, targetRpmPerSecond, dt).
 * Position control (turret, arm, slide): calculatePosition(targetPosition, measuredPosition,
 * targetVelocity, targetAcceleration, dt). The velocity and acceleration come from a motion profile,
 * or are 0 to just hold a position.
 * <p>
 * The gains come from a Gains object and the shared settings from a LoopSettings. Both are read
 * every calculation, so they can be tuned live or swapped with setGains().
 * <p>
 * Plain Java, so it can be tested without a robot. One controller per mechanism, since it keeps state.
 */
public class PIDSVAController {

    private Gains gains;
    private LoopSettings loopSettings;

    private double integral = 0;
    private double lastError = 0;
    private double lastTarget = 0;
    private double lastMeasured = 0;
    private double errorRate = 0;
    private double lastIntegralStep = 0;
    private boolean hasLast = false;

    // Each term of the last calculate(), in volts, for telemetry and tuning.
    private double feedforwardVolts = 0;
    private double gravityVolts = 0;
    private double proportionalVolts = 0;
    private double integralVolts = 0;
    private double derivativeVolts = 0;

    /** A controller using these gains, with default closed loop settings. */
    public PIDSVAController(Gains gains) {
        this(gains, new LoopSettings());
    }

    /** A controller using these gains and closed loop settings. */
    public PIDSVAController(Gains gains, LoopSettings loopSettings) {
        this.gains = gains;
        this.loopSettings = loopSettings;
    }

    /** The gains in use. */
    public Gains getGains() {
        return gains;
    }

    /** Switches to other gains. Doesn't reset; call reset() too if the switch should start fresh. */
    public void setGains(Gains gains) {
        this.gains = gains;
    }

    /** The closed loop settings in use. */
    public LoopSettings getLoopSettings() {
        return loopSettings;
    }

    /** Switches to other closed loop settings. */
    public void setLoopSettings(LoopSettings loopSettings) {
        this.loopSettings = loopSettings;
    }

    /**
     * Velocity control: the target velocity is both the setpoint and the kV feedforward. For an arm
     * with COSINE gravity, use the version that takes the measured position.
     */
    public double calculateVelocity(double targetVelocity, double measuredVelocity,
                                    double targetAcceleration, double dt) {
        return calculate(targetVelocity, measuredVelocity, targetAcceleration,
                targetVelocity, targetAcceleration, 0, dt);
    }

    /** Velocity control with COSINE gravity: the same, plus the measured position for kG. */
    public double calculateVelocity(double targetVelocity, double measuredVelocity, double targetAcceleration,
                                    double measuredPosition, double dt) {
        return calculate(targetVelocity, measuredVelocity, targetAcceleration,
                targetVelocity, targetAcceleration, measuredPosition, dt);
    }

    /**
     * Position control: velocity and acceleration are the profile's, for the feedforward. The
     * velocity is also what kD compares the measured velocity to, so it has to be in position units
     * per second. With 0, kD just damps the motion.
     */
    public double calculatePosition(double targetPosition, double measuredPosition,
                                    double targetVelocity, double targetAcceleration, double dt) {
        return calculate(targetPosition, measuredPosition, targetVelocity,
                targetVelocity, targetAcceleration, measuredPosition, dt);
    }

    /**
     * The general form: feedback on (target - measured), feedforward on the given velocity and
     * acceleration, and gravity at the measured position. dt is the seconds since the last call.
     * Returns volts.
     * <p>
     * kD acts on the change in (target - measured), so a target that steps kicks through it. Use
     * the version that takes targetRate to avoid that.
     */
    public double calculate(double target, double measured, double velocity, double acceleration,
                            double position, double dt) {
        double targetRate = hasLast && dt > 0 ? (target - lastTarget) * (1 / dt) : 0;
        return calculate(target, measured, targetRate, velocity, acceleration, position, dt);
    }

    /**
     * The general form, with the rate the target is meant to move at, in target units per second.
     * kD acts on (targetRate - measured rate), so a step in the target doesn't kick through it.
     */
    public double calculate(double target, double measured, double targetRate, double velocity,
                            double acceleration, double position, double dt) {
        Gains g = gains;
        LoopSettings settings = loopSettings;
        double error = target - measured;

        double staticDirection;
        if (g.frictionMode == FrictionMode.VELOCITY) {
            staticDirection = Math.signum(velocity);
        } else {
            staticDirection = Math.abs(error) > settings.staticDeadband ? Math.signum(error) : 0;
        }
        gravityVolts = gravity(position);
        feedforwardVolts = g.kS * staticDirection + g.kV * velocity + g.kA * acceleration
                + gravityVolts;

        proportionalVolts = g.kP * error;

        lastIntegralStep = 0;
        if (dt > 0) {
            if (Math.abs(error) < settings.integralZone) {
                double before = integral;
                integral += error * dt;
                lastIntegralStep = integral - before;
            }
            if (hasLast) {
                double measuredRate = (measured - lastMeasured) * (1 / dt);
                errorRate += settings.derivativeFilter * (targetRate - measuredRate - errorRate);
            }
        }
        // Keep the integral where kI can't add more than maxIntegralVolts, so it can't wind up.
        if (g.kI != 0) {
            double maxIntegral = Math.abs(settings.maxIntegralVolts / g.kI);
            double unclamped = integral;
            integral = Math.max(-maxIntegral, Math.min(maxIntegral, integral));
            lastIntegralStep -= unclamped - integral;
        }
        integralVolts = g.kI * integral;
        derivativeVolts = g.kD * errorRate;

        lastError = error;
        lastTarget = target;
        lastMeasured = measured;
        hasLast = true;
        return feedforwardVolts + proportionalVolts + integralVolts + derivativeVolts;
    }

    /** Volts to hold against gravity at a position. */
    public double gravity(double position) {
        if (gains.gravityModel == GravityModel.COSINE) {
            return gains.kG * Math.cos((position - loopSettings.armHorizontalPosition) * loopSettings.positionToRadians);
        }
        return gains.kG;
    }

    /** Just the feedforward, for running open loop on a known motion. */
    public double feedforward(double velocity, double acceleration, double position) {
        return gains.kS * Math.signum(velocity) + gains.kV * velocity + gains.kA * acceleration
                + gravity(position);
    }

    /**
     * Clears the integral and error history. Call when the mechanism stops or the target jumps, so
     * old error doesn't carry into the next move.
     */
    public void reset() {
        integral = 0;
        lastError = 0;
        errorRate = 0;
        hasLast = false;
    }

    // The output was cut short in this direction (+1 or -1), so the last calculation's integral
    // shouldn't build further that way: it would only wind up and overshoot later.
    void holdIntegral(double direction) {
        if (lastIntegralStep * direction > 0) {
            integral -= lastIntegralStep;
            lastIntegralStep = 0;
            integralVolts = gains.kI * integral;
        }
    }

    // The sensor's zero moved by this much, which isn't motion, so kD shouldn't see it.
    void shiftMeasured(double change) {
        lastMeasured += change;
    }

    /** The feedforward of the last calculate(), including gravity, in volts. */
    public double getFeedforwardVolts() {
        return feedforwardVolts;
    }

    /** The kG term of the last calculate(), in volts. */
    public double getGravityVolts() {
        return gravityVolts;
    }

    /** The kP term of the last calculate(), in volts. */
    public double getProportionalVolts() {
        return proportionalVolts;
    }

    /** The kI term of the last calculate(), in volts. */
    public double getIntegralVolts() {
        return integralVolts;
    }

    /** The kD term of the last calculate(), in volts. */
    public double getDerivativeVolts() {
        return derivativeVolts;
    }

    /** Target minus measured, from the last calculate(). */
    public double getLastError() {
        return lastError;
    }
}
