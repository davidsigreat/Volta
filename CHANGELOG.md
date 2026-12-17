# Changelog

## 0.4.1 (2026-12-16)

Bug fixes. No API changes, but read the last two if you graph setpoints or use kI.

- `Glide` no longer jumps when a new target is too close to stop for, or `maxVelocity` is lowered mid-move. It slows down, overshoots a little and comes back.
- At a travel limit, the motors still get kG, so a lift at the top holds instead of sagging. `Hold` and `Glide` targets past a limit go to the limit.
- `resetPosition()` no longer restarts a running `Glide`, so homing on a switch every loop doesn't hold it back.
- A NaN or infinite target, `movingAt()` or rate is ignored, and the last good value is kept. Before, it could stick in `Ramp` and `Hold`.
- `Glide` with `velocityPerTickPerSecond` set: the profile starts from the measured speed in the right units, and kV and kA get velocity units.
- `gradlew` is executable, for building on Mac and Linux.
- kI stops building up while the output is held back by the voltage range, a travel limit or the battery. Less overshoot after a long push.
- `getSetpointVelocity()` is `movingAt()` for `Hold`, and both setpoints are NaN for commands that don't have them (they used to return the target, even a speed as a position).

## 0.4.0 (2026-12-16)

Volta has its own names now. Nothing about how the control works has changed, but code written for 0.3.0 needs these updates:

| 0.3.0 | 0.4.0 |
|---|---|
| packages `controls`, `configs` | `commands`, `settings` |
| the profiled position request and its config | `Glide`, `GlideLimits` (`maxVelocity`, `maxAcceleration`) |
| the ramped velocity request, `withAcceleration(a)` | `Ramp`, `atRate(a)` |
| `PositionVoltage`, `withVelocity(v)` | `Hold`, `movingAt(v)` |
| `VelocityVoltage`, `withAcceleration(a)` | `Spin`, `acceleratingAt(a)` |
| `VoltageOut`, `DutyCycleOut` | `Volts`, `Power` |
| `NeutralOut`, `CoastOut`, `StaticBrake` | `Stop`, `Coast`, `Brake` |
| `withPosition(x)`, `withVelocity(x)`, `withOutput(x)` for the target | `to(x)` |
| `SlotConfig`, `slot0`, `withSlot(n)` | `Gains`, `gains0`, `withGains(n)` |
| `VoltageMotorConfig`, `motor.apply()`, `getConfig()` | `MotorSettings`, `motor.use()`, `getSettings()` |
| `MotorOutputConfig`, `withPeakVolts(forward, reverse)` | `OutputLimits`, `withVoltRange(min, max)`. **The order is swapped.** |
| `SoftLimitConfig`, `withLimits(reverse, forward)` | `TravelLimits`, `withRange(min, max)` |
| `FeedbackConfig`, `ClosedLoopConfig` | `EncoderUnits`, `LoopSettings` |
| `NeutralMode`, `GravityType`, `StaticSign` | `StopMode`, `GravityModel` (`CONSTANT`, `COSINE`), `FrictionMode` |
| `ControlRequest`, `ControlMode` | `MotorCommand`, `CommandType` |
| `getControlMode()`, `getSlotNumber()` | `getCommandType()`, `getGainSet()` |

- Rewrote the guides for commands and settings.
- Added the WPILib license notice for `TrapezoidProfile`, which is adapted from WPILib's.

## 0.3.0 (2026-12-14)

- kD no longer kicks when the target of `PositionVoltage` or `VelocityVoltage` steps. It now acts on the target's velocity (or acceleration) minus the measured one, instead of the change in error. If you track a moving target with `PositionVoltage` and kD, pass its velocity with `withVelocity()`, or kD will hold the mechanism back.
- `PIDSVAController.calculatePosition()` and `calculateVelocity()` do the same. `calculate()` still uses the change in error, and has a new version that takes the target's rate.
- `getVolts()` is after limits for `DutyCycleOut` too.
- `resetPosition()` holds when `positionPerTick` is changed live: the homed spot keeps its position.
- The first `update()` no longer counts the time since the constructor, so it doesn't bump the integral or ramp.
- The ramped velocity request with no ramp rate steps straight to the target, without a one-loop kA spike.
- Docs: `PositionVoltage` needs `StaticSign.ERROR` for kS to help it hold.

## 0.2.0 (2026-12-09)

- `VoltageMotorConfig.updatePeriodSeconds`: `update()` calls sooner than this after the last run do nothing, so a slow mechanism skips its encoder read and motor writes in between. A new control, slot or config still runs right away. 0 (the default) runs every call.
- `VoltageMotor.update()` returns whether it ran.
- `BatteryVoltage(HardwareMap)` reads the hub plugged in over USB (the Control Hub) instead of whichever sensor comes first, since a hub over RS485 is slower to read. New `BatteryVoltage(VoltageSensor)` to pick one.

## 0.1.0 (2026-11-10)

First version, extracted from FTC 22536's robot code for the 2026-2027 BIOBUZZ season.

- `VoltageMotor` with one `set(request)` for every control, and `update()` once per loop. Followers, peak voltages, soft limits, position reset, and skipped tiny writes.
- Control requests: `DutyCycleOut`, `VoltageOut`, `VelocityVoltage`, a ramped velocity request, `PositionVoltage`, a profiled position request, `NeutralOut`, `CoastOut` and `StaticBrake`.
- `VoltageMotorConfig`, read live every loop, with three gain slots (`SlotConfig`) and `ClosedLoopConfig`, `FeedbackConfig`, `MotorOutputConfig`, `SoftLimitConfig` and the motion profile limits.
- `PIDSVAController`: kS/kV/kA/kG feedforward and PID feedback in volts, with elevator and arm cosine gravity, velocity or error kS sign, integral zone and cap, and a filtered derivative.
- `TrapezoidProfile`: motion profiles that restart cleanly when the goal changes.
- `SlewRateLimiter` and `BatteryVoltage`.
- Javadoc on every public class, method and field, and guides in `docs/`.
- Unit tests for the controller, profile, ramp, control requests and slots.
