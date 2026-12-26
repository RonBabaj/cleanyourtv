package com.gathin.tvhome;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class LandMorphTest {
    static final float[][] ROCKS = {
            {0.53f, 0.47f, 0.35f, 0.034f, 1f, 0.40f}, {0.09f, 0.386f, 0.17f, 0.019f, 0f, 0.13f}, {0.9f, 0.44f, 0.17f, 0.033f, 0f, 0.15f}};

    private static float[] at(LandMorph land, String app, int rock) {
        land.aim(app);
        land.snap();
        float[] out = new float[LandMorph.FLOATS];
        land.mesh(rock, 1920f, out);
        return out;
    }

    @Test public void anAppAlwaysGetsTheSameFormation() {
        LandMorph land = new LandMorph(ROCKS);
        float[] netflix = at(land, "netflix", 0);
        at(land, "stremio", 0);
        assertArrayEquals(netflix, at(land, "netflix", 0), 0.05f);
    }

    @Test public void rocksReallyBecomeDifferentThings() {
        LandMorph land = new LandMorph(ROCKS);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 60; i++) {
            land.aim("app" + i);
            seen.add(land.kind(0));
        }
        assertEquals(LandMorph.KINDS, seen.size());
    }

    @Test public void aPlaceKeepsComingBackToTheShapeItIsKnownFor() {
        LandMorph land = new LandMorph(new float[][]{{0.2f, 0.45f, 0.3f, 0.03f, 1f, 0.4f, 0f, 0f, 0f, LandMorph.ARCH}});
        int arches = 0;
        for (int i = 0; i < 400; i++) {
            land.aim("app" + i);
            if (land.kind(0) == LandMorph.ARCH) arches++;
        }
        assertTrue("arches: " + arches, arches > 60 && arches <= 100);
    }

    @Test public void neighbouringAppsNeverLookAlike() {
        LandMorph land = new LandMorph(ROCKS);
        int[] before = null;
        for (int i = 0; i < 200; i++) {
            land.aim("app" + i);
            int[] now = {land.kind(0), land.kind(1), land.kind(2)};
            if (before != null) {
                for (int k = 0; k < now.length; k++) {
                    assertTrue(now[k] != before[k]);
                    assertTrue(now[k] > LandMorph.HORN || before[k] > LandMorph.HORN);
                }
            }
            before = now;
        }
    }

    @Test public void aThickRockNeverCurlsIntoItself() {
        LandMorph land = new LandMorph(ROCKS);
        for (int i = 0; i < 200; i++) {
            land.aim("app" + i);
            assertTrue(land.kind(2) != LandMorph.RING);
        }
    }

    /** A key press every 0.3 s, in any order: rocks may sweep, but never leap or jerk. */
    @Test public void theLandNeverJumps() {
        LandMorph land = new LandMorph(ROCKS);
        land.aim("start");
        land.snap();
        float[] before = new float[LandMorph.FLOATS], after = new float[LandMorph.FLOATS];
        float most = 0f, change = 0f;
        float[] speed = new float[LandMorph.FLOATS];
        boolean[] known = new boolean[LandMorph.FLOATS];
        land.mesh(0, 1920f, before);
        for (int frame = 0; frame < 3000; frame++) {
            if (frame % (frame < 1500 ? 18 : 150) == 0) land.aim("app" + frame);
            land.advance(1f / 60f);
            land.mesh(0, 1920f, after);
            for (int k = 0; k < after.length; k++) {
                float moved = after[k] - before[k];
                // A point stops where it meets the sand; what is seen above it may not.
                boolean seen = Math.max(after[k | 1], before[k | 1]) < ROCKS[0][1] * 1920f - 16f;
                most = Math.max(most, Math.abs(moved));
                if (seen && known[k]) change = Math.max(change, Math.abs(moved - speed[k]));
                known[k] = seen;
                speed[k] = moved;
                before[k] = after[k];
            }
        }
        assertTrue("moved " + most + " px in a frame", most < 36f);
        assertTrue("changed speed by " + change + " px in a frame", change < 5f);
    }

    /** An arch's far leg is cut flat: once it is out of the sand, on the way to another rock, it has to be round. */
    @Test public void anArchNeverShowsItsCutEnd() {
        float radius = 0.049f;
        LandMorph land = new LandMorph(new float[][]{{0.12f, 0.44f, 0.31f, radius, 1f, 0.5f, 0f, 0f, 0f, LandMorph.ARCH}});
        float[] mesh = new float[LandMorph.FLOATS];
        int seen = 0;
        for (int app = 0; app < 200; app++) {
            land.aim("app" + app);
            for (int frame = 0; frame < 150; frame++) {
                land.advance(1f / 60f);
                land.mesh(0, 1f, mesh);   // the first row is the tip
                float up = 0.44f - mesh[LandMorph.ACROSS + 1];
                if (up < 2.1f * radius) continue;
                float wide = (float) Math.hypot(mesh[2 * LandMorph.ACROSS] - mesh[0], mesh[2 * LandMorph.ACROSS + 1] - mesh[1]);
                assertTrue("a flat end " + wide / radius + " radii wide", wide < 0.8f * radius);
                seen++;
            }
        }
        assertTrue(seen > 1000);
    }

    @Test public void theLandComesToRestInItsFormation() {
        LandMorph land = new LandMorph(ROCKS);
        float[] goal = at(land, "netflix", 0).clone();
        at(land, "youtube", 0);
        land.aim("netflix");
        int frames = 0;
        while (land.advance(1f / 60f) && frames < 1000) frames++;
        float[] rest = new float[LandMorph.FLOATS];
        land.mesh(0, 1920f, rest);
        assertArrayEquals(goal, rest, 6f);
        assertTrue("took " + frames + " frames", frames > 90 && frames < 420);
    }

    @Test public void everyPointStaysANumberOnTheWay() {
        LandMorph land = new LandMorph(ROCKS);
        float[] mesh = new float[LandMorph.FLOATS];
        land.aim("");
        land.snap();
        for (int app = 0; app < 200; app++) {
            land.aim("app" + app);
            for (int f = 0; f < 12; f++) {
                land.advance(0.034f);
                for (int i = 0; i < ROCKS.length; i++) {
                    land.mesh(i, 1920f, mesh);
                    for (float v : mesh) assertTrue(v > -1500f && v < 3500f);
                }
            }
        }
    }

    @Test public void nothingReachesBelowTheSand() {
        LandMorph land = new LandMorph(ROCKS);
        float[] mesh = new float[LandMorph.FLOATS];
        for (int app = 0; app < 60; app++) {
            land.aim("app" + app);
            for (int f = 0; f < 30; f++) {
                land.advance(0.03f);
                for (int i = 0; i < ROCKS.length; i++) {
                    land.stand(i, 0.01f, -0.02f);
                    land.mesh(i, 1920f, mesh);
                    for (int k = 1; k < mesh.length; k += 2) {
                        assertTrue(mesh[k] < (ROCKS[i][1] + 0.01f + ROCKS[i][3]) * 1920f);
                    }
                }
            }
        }
    }
}
