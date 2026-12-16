package io.github.davidsigreat.volta;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import io.github.davidsigreat.volta.commands.Brake;
import io.github.davidsigreat.volta.commands.Coast;
import io.github.davidsigreat.volta.commands.CommandType;
import io.github.davidsigreat.volta.commands.Glide;
import io.github.davidsigreat.volta.commands.Hold;
import io.github.davidsigreat.volta.commands.Power;
import io.github.davidsigreat.volta.commands.Ramp;
import io.github.davidsigreat.volta.commands.Spin;
import io.github.davidsigreat.volta.commands.Stop;
import io.github.davidsigreat.volta.commands.Volts;
import io.github.davidsigreat.volta.settings.Gains;
import io.github.davidsigreat.volta.settings.LoopSettings;
import io.github.davidsigreat.volta.settings.MotorSettings;

public class SettingsAndCommandsTest {

    @Test
    public void commandsReportTheirTypeAndValues() {
        assertEquals(CommandType.POWER, new Power(0.5).getType());
        assertEquals(0.5, new Power(0.5).getTarget(), 0);
        assertEquals(CommandType.VOLTS, new Volts(6).getType());
        assertEquals(CommandType.STOP, new Stop().getType());
        assertEquals(CommandType.COAST, new Coast().getType());
        assertEquals(CommandType.BRAKE, new Brake().getType());
        assertEquals(0, new Volts(6).getGainSet());

        Spin velocity = new Spin(3200).acceleratingAt(100).withGains(1);
        assertEquals(CommandType.SPIN, velocity.getType());
        assertEquals(3200, velocity.getTarget(), 0);
        assertEquals(100, velocity.getAcceleration(), 0);
        assertEquals(1, velocity.getGainSet());

        Ramp ramp = new Ramp(3000).atRate(6000);
        assertEquals(CommandType.RAMP, ramp.getType());
        assertEquals(6000, ramp.getAcceleration(), 0);

        Hold position = new Hold(90).movingAt(45).withGains(2);
        assertEquals(CommandType.HOLD, position.getType());
        assertEquals(90, position.getTarget(), 0);
        assertEquals(45, position.getFeedforwardVelocity(), 0);
        assertEquals(2, position.getGainSet());

        Glide glide = new Glide(0);
        assertSame(glide, glide.to(28));
        assertEquals(28, glide.getTarget(), 0);
        assertEquals(CommandType.GLIDE, glide.getType());
    }

    @Test
    public void settingsPickGainsByNumber() {
        Gains empty = new Gains(1, 0, 0, 0, 0, 0);
        Gains loaded = new Gains(2, 0, 0, 0, 0, 0);
        Gains tracking = new Gains(3, 0, 0, 0, 0, 0);
        MotorSettings settings = new MotorSettings().withGains0(empty).withGains1(loaded).withGains2(tracking);
        assertSame(empty, settings.getGains(0));
        assertSame(loaded, settings.getGains(1));
        assertSame(tracking, settings.getGains(2));
    }

    @Test(expected = IllegalArgumentException.class)
    public void settingsRejectMissingGains() {
        new MotorSettings().getGains(3);
    }

    @Test
    public void controllerUsesWhicheverGainsItsGiven() {
        Gains soft = new Gains().withKP(1);
        Gains stiff = new Gains().withKP(4).withKG(0.5);
        PIDSVAController controller = new PIDSVAController(soft, new LoopSettings());
        assertEquals(10, controller.calculatePosition(10, 0, 0, 0, 0.02), 1e-12);

        controller.setGains(stiff);
        assertEquals(40.5, controller.calculatePosition(10, 0, 0, 0, 0.02), 1e-12);

        // Gains are read every calculation, so live edits apply right away.
        stiff.kP = 2;
        assertEquals(20.5, controller.calculatePosition(10, 0, 0, 0, 0.02), 1e-12);
    }

    @Test
    public void updatePeriodDefaultsToEveryCall() {
        assertEquals(0, new MotorSettings().updatePeriodSeconds, 0);
        assertEquals(0.02, new MotorSettings().withUpdatePeriodSeconds(0.02).updatePeriodSeconds, 0);
    }
}
