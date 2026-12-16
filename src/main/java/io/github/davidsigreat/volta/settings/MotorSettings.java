package io.github.davidsigreat.volta.settings;

/**
 * Everything about how a VoltageMotor runs, in one object.
 * <pre>
 *   public static MotorSettings LIFT_SETTINGS = new MotorSettings()
 *           .withGains0(new Gains(0.8, 0, 0, 0.15, 0.12, 0.004, 0.35))
 *           .withEncoderUnits(new EncoderUnits().withPositionPerTick(Math.PI * 1.5 / 384.5))
 *           .withTravelLimits(new TravelLimits().withRange(0, 30))
 *           .withGlideLimits(new GlideLimits(40, 120));
 *
 *   lift = new VoltageMotor(battery, LIFT_SETTINGS, leftMotor, rightMotor);
 * </pre>
 * The motor keeps a reference and reads it every update(), so edits take effect on the next loop.
 * Put one in a static field of a Panels {@code @Configurable} or FTC Dashboard {@code @Config}
 * class to tune it all live.
 */
public class MotorSettings {
    /** The gains commands use unless they pick another set. */
    public Gains gains0 = new Gains();
    /** A second set, for commands with {@code withGains(1)}. */
    public Gains gains1 = new Gains();
    /** A third set, for commands with {@code withGains(2)}. */
    public Gains gains2 = new Gains();
    /** Feedback settings shared by every set of gains: arm level position, kS deadband, integral and derivative limits. */
    public LoopSettings loopSettings = new LoopSettings();
    /** Encoder ticks to position and velocity units. */
    public EncoderUnits encoderUnits = new EncoderUnits();
    /** Stop mode, voltage range and write skipping. */
    public OutputLimits outputLimits = new OutputLimits();
    /** How far the mechanism can go. */
    public TravelLimits travelLimits = new TravelLimits();
    /**
     * Top speed and acceleration for Glide, and the default rate for Ramp.
     */
    public GlideLimits glideLimits = new GlideLimits();
    /** The longest loop time the control will use, in seconds. Caps the jump after a stall. */
    public double maxLoopSeconds = 0.1;
    /**
     * The shortest time between control runs, in seconds. update() calls sooner than this do
     * nothing, so a mechanism that doesn't need every loop (a flywheel, say) skips its encoder read
     * and motor writes in between. 0, the default, runs on every update().
     */
    public double updatePeriodSeconds = 0;

    /**
     * The set of gains with this number: 0, 1 or 2.
     *
     * @throws IllegalArgumentException for any other number
     */
    public Gains getGains(int gainSet) {
        switch (gainSet) {
            case 0:
                return gains0;
            case 1:
                return gains1;
            case 2:
                return gains2;
            default:
                throw new IllegalArgumentException("The set of gains must be 0, 1 or 2, not " + gainSet);
        }
    }

    /** Sets gains0 and returns these settings. */
    public MotorSettings withGains0(Gains gains0) {
        this.gains0 = gains0;
        return this;
    }

    /** Sets gains1 and returns these settings. */
    public MotorSettings withGains1(Gains gains1) {
        this.gains1 = gains1;
        return this;
    }

    /** Sets gains2 and returns these settings. */
    public MotorSettings withGains2(Gains gains2) {
        this.gains2 = gains2;
        return this;
    }

    /** Sets loopSettings and returns these settings. */
    public MotorSettings withLoopSettings(LoopSettings loopSettings) {
        this.loopSettings = loopSettings;
        return this;
    }

    /** Sets encoderUnits and returns these settings. */
    public MotorSettings withEncoderUnits(EncoderUnits encoderUnits) {
        this.encoderUnits = encoderUnits;
        return this;
    }

    /** Sets outputLimits and returns these settings. */
    public MotorSettings withOutputLimits(OutputLimits outputLimits) {
        this.outputLimits = outputLimits;
        return this;
    }

    /** Sets travelLimits and returns these settings. */
    public MotorSettings withTravelLimits(TravelLimits travelLimits) {
        this.travelLimits = travelLimits;
        return this;
    }

    /** Sets glideLimits and returns these settings. */
    public MotorSettings withGlideLimits(GlideLimits glideLimits) {
        this.glideLimits = glideLimits;
        return this;
    }

    /** Sets maxLoopSeconds and returns these settings. */
    public MotorSettings withMaxLoopSeconds(double maxLoopSeconds) {
        this.maxLoopSeconds = maxLoopSeconds;
        return this;
    }

    /** Sets updatePeriodSeconds and returns these settings. */
    public MotorSettings withUpdatePeriodSeconds(double updatePeriodSeconds) {
        this.updatePeriodSeconds = updatePeriodSeconds;
        return this;
    }
}
