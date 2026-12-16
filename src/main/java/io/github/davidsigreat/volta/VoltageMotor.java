package io.github.davidsigreat.volta;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;

import io.github.davidsigreat.volta.commands.CommandType;
import io.github.davidsigreat.volta.commands.MotorCommand;
import io.github.davidsigreat.volta.settings.MotorSettings;
import io.github.davidsigreat.volta.settings.OutputLimits;
import io.github.davidsigreat.volta.settings.StopMode;
import io.github.davidsigreat.volta.settings.TravelLimits;

/**
 * One mechanism's motors and the control that drives them. Give it a command with set(),
 * and call update() once per loop to run it:
 * <pre>
 *   VoltageMotor lift = new VoltageMotor(battery, LIFT_SETTINGS, leftMotor, rightMotor);
 *   Glide liftGlide = new Glide(0);
 *
 *   // loop()
 *   lift.set(liftGlide.to(28));
 *   lift.update();
 * </pre>
 * The commands are Volts, Power, Spin, Ramp, Hold, Glide, Stop, Coast and Brake, in the commands
 * package. How the motor runs (gains, units, limits) is its MotorSettings.
 * <p>
 * set() only records the command, so call it as often as you like; update() does the work. The
 * first motor is the leader: its encoder is the one read, so it must be the one with an encoder
 * cable. Every motor after it follows with the same power. Set each motor's direction before
 * passing it in, so they all turn the mechanism the same way.
 * <p>
 * Turn on bulk caching (MANUAL, cleared each loop) so the encoder reads are free.
 */
public class VoltageMotor {

    private final DcMotorEx[] motors;
    private final BatteryVoltage battery;
    private final PIDSVAController controller;
    private MotorSettings settings;
    private long lastUpdateNanos = 0;
    private boolean hasRun = false;

    // The command, copied out of the last set() so the command object can be reused.
    private CommandType type = CommandType.STOP;
    private int gainSet = 0;
    private boolean restart = true;
    private double target = 0;
    private double feedforwardVelocity = 0;
    private double commandAcceleration = 0;

    private DcMotor.ZeroPowerBehavior appliedZeroPower = null;
    private final SlewRateLimiter velocityRamp = new SlewRateLimiter(0, 0);
    private final TrapezoidProfile.State profileSetpoint = new TrapezoidProfile.State();
    private final TrapezoidProfile.State profileGoal = new TrapezoidProfile.State();

    // The encoder reads zeroPosition at zeroTicks. Kept in ticks, so changing positionPerTick live
    // doesn't move the spot that was homed.
    private int zeroTicks = 0;
    private double zeroPosition = 0;
    private double position = 0;
    private double velocity = 0;
    private double volts = 0;
    private double power = 0;

    /**
     * Makes a mechanism from its motors. Puts every motor in RUN_WITHOUT_ENCODER, since the loop
     * runs here; the encoder still reads.
     *
     * @param battery   the battery reading to compensate with; can be shared between mechanisms
     * @param settings  how the motor runs; read every loop, so it can be tuned live
     * @param leader    the motor whose encoder is read
     * @param followers motors that get the same power as the leader
     */
    public VoltageMotor(BatteryVoltage battery, MotorSettings settings, DcMotorEx leader, DcMotorEx... followers) {
        this.battery = battery;
        this.settings = settings;
        this.controller = new PIDSVAController(settings.gains0, settings.loopSettings);
        motors = new DcMotorEx[followers.length + 1];
        motors[0] = leader;
        System.arraycopy(followers, 0, motors, 1, followers.length);
        for (DcMotorEx motor : motors) {
            motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }
    }

    /** Makes a mechanism with default settings: no gains, 1 position unit per tick. */
    public VoltageMotor(BatteryVoltage battery, DcMotorEx leader, DcMotorEx... followers) {
        this(battery, new MotorSettings(), leader, followers);
    }

    // ---- Settings ----

    /** Switches to other settings. Takes effect on the next update(), starting fresh. */
    public void use(MotorSettings newSettings) {
        settings = newSettings;
        restart = true;
    }

    /** The settings in use. Edit their fields to change how the motor runs, live. */
    public MotorSettings getSettings() {
        return settings;
    }

    // ---- Command ----

    /**
     * Runs a command from the next update() on. The values are copied, so the command
     * object can be changed and set again each loop.
     * <p>
     * Changing to a different command or set of gains starts fresh from where the mechanism is: the
     * integral and derivative are cleared, and ramps and profiles start at the measured position
     * and velocity. Changing only the target carries on smoothly.
     */
    public void set(MotorCommand command) {
        CommandType newType = command.getType();
        int newGainSet = command.getGainSet();
        if (newType != type || newGainSet != gainSet) {
            settings.getGains(newGainSet); // fails here, not in update(), for a bad number
            type = newType;
            gainSet = newGainSet;
            restart = true;
        }
        target = command.getTarget();
        feedforwardVelocity = command.getFeedforwardVelocity();
        commandAcceleration = command.getAcceleration();
    }

