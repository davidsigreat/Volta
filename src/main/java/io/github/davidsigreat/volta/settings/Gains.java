package io.github.davidsigreat.volta.settings;

/**
 * The gains for one mechanism in one situation, all in volts, and how its gravity and friction work.
 * <p>
 * MotorSettings has room for three sets (gains0, gains1 and gains2), and a command picks one with
 * {@code withGains(n)}. That helps when a mechanism changes: a lift that's empty or carrying a game
 * piece, or a turret making big moves or tracking.
 * <p>
 * Units depend on what's controlled: for a flywheel in RPM, kV is volts per RPM; for an arm in
 * degrees, kP is volts per degree.
 * <p>
 * Fields are public and read every loop, so gains in a static field of a Panels
 * {@code @Configurable} or FTC Dashboard {@code @Config} class can be tuned live.
 */
public class Gains {
    /** Volts per unit of error. */
    public double kP;
    /** Volts per unit of error, per second it lasts. */
    public double kI;
    /** Volts per unit of error change per second. */
    public double kD;
    /** Volts to overcome friction, in the direction frictionMode says. */
    public double kS;
    /** Volts per unit of velocity, to hold a speed. */
    public double kV;
    /** Volts per unit of acceleration, to change speed. */
    public double kA;
    /** Volts to hold against gravity, applied as gravityModel says. */
    public double kG;
    /** How kG applies. CONSTANT by default. */
    public GravityModel gravityModel = GravityModel.CONSTANT;
    /** Which way kS pushes. VELOCITY by default; use ERROR for Hold, or it gets no kS. */
    public FrictionMode frictionMode = FrictionMode.VELOCITY;

    /** All gains 0. */
    public Gains() {
    }

    /** Gains with no kG. */
    public Gains(double kP, double kI, double kD, double kS, double kV, double kA) {
        this(kP, kI, kD, kS, kV, kA, 0);
    }

    /** Every gain, kG last. */
    public Gains(double kP, double kI, double kD, double kS, double kV, double kA, double kG) {
        this.kP = kP;
        this.kI = kI;
        this.kD = kD;
        this.kS = kS;
        this.kV = kV;
        this.kA = kA;
        this.kG = kG;
    }

    /** Sets kP and returns these gains. */
    public Gains withKP(double kP) {
        this.kP = kP;
        return this;
    }

    /** Sets kI and returns these gains. */
    public Gains withKI(double kI) {
        this.kI = kI;
        return this;
    }

    /** Sets kD and returns these gains. */
    public Gains withKD(double kD) {
        this.kD = kD;
        return this;
    }

    /** Sets kS and returns these gains. */
    public Gains withKS(double kS) {
        this.kS = kS;
        return this;
    }

    /** Sets kV and returns these gains. */
    public Gains withKV(double kV) {
        this.kV = kV;
        return this;
    }

    /** Sets kA and returns these gains. */
    public Gains withKA(double kA) {
        this.kA = kA;
        return this;
    }

    /** Sets kG and returns these gains. */
    public Gains withKG(double kG) {
        this.kG = kG;
        return this;
    }

    /** Sets gravityModel and returns these gains. */
    public Gains withGravityModel(GravityModel gravityModel) {
        this.gravityModel = gravityModel;
        return this;
    }

    /** Sets frictionMode and returns these gains. */
    public Gains withFrictionMode(FrictionMode frictionMode) {
        this.frictionMode = frictionMode;
        return this;
    }
}
