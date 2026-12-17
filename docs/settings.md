# Settings

`MotorSettings` holds everything about how one mechanism runs. Here's an arm, in degrees:

```java
public static MotorSettings ARM_SETTINGS = new MotorSettings()
        .withGains0(new Gains(0.05, 0, 0.002, 0.2, 0.02, 0.001, 0.6)
                .withGravityModel(GravityModel.COSINE))
        .withLoopSettings(new LoopSettings().withArmHorizontal(0, Math.PI / 180))
        .withEncoderUnits(new EncoderUnits().withPositionPerTick(360.0 / (28 * 50.9)))
        .withTravelLimits(new TravelLimits().withRange(-30, 120))
        .withGlideLimits(new GlideLimits(180, 540));

VoltageMotor arm = new VoltageMotor(battery, ARM_SETTINGS, armMotor);
```

Every field is public, so you can also set them one at a time:

```java
settings.gains0.kP = 0.05;
settings.outputLimits.minVolts = 0;
```

The motor **reads your object on every `update()`**; it doesn't make a copy. Change a field from code, Panels or FTC Dashboard and the next loop uses it. To swap the whole object, call `motor.use(otherSettings)`.

The classes are in `io.github.davidsigreat.volta.settings`.

| Field | Class | What it's for |
|---|---|---|
| `gains0`, `gains1`, `gains2` | `Gains` | Three sets of gains |
| `encoderUnits` | `EncoderUnits` | Turning ticks into your units |
| `glideLimits` | `GlideLimits` | How fast `Glide` and `Ramp` go |
| `travelLimits` | `TravelLimits` | How far the mechanism can go |
| `outputLimits` | `OutputLimits` | Voltage range, stopping, and skipped writes |
| `loopSettings` | `LoopSettings` | Arm angle, integral and derivative options |
| `maxLoopSeconds` | `double` | The longest loop time the math will believe. Default 0.1 |
| `updatePeriodSeconds` | `double` | Run the control at most this often. Calls in between do nothing, not even the encoder read. Default 0, every call |

## Sets of gains

A lift with a game piece is heavier than an empty one, so one set of gains doesn't fit both. Give it two, and pick one with `withGains(n)`:

```java
public static MotorSettings LIFT_SETTINGS = new MotorSettings()
        .withGains0(new Gains(0.8, 0, 0, 0.15, 0.12, 0.004, 0.35))    // empty
        .withGains1(new Gains(1.0, 0, 0, 0.15, 0.12, 0.006, 0.55));   // carrying a game piece

// loop()
lift.set(liftGlide.to(28).withGains(hasGamePiece ? 1 : 0));
```

Commands use `gains0` if you don't pick. Another good use is a turret with gentle gains for big moves and stiffer ones for tracking.

Switching sets clears the integral and derivative, the same as switching commands.

## Gains

| Field | Default | What it does |
|---|---|---|
| `kP`, `kI`, `kD`, `kS`, `kV`, `kA`, `kG` | 0 | The gains, in volts. See [gains and tuning](gains-and-tuning.md) |
| `gravityModel` | `CONSTANT` | `CONSTANT` for lifts. `COSINE` for arms, where gravity changes with the angle |
| `frictionMode` | `VELOCITY` | `VELOCITY` pushes kS the way the target is moving. `ERROR` pushes it toward the target, which `Hold` needs |

Build one with `new Gains(kP, kI, kD, kS, kV, kA)`, add `kG` at the end, or start from `new Gains()` and use `withKP()` and the rest.

## EncoderUnits

| Field | Default | What it does |
|---|---|---|
| `positionPerTick` | 1 | Position units in one tick |
| `velocityPerTickPerSecond` | same as `positionPerTick` | Velocity units in one tick per second. `60.0 / ticksPerRev` gives RPM |

## GlideLimits

| Field | Default | What it does |
|---|---|---|
| `maxVelocity` | 0 | Top speed of a `Glide`, in position units per second |
| `maxAcceleration` | 0 | How quickly a `Glide` speeds up and slows down. `Ramp` uses it too, unless you call `atRate()` |

If either is 0, `Glide` goes straight to the target like `Hold`.

Pick a `maxVelocity` the motors can reach on a low battery, about `(10 - kS - kG) / kV`. Any higher and the mechanism falls behind the plan.

## TravelLimits

| Field | Default | What it does |
|---|---|---|
| `min` | -∞ | At or below this, the motors won't push further down |
| `max` | +∞ | At or above this, the motors won't push further up |

`withRange(min, max)` sets both. The mechanism can always drive back into range. At a limit, the motors still get kG, so a lift at the top holds there instead of sagging. A `Hold` or `Glide` target past a limit goes to the limit instead.

## OutputLimits

| Field | Default | What it does |
|---|---|---|
| `minVolts` | -∞ | The most volts in reverse, as a negative number. 0 means never drive backwards |
| `maxVolts` | +∞ | The most volts forward |
| `stopMode` | `BRAKE` | `BRAKE` or `COAST`: what `Stop` does, and how the motors behave at zero power |
| `powerDeadband` | 0.002 | Power changes smaller than this aren't sent |

`withVoltRange(min, max)` sets both voltages.

## LoopSettings

These apply to all three sets of gains.

| Field | Default | What it does |
|---|---|---|
| `armHorizontalPosition` | 0 | For `COSINE`: the position where the arm is level |
| `positionToRadians` | 1 | For `COSINE`: `Math.PI / 180` if you use degrees |
| `staticDeadband` | 0 | For `ERROR`: no kS when the error is smaller than this, so it doesn't chatter |
| `integralZone` | +∞ | kI only builds up when the error is smaller than this |
| `maxIntegralVolts` | 2 | The most volts kI can add |
| `derivativeFilter` | 1 | Smoothing for kD, from 0 to 1. Lower is smoother |

Set them with `withArmHorizontal(position, toRadians)`, `withStaticDeadband()`, `withIntegralLimits(zone, maxVolts)` and `withDerivativeFilter()`.