    // ---- Loop ----

    /**
     * Call once per loop: reads the encoder, runs the control, and writes the motors.
     * <p>
     * With {@code settings.updatePeriodSeconds} set, a call sooner than that after the last run does
     * nothing at all, not even the encoder read, so a slow mechanism costs no loop time in between.
     * A new command or set of gains from set(), or new settings from use(), always runs right away.
     *
     * @return whether it ran; false when it skipped for updatePeriodSeconds
     */
    public boolean update() {
        MotorSettings s = settings;
        long now = System.nanoTime();
        if (!restart && (now - lastUpdateNanos) * 1e-9 < s.updatePeriodSeconds) {
            return false;
        }
        run(s, now);
        return true;
    }

    private void run(MotorSettings s, long now) {
        // No time has passed on the first run; counting from the constructor would include init.
        double dt = hasRun ? Math.min((now - lastUpdateNanos) * 1e-9, s.maxLoopSeconds) : 0;
        hasRun = true;
        lastUpdateNanos = now;
        readEncoder(s);
        controller.setGains(s.getGains(gainSet));
        controller.setLoopSettings(s.loopSettings);

        if (restart) {
            restart = false;
            controller.reset();
            velocityRamp.reset(velocity);
            profileSetpoint.set(position, velocity, 0);
        }

        OutputLimits output = s.outputLimits;
        switch (type) {
            case POWER: {
                setZeroPower(zeroPower(output.stopMode));
                double limitedPower = limitPower(target, s);
                volts = limitedPower * battery.get();
                writePower(limitedPower, output);
                return;
            }
            case VOLTS:
                outputVolts(target, s);
                return;
            case SPIN:
                outputVolts(controller.calculate(target, velocity, commandAcceleration,
                        target, commandAcceleration, position, dt), s);
                return;
            case RAMP: {
                double rate = commandAcceleration > 0 ? commandAcceleration : s.glideLimits.maxAcceleration;
                if (rate > 0) {
                    velocityRamp.maxRate = rate;
                    velocityRamp.calculate(target, dt);
                } else {
                    // No ramp rate at all means no ramp, not a ramp that never moves.
                    velocityRamp.reset(target);
                }
                double setpoint = velocityRamp.getValue();
                double setpointRate = velocityRamp.getRate();
                outputVolts(controller.calculate(setpoint, velocity, setpointRate,
                        setpoint, setpointRate, position, dt), s);
                return;
            }
            case HOLD:
                outputVolts(controller.calculate(target, position, toPositionRate(feedforwardVelocity, s),
                        feedforwardVelocity, 0, position, dt), s);
                return;
            case GLIDE:
                profileGoal.set(target, 0, 0);
                TrapezoidProfile.step(dt, profileSetpoint, profileGoal,
                        s.glideLimits.maxVelocity, s.glideLimits.maxAcceleration, profileSetpoint);
                outputVolts(controller.calculate(profileSetpoint.position, position, profileSetpoint.velocity,
                        profileSetpoint.velocity, profileSetpoint.acceleration, position, dt), s);
                return;
            case COAST:
                stop(DcMotor.ZeroPowerBehavior.FLOAT, output);
                return;
            case BRAKE:
                stop(DcMotor.ZeroPowerBehavior.BRAKE, output);
                return;
            default:
                stop(zeroPower(output.stopMode), output);
        }
    }

    private void readEncoder(MotorSettings s) {
        DcMotorEx leader = motors[0];
        double positionPerTick = s.encoderUnits.positionPerTick;
        double velocityPerTick = s.encoderUnits.velocityPerTickPerSecond;
        position = toPosition(leader.getCurrentPosition(), s);
        velocity = leader.getVelocity() * (Double.isNaN(velocityPerTick) ? positionPerTick : velocityPerTick);
    }

    private double toPosition(int ticks, MotorSettings s) {
        return (ticks - zeroTicks) * s.encoderUnits.positionPerTick + zeroPosition;
    }

    // Velocity units to position units per second, which differ when velocityPerTickPerSecond is set.
    private static double toPositionRate(double velocity, MotorSettings s) {
        double velocityPerTick = s.encoderUnits.velocityPerTickPerSecond;
        if (Double.isNaN(velocityPerTick) || velocityPerTick == 0) {
            return velocity;
        }
        return velocity * s.encoderUnits.positionPerTick / velocityPerTick;
    }

    private void stop(DcMotor.ZeroPowerBehavior behavior, OutputLimits output) {
        setZeroPower(behavior);
        volts = 0;
        writePower(0, output);
    }

