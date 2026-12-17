# Volta

Voltage-compensated motor control for FTC.

Volta drives your motors in **volts**, not power. Tell it what you want the mechanism to do: hold 3200 RPM, move the lift to 28 inches, or keep the arm level. A feedforward + PID loop works out the volts, then divides by the measured battery voltage. The same gains work at 13.8 V at the start of a match and at 12 V at the end.

```java
lift.set(new Glide(28));   // move to 28 inches along a smooth profile
lift.update();             // once per loop
```

> **Status: 0.4.1, early.** Velocity control has run on FTC 22536's shooter flywheel. The position controls are covered by unit tests and simulations but have had little time on a robot, so try them carefully. Expect small API changes before 1.0.
>
> **Coming from 0.3.0 or earlier?** Most names changed. See the [changelog](CHANGELOG.md).

## Features

- **One `set()` for everything.** Pass it a command: `Glide`, `Hold`, `Ramp`, `Spin`, `Volts`, `Power`, `Stop`, `Coast` or `Brake`.
- **One settings object** per mechanism: gains, units, output limits, travel limits and motion profile.
- **Three sets of gains.** Each command picks one, for a lift that's loaded or empty, or a turret making big moves or tracking.
- **PIDSVA+G gains** in volts: kS, kV, kA feedforward, kG for lifts and arms, and kP, kI, kD feedback.
- **Smooth moves** with `Glide`, and the target can change on the way.
- **Followers**, a voltage range and travel limits.
- **Built for loop time:** no objects are made each loop, battery reads are throttled, and motor writes are skipped when nothing changed.
- **Live tuning:** the settings are read every loop, so it works with Panels `@Configurable` and FTC Dashboard `@Config`.

## Install

Add JitPack and Volta to `build.dependencies.gradle`:

```gradle
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.davidsigreat:Volta:v0.4.1'
}
```

Volta builds against FTC SDK 12.0 (Java 8, min SDK 24). The SDK isn't bundled, so it uses the version your project already has.

## Quick start

```java
public static MotorSettings LIFT_SETTINGS = new MotorSettings()
        .withGains0(new Gains(0.8, 0, 0, 0.15, 0.12, 0.004, 0.35))     // kP kI kD kS kV kA kG
        .withEncoderUnits(new EncoderUnits().withPositionPerTick(Math.PI * 1.5 / 384.5))   // inches
        .withTravelLimits(new TravelLimits().withRange(0, 30))
        .withGlideLimits(new GlideLimits(40, 120));                   // in/s, in/s²

VoltageMotor lift = new VoltageMotor(new BatteryVoltage(hardwareMap), LIFT_SETTINGS, leftMotor, rightMotor);
Glide liftGlide = new Glide(0);

// in loop():
lift.set(liftGlide.to(gamepad1.a ? 28 : 0));
lift.update();
```

The [getting started guide](docs/getting-started.md) walks through this step by step.

## Documentation

| Page | What's in it |
|---|---|
| [Getting started](docs/getting-started.md) | Install, bulk caching, your first mechanism |
| [Commands](docs/commands.md) | Every command and when to use it |
| [Settings](docs/settings.md) | Every setting, and sets of gains |
| [Gains and tuning](docs/gains-and-tuning.md) | What each gain does and how to find it |
| [Examples](docs/examples.md) | Flywheel, lift, arm, turret, and the controller on its own |
| [API reference](docs/api.md) | Every public class, method and field |
| [Performance](docs/performance.md) | What costs loop time and how Volta avoids it |

## License

MIT. See [LICENSE](LICENSE). The motion profile is adapted from WPILib; see [third party notices](THIRD_PARTY_NOTICES.md).

Volta is an independent project for the FTC SDK. It is not affiliated with any motor controller vendor.
