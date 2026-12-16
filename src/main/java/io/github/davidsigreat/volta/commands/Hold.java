package io.github.davidsigreat.volta.commands;

/**
 * Stays at a position, correcting any error right away with no profile. For keeping still, small
 * corrections and tracking; use Glide for big moves.
 * <p>
 * To follow a target that moves, like a turret aiming while the robot drives, also give its speed
 * with movingAt(). kV then keeps the mechanism up with it, and kD stops holding it back.
 * <p>
 * kS does nothing here by default, because the target isn't moving. Use FrictionMode.ERROR in the
 * gains, with a staticDeadband, so kS pushes toward the target.
 * <pre>
 *   arm.set(new Hold(90));
 *   turret.set(turretHold.to(angle).movingAt(angleRate));
 * </pre>
 */
public class Hold extends MotorCommand {
    /** Position to stay at, in position units. */
    public double position;
    /** How fast the target is moving, in velocity units. 0 if it is still. */
    public double velocity;
    /** Which set of gains to use: 0, 1 or 2. 0 by default. */
    public int gainSet;

    /** Position to stay at, in position units. */
    public Hold(double position) {
        this.position = position;
    }

    /** Changes the target and returns this command, for {@code motor.set(command.to(x))}. */
    public Hold to(double position) {
        this.position = position;
        return this;
    }

    /** Says how fast the target is moving and returns this command. */
    public Hold movingAt(double velocity) {
        this.velocity = velocity;
        return this;
    }

    /** Picks the set of gains, 0, 1 or 2, and returns this command. */
    public Hold withGains(int gainSet) {
        this.gainSet = gainSet;
        return this;
    }

    @Override
    public CommandType getType() {
        return CommandType.HOLD;
    }

    @Override
    public double getTarget() {
        return position;
    }

    @Override
    public double getFeedforwardVelocity() {
        return velocity;
    }

    @Override
    public int getGainSet() {
        return gainSet;
    }
}