    private void outputVolts(double requested, MotorSettings s) {
        OutputLimits output = s.outputLimits;
        setZeroPower(zeroPower(output.stopMode));
        double limited = Math.max(output.minVolts, Math.min(output.maxVolts, requested));
        volts = travelLimit(limited, s.travelLimits);
        writePower(battery.toPower(volts), output);
    }

    // The same voltage range and travel limits, for Power.
    private double limitPower(double requested, MotorSettings s) {
        OutputLimits output = s.outputLimits;
        double inverseVolts = battery.getInverse();
        double limited = Math.max(output.minVolts * inverseVolts,
                Math.min(output.maxVolts * inverseVolts, requested));
        return Math.max(-1, Math.min(1, travelLimit(limited, s.travelLimits)));
    }

    private double travelLimit(double output, TravelLimits limits) {
        if ((output > 0 && position >= limits.max) || (output < 0 && position <= limits.min)) {
            return 0;
        }
        return output;
    }

    private void writePower(double newPower, OutputLimits output) {
        boolean small = Math.abs(newPower - power) < output.powerDeadband;
        boolean endpoint = newPower == 0 || Math.abs(newPower) == 1;
        if (newPower == power || (small && !endpoint)) {
            return;
        }
        power = newPower;
        for (DcMotorEx motor : motors) {
            motor.setPower(power);
        }
    }

    private static DcMotor.ZeroPowerBehavior zeroPower(StopMode mode) {
        return mode == StopMode.COAST ? DcMotor.ZeroPowerBehavior.FLOAT : DcMotor.ZeroPowerBehavior.BRAKE;
    }

    // Changing it is a hub command per motor, so only when it changes.
    private void setZeroPower(DcMotor.ZeroPowerBehavior behavior) {
        if (behavior == appliedZeroPower) {
            return;
        }
        appliedZeroPower = behavior;
        for (DcMotorEx motor : motors) {
            motor.setZeroPowerBehavior(behavior);
        }
    }

    // ---- State ----

    /**
     * Makes the current spot read as this position, without resetting the encoder (which would
     * cost a mode change and stop the motors). For homing against a hard stop or a limit switch.
     * This spot keeps reading as newPosition if positionPerTick is changed later.
     */
    public void resetPosition(double newPosition) {
        int ticks = motors[0].getCurrentPosition();
        if (type == CommandType.HOLD || type == CommandType.GLIDE) {
            controller.shiftMeasured(newPosition - toPosition(ticks, settings));
        }
        zeroTicks = ticks;
        zeroPosition = newPosition;
        position = newPosition;
        profileSetpoint.set(newPosition, 0, 0);
    }

    /**
     * Whether the position or velocity is within tolerance of the target, for Spin, Ramp,
     * Hold and Glide. Glide also has to have finished its profile. Always false for Volts,
     * Power, Stop, Coast and Brake.
     */
    public boolean isAtTarget(double tolerance) {
        switch (type) {
            case SPIN:
            case RAMP:
                return Math.abs(target - velocity) <= tolerance;
            case HOLD:
                return Math.abs(target - position) <= tolerance;
            case GLIDE:
                return profileSetpoint.position == target && Math.abs(target - position) <= tolerance;
            default:
                return false;
        }
    }

    /** The kind of command running now. */
    public CommandType getCommandType() {
        return type;
    }

    /** The set of gains in use: 0, 1 or 2. */
    public int getGainSet() {
        return gainSet;
    }

    /** The last command's target: power, volts, velocity or position. */
    public double getTarget() {
        return target;
    }

    /** The measured position, in position units, as of the last update(). */
    public double getPosition() {
        return position;
    }

    /** The measured velocity, in velocity units, as of the last update(). */
    public double getVelocity() {
        return velocity;
    }

    /** Where the profile says the mechanism should be right now. The target for other commands. */
    public double getSetpointPosition() {
        return type == CommandType.GLIDE ? profileSetpoint.position : target;
    }

    /** The velocity the profile or ramp says the mechanism should have right now. */
    public double getSetpointVelocity() {
        if (type == CommandType.GLIDE) {
            return profileSetpoint.velocity;
        }
        return type == CommandType.RAMP ? velocityRamp.getValue() : target;
    }

    /** The volts asked for after limits, before dividing by the battery. For Power, the power times the battery. */
    public double getVolts() {
        return volts;
    }

    /** The power last written to the motors, -1 to 1. */
    public double getPower() {
        return power;
    }

    /** The controller, for each term on telemetry while tuning. */
    public PIDSVAController getController() {
        return controller;
    }

    /** The battery reading this motor compensates with. */
    public BatteryVoltage getBattery() {
        return battery;
    }
}
