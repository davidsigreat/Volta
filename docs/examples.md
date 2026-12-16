# Examples

Every example assumes bulk caching is on (see [getting started](getting-started.md)) and that `update()` is called once per loop. The gains are placeholders. Tune your own with the [tuning guide](gains-and-tuning.md).

## Flywheel

Ramps to a target RPM, holds it on any battery, and coasts down when stopped.

```java
private static final double TICKS_PER_REV = 28;   // goBILDA bare motor

public static MotorSettings FLYWHEEL_SETTINGS = new MotorSettings()
        .withGains0(new Gains(0.007, 0, 0, 0.45, 0.0022, 0.0021))         // volts per RPM
        .withEncoderUnits(new EncoderUnits().withVelocityPerTickPerSecond(60.0 / TICKS_PER_REV))
        .withOutputLimits(new OutputLimits()
                .withStopMode(StopMode.COAST)                            // coast down
                .withVoltRange(0, 12))                                         // never drive it backwards
        .withGlideLimits(new GlideLimits().withMaxAcceleration(6000));      // ramp at 6000 RPM/s

VoltageMotor flywheel = new VoltageMotor(new BatteryVoltage(hardwareMap), FLYWHEEL_SETTINGS,
        hardwareMap.get(DcMotorEx.class, "flywheelLeft"),
        hardwareMap.get(DcMotorEx.class, "flywheelRight"));

private final Ramp spin = new Ramp(0);
private final Stop stop = new Stop();

// loop()
if (gamepad1.right_bumper) {
    flywheel.set(spin.to(3200));
} else {
    flywheel.set(stop);
}
flywheel.update();

boolean readyToShoot = flywheel.isAtTarget(50);
```

A `minVolts` of 0 matters: without it, dropping the target from 3200 to 2000 RPM would drive the motor backwards to slow down, which is hard on the gearbox and the battery.

## Lift (elevator)

Two motors, profiled moves, gravity held by kG, travel limits, and a second set of gains for when it's carrying a game piece.

```java
public static MotorSettings LIFT_SETTINGS = new MotorSettings()
        .withGains0(new Gains(0.8, 0, 0, 0.15, 0.12, 0.004, 0.35))   // empty, inches
        .withGains1(new Gains(1.0, 0, 0, 0.15, 0.12, 0.006, 0.55))   // carrying
        .withEncoderUnits(new EncoderUnits().withPositionPerTick(Math.PI * 1.5 / 384.5))
        .withTravelLimits(new TravelLimits().withRange(0, 30))
        .withGlideLimits(new GlideLimits(40, 120));                // in/s, in/s²

DcMotorEx left = hardwareMap.get(DcMotorEx.class, "liftLeft");
DcMotorEx right = hardwareMap.get(DcMotorEx.class, "liftRight");
right.setDirection(DcMotorSimple.Direction.REVERSE);

VoltageMotor lift = new VoltageMotor(new BatteryVoltage(hardwareMap), LIFT_SETTINGS, left, right);
private final Glide liftGlide = new Glide(0);

// loop()
if (gamepad1.y) liftGlide.to(28);   // high
if (gamepad1.x) liftGlide.to(14);   // mid
if (gamepad1.a) liftGlide.to(0);    // down
lift.set(liftGlide.withGains(hasGamePiece ? 1 : 0));
if (bottomSwitch.isPressed()) lift.resetPosition(0);
lift.update();
```

## Arm

An arm in degrees, with gravity that changes with the angle.

```java
public static MotorSettings ARM_SETTINGS = new MotorSettings()
        .withGains0(new Gains(0.05, 0, 0.002, 0.2, 0.02, 0.001, 0.6)   // kG = volts to hold it level
                .withGravityModel(GravityModel.COSINE))
        .withLoopSettings(new LoopSettings().withArmHorizontal(0, Math.PI / 180))   // 0° is level
        .withEncoderUnits(new EncoderUnits().withPositionPerTick(360.0 / (28 * 50.9)))  // 50.9:1 gearbox
        .withGlideLimits(new GlideLimits(180, 540));                             // deg/s, deg/s²

VoltageMotor arm = new VoltageMotor(new BatteryVoltage(hardwareMap), ARM_SETTINGS,
        hardwareMap.get(DcMotorEx.class, "arm"));
// The encoder reads 0 wherever the arm was at init. If it starts resting at -30°:
arm.resetPosition(-30);

private final Glide armGlide = new Glide(-30);

// loop()
arm.set(armGlide.to(gamepad1.a ? 90 : -30));
arm.update();
```

With `COSINE`, kG is full when the arm is level and zero when it points straight up or down.

## Turret (motor driven)

A turret that tracks a moving target, with one set of gains for big swings and a stiffer one for tracking.

```java
public static MotorSettings TURRET_SETTINGS = new MotorSettings()
        .withGains0(new Gains(0.06, 0, 0.003, 0.25, 0.015, 0.0005))    // big moves
        .withGains1(new Gains(0.12, 0, 0.004, 0.25, 0.015, 0)          // tracking
                .withFrictionMode(FrictionMode.ERROR))                          // kS finishes small corrections
        .withLoopSettings(new LoopSettings().withStaticDeadband(0.5))    // no kS within 0.5°
        .withEncoderUnits(new EncoderUnits().withPositionPerTick(360.0 / (28 * 13.7 * 5)))   // 5:1 ring
        .withTravelLimits(new TravelLimits().withRange(-170, 170))
        .withGlideLimits(new GlideLimits(360, 1440));

VoltageMotor turret = new VoltageMotor(new BatteryVoltage(hardwareMap), TURRET_SETTINGS,
        hardwareMap.get(DcMotorEx.class, "turret"));
private final Glide swing = new Glide(0);
private final Hold track = new Hold(0).withGains(1);

// loop()
double error = angleToGoal() - turret.getPosition();
if (Math.abs(error) > 20) {
    turret.set(swing.to(angleToGoal()));
} else {
    // the goal's angular rate as the robot drives, so kV keeps up with it
    turret.set(track.to(angleToGoal()).movingAt(goalAngleRate()));
}
turret.update();
```

## Sharing one battery reading

`BatteryVoltage` reads the sensor at most every 0.5 s, so sharing one between mechanisms means at most one read per half second for the whole robot:

```java
BatteryVoltage battery = new BatteryVoltage(hardwareMap);
VoltageMotor lift = new VoltageMotor(battery, LIFT_SETTINGS, liftMotor);
VoltageMotor arm = new VoltageMotor(battery, ARM_SETTINGS, armMotor);
```

## The controller on its own

`PIDSVAController` is plain Java. Use it directly for something `VoltageMotor` doesn't cover, like a CRServo with an external encoder or a drivetrain heading loop.

```java
PIDSVAController heading = new PIDSVAController(
        new Gains(4, 0, 0.2, 0.1, 0, 0).withFrictionMode(FrictionMode.ERROR));

// loop(): dt in seconds since the last call
double volts = heading.calculatePosition(targetRadians, currentRadians, 0, 0, dt);
double turnPower = battery.toPower(volts);
```

## A profile on its own

`TrapezoidProfile.step()` is allocation free and can be stepped each loop for anything that needs a smooth setpoint:

```java
TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, 0);
TrapezoidProfile.State goal = new TrapezoidProfile.State(48, 0);

// loop()
TrapezoidProfile.step(dt, setpoint, goal, 30, 60, setpoint);   // 30 in/s, 60 in/s²
// setpoint.position, setpoint.velocity, setpoint.acceleration
boolean done = TrapezoidProfile.isFinished(setpoint, goal);
```
