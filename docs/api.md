# API reference

Every public member also has Javadoc, so you can hover over it in Android Studio.

**`io.github.davidsigreat.volta`**
- [VoltageMotor](#voltagemotor)
- [PIDSVAController](#pidsvacontroller)
- [TrapezoidProfile](#trapezoidprofile)
- [SlewRateLimiter](#slewratelimiter)
- [BatteryVoltage](#batteryvoltage)

**`io.github.davidsigreat.volta.commands`**
- [Commands](#commands)

**`io.github.davidsigreat.volta.settings`**
- [Settings classes](#settings-classes)

`BatteryVoltage` and `VoltageMotor` use the FTC SDK. Everything else is plain Java and can be unit tested on a computer.

---

## VoltageMotor

One mechanism: a leader motor, its followers, and the control that drives them.

```java
VoltageMotor(BatteryVoltage battery, MotorSettings settings, DcMotorEx leader, DcMotorEx... followers)
VoltageMotor(BatteryVoltage battery, DcMotorEx leader, DcMotorEx... followers)   // default settings
```

The constructor puts every motor in `RUN_WITHOUT_ENCODER`, because the loop runs in Volta, not on the hub. The leader's encoder still reads.

| Method | Description |
|---|---|
| `void set(MotorCommand command)` | Runs this command from the next `update()` on. Copies its values. |
| `boolean update()` | Reads the encoder, runs the control, writes the motors. Once per loop. Returns false when it skipped for `updatePeriodSeconds`. |
| `void use(MotorSettings settings)` | Switches to other settings, starting fresh |
| `MotorSettings getSettings()` | The settings in use. Edit their fields to change things live. |
| `void resetPosition(double position)` | Makes the current spot read as `position`. A running `Glide` carries on. |
| `boolean isAtTarget(double tolerance)` | Within tolerance of the target. Glide also needs the profile finished. Always false for `Volts`, `Power`, `Stop`, `Coast` and `Brake`. |
| `CommandType getCommandType()` | The kind of command running |
| `int getGainSet()` | The set of gains in use |
| `double getTarget()` | The last command's target |
| `double getPosition()` | Measured position |
| `double getVelocity()` | Measured velocity |
| `double getSetpointPosition()` | Profile position for `Glide`, the target for `Hold`, NaN for the rest |
| `double getSetpointVelocity()` | In velocity units: the profile for `Glide`, the ramp for `Ramp`, the target for `Spin`, `movingAt()` for `Hold`, NaN for the rest |
| `double getVolts()` | Volts asked for, after limits |
| `double getPower()` | Power last written |
| `PIDSVAController getController()` | The controller, for per-term telemetry |
| `BatteryVoltage getBattery()` | The battery reading |

---

## Commands

All extend `MotorCommand`, which has `getType()`, `getTarget()`, `getFeedforwardVelocity()`, `getAcceleration()` and `getGainSet()`. See [commands](commands.md) for when to use each.

| Class | Field for the target | Other fields and methods | `CommandType` |
|---|---|---|---|
| `Glide(position)` | `position` | `gainSet` | `GLIDE` |
| `Hold(position)` | `position` | `velocity` with `movingAt()`, `gainSet` | `HOLD` |
| `Ramp(velocity)` | `velocity` | `rate` with `atRate()`, `gainSet` | `RAMP` |
| `Spin(velocity)` | `velocity` | `acceleration` with `acceleratingAt()`, `gainSet` | `SPIN` |
| `Volts(volts)` | `volts` | | `VOLTS` |
| `Power(power)` | `power` | | `POWER` |
| `Stop()` | | | `STOP` |
| `Coast()` | | | `COAST` |
| `Brake()` | | | `BRAKE` |

`to(x)` changes the target of any command that has one, and `withGains(n)` sets `gainSet`. Both return the command.

---

## Settings classes

See [settings](settings.md) for what each setting does.

| Class | Fields |
|---|---|
| `MotorSettings` | `gains0`, `gains1`, `gains2`, `loopSettings`, `encoderUnits`, `outputLimits`, `travelLimits`, `glideLimits`, `maxLoopSeconds`, `updatePeriodSeconds`; `getGains(int)` |
| `Gains` | `kP`, `kI`, `kD`, `kS`, `kV`, `kA`, `kG`, `gravityModel`, `frictionMode` |
| `LoopSettings` | `staticDeadband`, `armHorizontalPosition`, `positionToRadians`, `integralZone`, `maxIntegralVolts`, `derivativeFilter` |
| `EncoderUnits` | `positionPerTick`, `velocityPerTickPerSecond` |
| `OutputLimits` | `minVolts`, `maxVolts`, `stopMode`, `powerDeadband` |
| `TravelLimits` | `min`, `max` |
| `GlideLimits` | `maxVelocity`, `maxAcceleration` |

| Enum | Values |
|---|---|
| `GravityModel` | `CONSTANT`, `COSINE` |
| `FrictionMode` | `VELOCITY`, `ERROR` |
| `StopMode` | `COAST`, `BRAKE` |

Every field is public, and each class has `with...` methods that set fields and return the object, for building settings in one expression.

---

## PIDSVAController

Feedforward + PID in volts. Keeps state (integral, last error), so use one per mechanism.

```java
PIDSVAController(Gains gains)
PIDSVAController(Gains gains, LoopSettings loopSettings)
```

| Method | Description |
|---|---|
| `double calculate(target, measured, velocity, acceleration, position, dt)` | The general form. Feedback on `target - measured`, feedforward on `velocity` and `acceleration`, gravity at `position`. kD acts on the change in error, so a target step kicks. Returns volts. |
| `double calculate(target, measured, targetRate, velocity, acceleration, position, dt)` | The same, but kD acts on `targetRate` minus the measured rate, so a target step doesn't kick |
| `double calculateVelocity(targetVelocity, measuredVelocity, targetAcceleration, dt)` | Velocity control. The target velocity is also the kV feedforward. |
| `double calculateVelocity(targetVelocity, measuredVelocity, targetAcceleration, measuredPosition, dt)` | The same, with a position for `COSINE` gravity |
| `double calculatePosition(targetPosition, measuredPosition, targetVelocity, targetAcceleration, dt)` | Position control, with feedforward from a profile, or 0 and 0 to just hold. `targetVelocity` is in position units per second, and kD uses it too. |
| `double feedforward(velocity, acceleration, position)` | Just the feedforward, for open loop |
| `double gravity(position)` | Just kG at a position |
| `void reset()` | Clears the integral and error history |
| `getGains()`, `setGains(Gains)` | The gains in use. Setting doesn't reset. |
| `getLoopSettings()`, `setLoopSettings(LoopSettings)` | The shared settings in use |
| `getFeedforwardVolts()`, `getGravityVolts()`, `getProportionalVolts()`, `getIntegralVolts()`, `getDerivativeVolts()` | Each term of the last calculation. Feedforward includes gravity. |
| `double getLastError()` | The last error |

`dt` is in seconds. With `dt <= 0`, the integral and derivative don't update. The gains and loop settings are read every calculation.

---

## TrapezoidProfile

Static methods only.

| Method | Description |
|---|---|
| `static void step(double t, State current, State goal, double maxVelocity, double maxAcceleration, State out)` | Where the motion is `t` seconds after `current`. `out` can be `current`. With a limit of 0 or less, jumps to the goal. If it can't stop on the goal, it slows down, overshoots and comes back. |
| `static boolean isFinished(State setpoint, State goal)` | Reached the goal and stopped |

`TrapezoidProfile.State` has public `position`, `velocity` and `acceleration` fields, the constructors `State()` and `State(position, velocity)`, and `set(position, velocity, acceleration)`.

---

## SlewRateLimiter

```java
SlewRateLimiter(double maxRate, double startValue)
```

| Member | Description |
|---|---|
| `double maxRate` | Units per second, changeable live |
| `double calculate(double target, double dt)` | Steps toward `target` and returns the new value |
| `void reset(double value)` | Jumps to a value, with no rate |
| `double getValue()` | The current value |
| `double getRate()` | How fast it moved on the last step, per second |

---

## BatteryVoltage

```java
BatteryVoltage(HardwareMap hardwareMap)   // the USB hub's sensor (Control Hub); reads once now
BatteryVoltage(VoltageSensor sensor)      // this sensor; reads once now
```

| Member | Description |
|---|---|
| `double get()` | Smoothed voltage, reading the sensor if `readIntervalSeconds` has passed |
| `double getInverse()` | `1 / get()` |
| `double toPower(double volts)` | Volts to motor power, clipped to -1 to 1 |
| `double readIntervalSeconds` | Default 0.5 |
| `double filter` | Smoothing per read, 0 to 1. Default 0.5 |
| `double minVolts` | Floor on readings. Default 9 |
