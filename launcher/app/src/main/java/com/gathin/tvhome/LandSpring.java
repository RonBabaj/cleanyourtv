package com.gathin.tvhome;

import java.util.Arrays;

/**
 * Numbers that glide to a goal. The goal itself eases in and the numbers follow it on a critically damped spring, so
 * they never jump, not even when the goal changes half-way: they keep their speed.
 */
final class LandSpring {
    /** How fast the goal eases in and the numbers follow it, per second. */
    private static final float LEAD = 3.6f, FOLLOW = 3.1f;

    final float[] here, goal;
    private final float[] speed, lead;

    LandSpring(int size) {
        here = new float[size];
        goal = new float[size];
        speed = new float[size];
        lead = new float[size];
    }

    void snap() {
        System.arraycopy(goal, 0, here, 0, here.length);
        System.arraycopy(goal, 0, lead, 0, lead.length);
        Arrays.fill(speed, 0f);
    }

    /** Moves the numbers {@code from} to {@code to} (exclusive) on; false once none of them is {@code still} away. */
    boolean advance(int from, int to, float pace, float seconds, float still) {
        float ease = 1f - (float) Math.exp(-LEAD * pace * seconds);
        float w = FOLLOW * pace, decay = (float) Math.exp(-w * seconds);
        boolean moving = false;
        for (int k = from; k < to; k++) {
            lead[k] += (goal[k] - lead[k]) * ease;
            float off = here[k] - lead[k], push = (speed[k] + w * off) * seconds;
            here[k] = lead[k] + (off + push) * decay;
            speed[k] = (speed[k] - w * push) * decay;
            moving |= Math.abs(goal[k] - here[k]) > still || Math.abs(speed[k]) > 2f * still;
        }
        return moving;
    }
}
