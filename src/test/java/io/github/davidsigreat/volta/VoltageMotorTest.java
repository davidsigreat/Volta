package io.github.davidsigreat.volta;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.VoltageSensor;

import org.junit.Test;

import java.lang.reflect.Proxy;

import io.github.davidsigreat.volta.commands.Glide;
import io.github.davidsigreat.volta.commands.Hold;
import io.github.davidsigreat.volta.commands.Power;
import io.github.davidsigreat.volta.commands.Ramp;
import io.github.davidsigreat.volta.commands.Spin;
import io.github.davidsigreat.volta.commands.Volts;
import io.github.davidsigreat.volta.settings.EncoderUnits;
import io.github.davidsigreat.volta.settings.FrictionMode;
import io.github.davidsigreat.volta.settings.Gains;
import io.github.davidsigreat.volta.settings.GlideLimits;
import io.github.davidsigreat.volta.settings.MotorSettings;
import io.github.davidsigreat.volta.settings.OutputLimits;
import io.github.davidsigreat.volta.settings.TravelLimits;

// Runs VoltageMotor on a fake motor and a battery that always reads 12 V.
public class VoltageMotorTest {

    private static class FakeMotor {
        int ticks = 0;
        double ticksPerSecond = 0;
        double power = 0;

        final DcMotorEx motor = (DcMotorEx) Proxy.newProxyInstance(
                DcMotorEx.class.getClassLoader(), new Class<?>[]{DcMotorEx.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getCurrentPosition":
                            return ticks;
                        case "getVelocity":
                            return ticksPerSecond;
                        case "setPower":
                            power = (double) args[0];
                            return null;
                        case "setMode":
                        case "setZeroPowerBehavior":
                            return null;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    private final FakeMotor fake = new FakeMotor();
    private final MotorSettings settings = new MotorSettings();

    private VoltageMotor makeMotor() {
        VoltageSensor sensor = (VoltageSensor) Proxy.newProxyInstance(
                VoltageSensor.class.getClassLoader(), new Class<?>[]{VoltageSensor.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getVoltage")) {
                        return 12.0;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        return new VoltageMotor(new BatteryVoltage(sensor), settings, fake.motor);
    }

    // Lets some time pass first, so dt isn't 0.
    private static void updateLater(VoltageMotor motor) throws InterruptedException {
        Thread.sleep(5);
        motor.update();
    }

    @Test
    public void powerVoltsAreAfterLimits() {
        settings.withOutputLimits(new OutputLimits().withVoltRange(-6, 6))
                .withTravelLimits(new TravelLimits().withRange(0, 100));
        VoltageMotor motor = makeMotor();

        motor.set(new Power(0.25));
        motor.update();
        assertEquals(3, motor.getVolts(), 1e-9);

        motor.set(new Power(1));
        motor.update();
        assertEquals(6, motor.getVolts(), 1e-9);
        assertEquals(0.5, fake.power, 1e-9);

        fake.ticks = 100;
        motor.update();
        assertEquals(0, motor.getVolts(), 0);
        assertEquals(0, fake.power, 0);
    }

    @Test
    public void targetStepsDontKickThroughKD() throws InterruptedException {
        settings.withGains0(new Gains().withKD(1));
        VoltageMotor motor = makeMotor();

        motor.set(new Hold(0));
        motor.update();
        motor.set(new Hold(100));
        updateLater(motor);
        assertEquals(0, motor.getController().getDerivativeVolts(), 0);

        motor.set(new Spin(0));
        motor.update();
        motor.set(new Spin(3000));
        updateLater(motor);
        assertEquals(0, motor.getController().getDerivativeVolts(), 0);
    }

    @Test
    public void positionFeedforwardIsConvertedForKD() throws InterruptedException {
        settings.withGains0(new Gains().withKD(1).withKV(1)).withEncoderUnits(new EncoderUnits()
                .withPositionPerTick(2).withVelocityPerTickPerSecond(0.5));
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(0).movingAt(3));
        motor.update();
        updateLater(motor);
        // 3 velocity units are 6 ticks/s, so 12 position units/s; kV still gets the 3.
        assertEquals(12, motor.getController().getDerivativeVolts(), 1e-9);
        assertEquals(3, motor.getController().getFeedforwardVolts(), 1e-9);
    }

    @Test
    public void homingDoesntKickThroughKD() throws InterruptedException {
        settings.withGains0(new Gains().withKD(1)).withGlideLimits(new GlideLimits(40, 120));
        fake.ticks = 500;
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(500));
        motor.update();
        motor.resetPosition(0);
        updateLater(motor);
        assertEquals(0, motor.getPosition(), 0);
        assertEquals(0, motor.getController().getDerivativeVolts(), 1e-9);

        motor.set(new Glide(0));
        motor.update();
        motor.resetPosition(20);
        motor.set(new Glide(20));
        updateLater(motor);
        assertEquals(0, motor.getController().getDerivativeVolts(), 1e-9);
    }

    @Test
    public void homedSpotStaysPutWhenUnitsChange() {
        fake.ticks = 1000;
        VoltageMotor motor = makeMotor();
        motor.resetPosition(-30);
        motor.update();
        assertEquals(-30, motor.getPosition(), 0);

        settings.encoderUnits.positionPerTick = 0.1;
        motor.update();
        assertEquals(-30, motor.getPosition(), 0);

        fake.ticks = 1100;
        motor.update();
        assertEquals(-20, motor.getPosition(), 1e-9);
    }

    @Test
    public void firstUpdateIgnoresTimeSinceConstruction() throws InterruptedException {
        settings.withGains0(new Gains().withKI(1));
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(10));
        updateLater(motor);
        assertEquals(0, motor.getController().getIntegralVolts(), 0);
        updateLater(motor);
        assertTrue(motor.getController().getIntegralVolts() > 0);
    }

    @Test
    public void velocityWithNoRampRateGoesStraightToTarget() throws InterruptedException {
        settings.withGains0(new Gains().withKV(0.001).withKA(1).withKD(1));
        VoltageMotor motor = makeMotor();
        motor.set(new Ramp(3000));
        motor.update();
        assertEquals(3000, motor.getSetpointVelocity(), 0);
        updateLater(motor);
        // Just kV: a step has no acceleration for kA or kD to act on.
        assertEquals(3, motor.getVolts(), 1e-9);
    }

    @Test
    public void holdingAPositionNeedsErrorSignForKS() {
        settings.withGains0(new Gains().withKS(0.5));
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(10));
        motor.update();
        assertEquals(0, motor.getVolts(), 0);

        settings.gains0.frictionMode = FrictionMode.ERROR;
        motor.update();
        assertEquals(0.5, motor.getVolts(), 0);
    }

