# Commands

A command tells a `VoltageMotor` what to do. Pass one to `set()`, then call `update()` once per loop:

```java
flywheel.set(new Spin(3200));
flywheel.update();
```

There are nine, all in `io.github.davidsigreat.volta.commands`:

| Command | What the mechanism does | Good for |
|---|---|---|
| `Glide(position)` | Moves smoothly to a position, then stays there | Lifts, arms, slides, big turret moves |
| `Hold(position)` | Stays at a position, with no profile | Keeping still, small moves, tracking |
| `Ramp(velocity)` | Changes speed at a steady rate, then holds it | Spinning up flywheels |
| `Spin(velocity)` | Gets to a speed right away and holds it | Flywheels already near their speed |
| `Volts(volts)` | Gets a fixed number of volts | Intakes, driving by stick, measuring kS and kV |
| `Power(power)` | Gets plain motor power, -1 to 1 | Old code, quick tests |
| `Stop()` | Gets no power, and brakes or coasts as `stopMode` says | Turning a mechanism off |
| `Coast()` | Gets no power and turns freely | Letting a flywheel spin down |
| `Brake()` | Gets no power and resists being turned | Keeping a light mechanism in place |

## Keep one command and update it

Make the command once, then change its target with `to()`. It returns the same object, so it fits inside `set()` and makes no garbage:

```java
private final Glide liftGlide = new Glide(0);

// loop()
lift.set(liftGlide.to(targetHeight));
lift.update();
```

`set()` reads the values at that moment. If you change the command afterwards, call `set()` again.

## Extras

| Command | Method | What it's for |
|---|---|---|
| `Hold` | `movingAt(velocity)` | The target is moving at this speed |
| `Ramp` | `atRate(rate)` | Change speed this fast. 0 uses `glideLimits.maxAcceleration` |
| `Spin` | `acceleratingAt(acceleration)` | The target speed is changing this fast |
| `Glide`, `Hold`, `Ramp`, `Spin` | `withGains(n)` | Use `gains0`, `gains1` or `gains2`. See [settings](settings.md#sets-of-gains) |

## Moving to a position

**`Glide`** is the one to start with. It speeds up at `glideLimits.maxAcceleration`, travels at up to `glideLimits.maxVelocity`, and slows down to stop on target. kV and kA supply most of the volts from that plan, so kP only fixes what's left over.

```java
lift.set(liftGlide.to(28));
lift.getSetpointPosition();   // where the plan says the lift should be now
lift.isAtTarget(0.5);         // finished, and within 0.5 in?
```

You can change the target on the way. The plan continues from where it is, so the lift doesn't jerk or stop first.

**`Hold`** skips the plan and corrects the whole error at once. That's right for staying still and for small corrections, and too rough for a big move. Two things to know:

- **Moving targets need `movingAt()`.** For a turret that aims while the robot drives, pass how fast the angle is changing. Without it, the turret trails behind, and kD holds it back.
- **kS does nothing by default.** Set the gains to `FrictionMode.ERROR` with a `staticDeadband`, so kS helps close the last bit of error. See [friction mode](gains-and-tuning.md#friction-mode).

## Holding a speed

**`Ramp`** starts from the measured speed and changes it at a steady rate. kA covers the extra volts that takes, and the battery isn't hit with one big step.

```java
flywheel.set(flywheelRamp.to(3200).atRate(6000));   // RPM, RPM per second
flywheel.isAtTarget(50);                            // within 50 RPM?
```

**`Spin`** asks for the final speed immediately. From a standstill that means a large error and a hard push from kP, so it's best when the wheel is already close.

## What happens in a loop

1. `set()` notes the command. It's cheap, so call it as often as you like.
2. `update()` reads the encoder.
3. If the kind of command or the set of gains changed, the integral and derivative are cleared, and any ramp or profile starts from the measured position and speed. A new target alone doesn't do this.
4. The controller works out the volts: feedforward plus PID.
5. The voltage range and travel limits are applied.
6. The volts are divided by the battery voltage and sent to the motors.

## Homing

`resetPosition(p)` makes the current spot read as `p`. It doesn't touch the hub's encoder, because resetting that stops the motors. The homed spot still reads as `p` if you change `positionPerTick` live.

```java
if (limitSwitch.isPressed()) {
    lift.resetPosition(0);
}
```

## Reading state

| Method | Returns |
|---|---|
| `getPosition()`, `getVelocity()` | What the encoder says, in your units |
| `getTarget()` | The target of the last command |
| `getSetpointPosition()`, `getSetpointVelocity()` | Where the plan or ramp is now |
| `isAtTarget(tolerance)` | Close enough? For `Glide`, the move must also be finished |
| `getVolts()` | Volts after limits, for every command |
| `getPower()` | Power last sent |
| `getCommandType()`, `getGainSet()` | What's running, and with which gains |
| `getController().getProportionalVolts()` etc. | Each part of the output, for tuning |
