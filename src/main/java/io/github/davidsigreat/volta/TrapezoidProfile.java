/*
 * The profile calculation in this file is adapted from WPILib's TrapezoidProfile, under this license:
 *
 * Copyright (c) 2009-2025 FIRST and other WPILib contributors
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *    * Redistributions of source code must retain the above copyright
 *      notice, this list of conditions and the following disclaimer.
 *    * Redistributions in binary form must reproduce the above copyright
 *      notice, this list of conditions and the following disclaimer in the
 *      documentation and/or other materials provided with the distribution.
 *    * Neither the name of FIRST, WPILib, nor the names of other WPILib
 *      contributors may be used to endorse or promote products derived from
 *      this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY FIRST AND OTHER WPILIB CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY NONINFRINGEMENT AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL FIRST OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package io.github.davidsigreat.volta;

/**
 * The motion behind Glide: speed up at a fixed acceleration to the top speed, hold it,
 * then slow down to stop exactly on the goal. Short moves never reach top speed and make a triangle.
 * <p>
 * Use it one step at a time, from the last setpoint, the way Glide does:
 * <pre>
 *     step(dt, setpoint, goal, maxVelocity, maxAcceleration, setpoint);
 * </pre>
 * Starting from the last setpoint, not the measured position, keeps the motion smooth. Because it's
 * worked out fresh each step, the goal can change mid-move and it carries on from where it is.
 * <p>
 * If it can't stop in time (the goal moved too close, or maxVelocity was lowered), it slows at
 * maxAcceleration, overshoots, and comes back, so it never jumps.
 * <p>
 * Adapted from WPILib's TrapezoidProfile (license above). No jerk limit (S-curve): at FTC loop
 * rates the difference is small, and the trapezoid is simpler to reason about. Plain Java, so it can
 * be tested without a robot. Writes into an existing State, so it makes no garbage each loop.
 */
public class TrapezoidProfile {

    /** A point on a profile. Mutable, so one can be reused every loop. */
    public static class State {
        public double position;
        public double velocity;
        /** Set by step(): the acceleration the profile is using at this point, for kA. */
        public double acceleration;

        /** All zero. */
        public State() {
        }

        public State(double position, double velocity) {
            this.position = position;
            this.velocity = velocity;
        }

        /** Sets all three fields. */
        public void set(double position, double velocity, double acceleration) {
            this.position = position;
            this.velocity = velocity;
            this.acceleration = acceleration;
        }
    }

    private TrapezoidProfile() {
    }

    /**
     * Where the motion is t seconds after current, heading for goal. Writes into out, which can be
     * the same object as current. With no limits (0 or less), it jumps straight to the goal.
     */
    public static void step(double t, State current, State goal, double maxVelocity, double maxAcceleration,
                            State out) {
        if (maxVelocity <= 0 || maxAcceleration <= 0) {
            out.set(goal.position, goal.velocity, 0);
            return;
        }

        // First slow down, while it's going faster than allowed or can't stop on the goal. The
        // trapezoid below can't handle either.
        double position = current.position;
        double velocity = current.velocity;
        double timeLeft = t;
        for (int i = 0; i < 3; i++) {
            double direction = goal.position >= position ? 1 : -1;
            double towardGoal = velocity * direction;
            double distance = (goal.position - position) * direction;
            double goalSpeed = goal.velocity * direction;
            boolean overshoots = towardGoal > goalSpeed
                    && (towardGoal * towardGoal - goalSpeed * goalSpeed) * 0.5 / maxAcceleration > distance + 1e-9;
            boolean tooFast = Math.abs(velocity) > maxVelocity;
            if (!overshoots && !tooFast) {
                break;
            }
            double slowTo = overshoots ? 0 : maxVelocity;
            double braking = -Math.signum(velocity) * maxAcceleration;
            double brakingTime = Math.min((Math.abs(velocity) - slowTo) / maxAcceleration, timeLeft);
            position += (velocity + 0.5 * braking * brakingTime) * brakingTime;
            velocity += braking * brakingTime;
            timeLeft -= brakingTime;
            if (timeLeft <= 0) {
                out.set(position, velocity, braking);
                return;
            }
        }
        plan(timeLeft, position, velocity, goal, maxVelocity, maxAcceleration, out);
    }

    // The trapezoid, from a start that can stop on the goal without going over maxVelocity.
    private static void plan(double t, double currentPosition, double currentVelocity, State goal,
                             double maxVelocity, double maxAcceleration, State out) {
        // Worked out as if moving in the + direction, then flipped back at the end.
        double direction = currentPosition > goal.position ? -1 : 1;
        double startPosition = currentPosition * direction;
        double startVelocity = Math.min(currentVelocity * direction, maxVelocity);
        double goalPosition = goal.position * direction;
        double goalVelocity = Math.min(goal.velocity * direction, maxVelocity);

        // Multiplying by these is cheaper than dividing by the limits.
        double inverseAcceleration = 1 / maxAcceleration;
        double halfAcceleration = maxAcceleration * 0.5;

        // Pretend both ends are at rest, by extending the profile back to where the start velocity
        // would have been 0 and on to where the goal velocity would reach 0.
        double cutoffBegin = startVelocity * inverseAcceleration;
        double cutoffDistanceBegin = cutoffBegin * cutoffBegin * halfAcceleration;
        double cutoffEnd = goalVelocity * inverseAcceleration;
        double cutoffDistanceEnd = cutoffEnd * cutoffEnd * halfAcceleration;
        double fullDistance = cutoffDistanceBegin + (goalPosition - startPosition) + cutoffDistanceEnd;

        double accelerationTime = maxVelocity * inverseAcceleration;
        double cruiseDistance = fullDistance - accelerationTime * accelerationTime * maxAcceleration;
        if (cruiseDistance < 0) {
            // Too short to reach cruise: a triangle.
            accelerationTime = Math.sqrt(fullDistance * inverseAcceleration);
            cruiseDistance = 0;
        }

        double endAcceleration = accelerationTime - cutoffBegin;
        double endCruise = endAcceleration + cruiseDistance * (1 / maxVelocity);
        double endDeceleration = endCruise + accelerationTime - cutoffEnd;

        double position;
        double velocity;
        double acceleration;
        if (t < endAcceleration) {
            velocity = startVelocity + t * maxAcceleration;
            position = startPosition + (startVelocity + t * halfAcceleration) * t;
            acceleration = maxAcceleration;
        } else if (t < endCruise) {
            velocity = maxVelocity;
            position = startPosition + (startVelocity + endAcceleration * halfAcceleration) * endAcceleration
                    + maxVelocity * (t - endAcceleration);
            acceleration = 0;
        } else if (t <= endDeceleration) {
            double timeLeft = endDeceleration - t;
            velocity = goalVelocity + timeLeft * maxAcceleration;
            position = goalPosition - (goalVelocity + timeLeft * halfAcceleration) * timeLeft;
            acceleration = -maxAcceleration;
        } else {
            velocity = goalVelocity;
            position = goalPosition;
            acceleration = 0;
        }
        out.set(position * direction, velocity * direction, acceleration * direction);
    }

    /**
     * Whether the setpoint has reached the goal and stopped.
     */
    public static boolean isFinished(State setpoint, State goal) {
        return setpoint.position == goal.position && setpoint.velocity == goal.velocity;
    }
}
