package io.github.davidsigreat.volta;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.VoltageSensor;

import org.junit.Test;

import java.lang.reflect.Proxy;

import io.github.davidsigreat.volta.configs.FeedbackConfig;
import io.github.davidsigreat.volta.configs.MotionMagicConfig;
import io.github.davidsigreat.volta.configs.MotorOutputConfig;
import io.github.davidsigreat.volta.configs.SlotConfig;
import io.github.davidsigreat.volta.configs.SoftLimitConfig;
import io.github.davidsigreat.volta.configs.StaticSign;
import io.github.davidsigreat.volta.configs.VoltageMotorConfig;
import io.github.davidsigreat.volta.controls.DutyCycleOut;
import io.github.davidsigreat.volta.controls.MotionMagicVelocityVoltage;
import io.github.davidsigreat.volta.controls.MotionMagicVoltage;
import io.github.davidsigreat.volta.controls.PositionVoltage;
import io.github.davidsigreat.volta.controls.VelocityVoltage;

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
    private final VoltageMotorConfig config = new VoltageMotorConfig();

    private VoltageMotor makeMotor() {
        VoltageSensor sensor = (VoltageSensor) Proxy.newProxyInstance(
                VoltageSensor.class.getClassLoader(), new Class<?>[]{VoltageSensor.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getVoltage")) {
                        return 12.0;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        return new VoltageMotor(new BatteryVoltage(sensor), config, fake.motor);
    }

    // Lets some time pass first, so dt isn't 0.
    private static void updateLater(VoltageMotor motor) throws InterruptedException {
        Thread.sleep(5);
        motor.update();
    }

    @Test
    public void dutyCycleVoltsAreAfterLimits() {
        config.withMotorOutput(new MotorOutputConfig().withPeakVolts(6, -6))
                .withSoftLimits(new SoftLimitConfig().withLimits(0, 100));
        VoltageMotor motor = makeMotor();

        motor.set(new DutyCycleOut(0.25));
        motor.update();
        assertEquals(3, motor.getVolts(), 1e-9);

        motor.set(new DutyCycleOut(1));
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
        config.withSlot0(new SlotConfig().withKD(1));
        VoltageMotor motor = makeMotor();

        motor.set(new PositionVoltage(0));
        motor.update();
        motor.set(new PositionVoltage(100));
        updateLater(motor);
        assertEquals(0, motor.getController().getDerivativeVolts(), 0);

        motor.set(new VelocityVoltage(0));
        motor.update();
        motor.set(new VelocityVoltage(3000));
        updateLater(motor);
        assertEquals(0, motor.getController().getDerivativeVolts(), 0);
    }

    @Test
    public void positionFeedforwardIsConvertedForKD() throws InterruptedException {
        config.withSlot0(new SlotConfig().withKD(1).withKV(1)).withFeedback(new FeedbackConfig()
                .withPositionPerTick(2).withVelocityPerTickPerSecond(0.5));
        VoltageMotor motor = makeMotor();
        motor.set(new PositionVoltage(0).withVelocity(3));
        motor.update();
        updateLater(motor);
        // 3 velocity units are 6 ticks/s, so 12 position units/s; kV still gets the 3.
        assertEquals(12, motor.getController().getDerivativeVolts(), 1e-9);
        assertEquals(3, motor.getController().getFeedforwardVolts(), 1e-9);
    }

    @Test
    public void homingDoesntKickThroughKD() throws InterruptedException {
        config.withSlot0(new SlotConfig().withKD(1)).withMotionMagic(new MotionMagicConfig(40, 120));
        fake.ticks = 500;
        VoltageMotor motor = makeMotor();
        motor.set(new PositionVoltage(500));
        motor.update();
        motor.resetPosition(0);
        updateLater(motor);
        assertEquals(0, motor.getPosition(), 0);
        assertEquals(0, motor.getController().getDerivativeVolts(), 1e-9);

        motor.set(new MotionMagicVoltage(0));
        motor.update();
        motor.resetPosition(20);
        motor.set(new MotionMagicVoltage(20));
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

        config.feedback.positionPerTick = 0.1;
        motor.update();
        assertEquals(-30, motor.getPosition(), 0);

        fake.ticks = 1100;
        motor.update();
        assertEquals(-20, motor.getPosition(), 1e-9);
    }

    @Test
    public void firstUpdateIgnoresTimeSinceConstruction() throws InterruptedException {
        config.withSlot0(new SlotConfig().withKI(1));
        VoltageMotor motor = makeMotor();
        motor.set(new PositionVoltage(10));
        updateLater(motor);
        assertEquals(0, motor.getController().getIntegralVolts(), 0);
        updateLater(motor);
        assertTrue(motor.getController().getIntegralVolts() > 0);
    }

    @Test
    public void velocityWithNoRampRateGoesStraightToTarget() throws InterruptedException {
        config.withSlot0(new SlotConfig().withKV(0.001).withKA(1).withKD(1));
        VoltageMotor motor = makeMotor();
        motor.set(new MotionMagicVelocityVoltage(3000));
        motor.update();
        assertEquals(3000, motor.getSetpointVelocity(), 0);
        updateLater(motor);
        // Just kV: a step has no acceleration for kA or kD to act on.
        assertEquals(3, motor.getVolts(), 1e-9);
    }

    @Test
    public void holdingAPositionNeedsErrorSignForKS() {
        config.withSlot0(new SlotConfig().withKS(0.5));
        VoltageMotor motor = makeMotor();
        motor.set(new PositionVoltage(10));
        motor.update();
        assertEquals(0, motor.getVolts(), 0);

        config.slot0.staticSign = StaticSign.ERROR;
        motor.update();
        assertEquals(0.5, motor.getVolts(), 0);
    }
}