    // ---- Fixes from the 0.4.0 review ----

    @Test
    public void topLimitStillHoldsUpAgainstGravity() throws InterruptedException {
        settings.withGains0(new Gains(0.8, 0, 0, 0, 0, 0, 1.0))
                .withTravelLimits(new TravelLimits().withRange(0, 30));
        fake.ticks = 30;
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(31));
        motor.update();
        // kG, but nothing more upward.
        assertEquals(1.0, motor.getVolts(), 1e-9);

        // At the bottom, nothing pushes further down: just kG, holding it where it is.
        fake.ticks = 0;
        motor.set(new Hold(-5));
        updateLater(motor);
        assertEquals(1.0, motor.getVolts(), 1e-9);
    }

    @Test
    public void homingEveryLoopDoesntHoldUpAGlide() throws InterruptedException {
        settings.withGlideLimits(new GlideLimits(40, 80));
        VoltageMotor motor = makeMotor();
        motor.set(new Glide(28));
        motor.update();
        for (int i = 0; i < 20; i++) {
            motor.resetPosition(0); // the bottom switch is still pressed
            updateLater(motor);
        }
        assertTrue("setpoint " + motor.getSetpointPosition(), motor.getSetpointPosition() > 0.3);
        assertTrue(motor.getSetpointVelocity() > 0);
    }

    @Test
    public void aBadNumberIsIgnored() throws InterruptedException {
        // No ramp rate, so Ramp goes straight to its target.
        settings.withGains0(new Gains().withKV(1).withKP(1));
        VoltageMotor motor = makeMotor();

        Ramp ramp = new Ramp(10);
        motor.set(ramp);
        motor.update();
        motor.set(ramp.to(Double.NaN));
        updateLater(motor);
        motor.set(ramp.to(10));
        updateLater(motor);
        assertEquals(10, motor.getSetpointVelocity(), 1e-9);

        Hold hold = new Hold(10);
        motor.set(hold.movingAt(Double.NaN));
        updateLater(motor);
        assertFalse(Double.isNaN(motor.getVolts()));
        motor.set(hold.to(Double.POSITIVE_INFINITY).movingAt(0));
        updateLater(motor);
        assertEquals(10, motor.getTarget(), 0);
        assertFalse(Double.isNaN(fake.power));
    }

    @Test
    public void glideStartsFromTheMeasuredSpeedInItsOwnUnits() {
        // Positions in inches, velocities in RPM of a 28 tick motor: 1 tick/s is 0.01 in/s or 60/28 RPM.
        settings.withEncoderUnits(new EncoderUnits().withPositionPerTick(0.01)
                .withVelocityPerTickPerSecond(60.0 / 28)).withGlideLimits(new GlideLimits(40, 80));
        fake.ticksPerSecond = 1000; // 10 in/s, about 2143 RPM
        VoltageMotor motor = makeMotor();
        motor.set(new Glide(100));
        motor.update();
        assertEquals(1000 * 60.0 / 28, motor.getSetpointVelocity(), 1e-6);
    }

    @Test
    public void integralDoesntWindUpWhileTheOutputIsMaxedOut() throws InterruptedException {
        settings.withGains0(new Gains(5, 1, 0, 0, 0, 0))
                .withOutputLimits(new OutputLimits().withVoltRange(-6, 6));
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(100));
        motor.update();
        runForCount(motor, 30);
        assertEquals(6, motor.getVolts(), 0);
        assertEquals(0, motor.getController().getIntegralVolts(), 1e-9);
    }

    private static void runForCount(VoltageMotor motor, int loops) throws InterruptedException {
        for (int i = 0; i < loops; i++) {
            updateLater(motor);
        }
    }

    @Test
    public void positionTargetsStayInsideTravelLimits() {
        settings.withTravelLimits(new TravelLimits().withRange(0, 30));
        fake.ticks = 30;
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(40));
        motor.update();
        assertTrue(motor.isAtTarget(0.5));
        assertEquals(30, motor.getSetpointPosition(), 0);
        assertEquals(40, motor.getTarget(), 0);
    }

    @Test
    public void setpointsAreOnlyForCommandsThatHaveThem() {
        VoltageMotor motor = makeMotor();
        motor.set(new Hold(10).movingAt(3));
        motor.update();
        assertEquals(10, motor.getSetpointPosition(), 0);
        assertEquals(3, motor.getSetpointVelocity(), 0);

        motor.set(new Spin(500));
        motor.update();
        assertTrue(Double.isNaN(motor.getSetpointPosition()));
        assertEquals(500, motor.getSetpointVelocity(), 0);

        motor.set(new Volts(4));
        motor.update();
        assertTrue(Double.isNaN(motor.getSetpointPosition()));
        assertTrue(Double.isNaN(motor.getSetpointVelocity()));
    }
}
