package io.github.davidsigreat.volta;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TrapezoidProfileTest {
    private static final double DT = 0.02;

    // Steps until finished, returning the number of steps. Tracks the peak speed in peak[0].
    private static int run(TrapezoidProfile.State setpoint, TrapezoidProfile.State goal,
                           double maxVelocity, double maxAcceleration, double[] peak) {
        int steps = 0;
        while (!TrapezoidProfile.isFinished(setpoint, goal) && steps < 10000) {
            TrapezoidProfile.step(DT, setpoint, goal, maxVelocity, maxAcceleration, setpoint);
            peak[0] = Math.max(peak[0], Math.abs(setpoint.velocity));
            steps++;
        }
        return steps;
    }

    @Test
    public void longMoveCruisesAndEndsExactlyOnGoal() {
        // 0 -> 30 at 40/s cruise and 80/s^2: 0.5 s up, 0.25 s cruise, 0.5 s down = 1.25 s.
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, 0);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(30, 0);
        double[] peak = {0};
        int steps = run(setpoint, goal, 40, 80, peak);
        assertEquals(1.25, steps * DT, 2 * DT);
        assertEquals(40, peak[0], 1e-9);
        assertEquals(30, setpoint.position, 0);
        assertEquals(0, setpoint.velocity, 0);
    }

    @Test
    public void shortMoveMakesATriangle() {
        // 0 -> 5 never reaches 40/s: peak is sqrt(5 * 80) = 20/s, done in 0.5 s.
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, 0);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(5, 0);
        double[] peak = {0};
        int steps = run(setpoint, goal, 40, 80, peak);
        assertEquals(0.5, steps * DT, 2 * DT);
        assertTrue("peak " + peak[0], peak[0] < 20 + 1e-9 && peak[0] > 18);
        assertEquals(5, setpoint.position, 0);
    }

    @Test
    public void negativeMoveMirrorsPositive() {
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, 0);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(-30, 0);
        double[] peak = {0};
        int steps = run(setpoint, goal, 40, 80, peak);
        assertEquals(1.25, steps * DT, 2 * DT);
        assertEquals(-30, setpoint.position, 0);
    }

    @Test
    public void goalChangeMidMoveNeverExceedsAcceleration() {
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, 0);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(30, 0);
        double lastVelocity = 0;
        double worstAcceleration = 0;
        for (int i = 0; i < 300; i++) {
            if (i == 20) {
                goal.position = -10;
            }
            TrapezoidProfile.step(DT, setpoint, goal, 40, 80, setpoint);
            worstAcceleration = Math.max(worstAcceleration, Math.abs(setpoint.velocity - lastVelocity) / DT);
            lastVelocity = setpoint.velocity;
        }
        assertEquals(-10, setpoint.position, 0);
        assertTrue("worst acceleration " + worstAcceleration, worstAcceleration <= 80 + 1e-6);
    }

    @Test
    public void noLimitsJumpsStraightToGoal() {
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, 0);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(12, 0);
        TrapezoidProfile.step(DT, setpoint, goal, 0, 0, setpoint);
        assertEquals(12, setpoint.position, 0);
    }

    @Test
    public void goalTooCloseToStopForBrakesAndComesBack() {
        // At 40/s, stopping takes 10, but the goal is only 2 ahead.
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(10, 40);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(12, 0);
        double lastPosition = 10;
        double lastVelocity = 40;
        double furthest = 10;
        for (int i = 0; i < 300; i++) {
            TrapezoidProfile.step(DT, setpoint, goal, 40, 80, setpoint);
            assertTrue("speed jumped at step " + i, Math.abs(setpoint.velocity - lastVelocity) <= 80 * DT + 1e-9);
            if (lastVelocity > 0) {
                assertTrue("went backwards while moving forward", setpoint.position >= lastPosition);
            }
            furthest = Math.max(furthest, setpoint.position);
            lastPosition = setpoint.position;
            lastVelocity = setpoint.velocity;
        }
        assertEquals(20, furthest, 0.01);
        assertEquals(12, setpoint.position, 0);
        assertEquals(0, setpoint.velocity, 0);
    }

    @Test
    public void tooFastSlowsDownAtTheAcceleration() {
        // maxVelocity was lowered mid-move.
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, 40);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(100, 0);
        TrapezoidProfile.step(DT, setpoint, goal, 20, 80, setpoint);
        assertEquals(40 - 80 * DT, setpoint.velocity, 1e-9);
        assertEquals(-80, setpoint.acceleration, 0);
        assertEquals(40 * DT - 40 * DT * DT, setpoint.position, 1e-9);
    }

    @Test
    public void movingAwayFromTheGoalTurnsAround() {
        TrapezoidProfile.State setpoint = new TrapezoidProfile.State(0, -20);
        TrapezoidProfile.State goal = new TrapezoidProfile.State(10, 0);
        TrapezoidProfile.step(DT, setpoint, goal, 40, 80, setpoint);
        assertEquals(-20 + 80 * DT, setpoint.velocity, 1e-9);
        double lowest = 0;
        for (int i = 0; i < 300; i++) {
            TrapezoidProfile.step(DT, setpoint, goal, 40, 80, setpoint);
            lowest = Math.min(lowest, setpoint.position);
        }
        assertEquals(-2.5, lowest, 0.01);
        assertEquals(10, setpoint.position, 0);
    }
}
