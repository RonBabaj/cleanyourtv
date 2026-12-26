package com.gathin.tvhome;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public final class LandGroundTest {
    /** The frozen horns: a mountain, the still horizon and five layers of dunes. */
    private static final float[][] LAYERS = {
            {0f, 0.31667f, 0.14844f, 0.00729f, 0.9f, 1f, 0f, 1920f, 299f, 11f},
            {0f, 0.30938f, 0.00052f, 0.03854f, 0f, 0f, 301f, 1920f, 74f, 12f},
            {0f, 0.32812f, 0.02135f, 0.05691f, 0.63f, 0f, 377f, 1920f, 109f, 10f},
            {0f, 0.35208f, 0.04583f, 0.08479f, 0.63f, 0f, 488f, 1920f, 162f, 10f},
            {0f, 0.38958f, 0.0625f, 0.10673f, 0.63f, 0f, 652f, 1920f, 204f, 10f},
            {0f, 0.44271f, 0.06563f, 0.10567f, 0.63f, 0f, 858f, 1920f, 202f, 10f},
            {0f, 0.50521f, 0.03854f, 0.08854f, 0.63f, 0f, 1062f, 1920f, 170f, 10f}};
    private static final int LAST_ROW = (LandGround.COLUMNS + 1) * LandGround.ROWS;

    private final float[] mesh = new float[LandGround.VERTICES * 2];
    private final int[] colors = new int[LandGround.VERTICES];

    @Test public void anAppKeepsItsLand() {
        LandGround ground = new LandGround(LAYERS);
        ground.aim("netflix");
        ground.snap();
        ground.mesh(3, 1920f, mesh, colors);
        float[] first = mesh.clone();
        ground.aim("stremio");
        ground.snap();
        ground.aim("netflix");
        ground.snap();
        ground.mesh(3, 1920f, mesh, colors);
        assertArrayEquals(first, mesh, 0.01f);
    }

    @Test public void fourAppsInARowHaveFourKindsOfLand() {
        LandGround ground = new LandGround(LAYERS);
        int[] forms = new int[100];
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < forms.length; i++) {
            ground.aim("app" + i);
            forms[i] = ground.form();
            seen.add(forms[i]);
            for (int back = 1; back <= 3 && back <= i; back++) assertNotEquals(forms[i], forms[i - back]);
        }
        assertEquals(LandGround.FORMS, seen.size());
    }

    /** Whatever the land does, no layer may end above the one in front of it: the bare picture would show through. */
    @Test public void theLandNeverTearsOrJumps() {
        LandGround ground = new LandGround(LAYERS);
        ground.aim("start");
        ground.snap();
        float[][] before = new float[LAYERS.length][];
        for (int frame = 0; frame < 3000; frame++) {
            if (frame % (frame < 1500 ? 18 : 150) == 0) ground.aim("app" + frame);
            ground.advance(1f / 60f);
            float[] bottoms = null;
            for (int i = 0; i < LAYERS.length; i++) {
                if (!ground.moves(i)) continue;
                ground.mesh(i, 1920f, mesh, colors);
                for (int k = 0; k <= LandGround.COLUMNS; k++) {
                    float crest = mesh[k * 2 + 1], bottom = mesh[(LAST_ROW + k) * 2 + 1];
                    assertTrue(bottom >= crest);
                    if (bottoms != null && LAYERS[i][9] == LandGround.DUNES && LAYERS[i - 1][9] == LandGround.DUNES) {
                        assertTrue("gap of " + (crest - bottoms[k]) + " above layer " + i, bottoms[k] >= crest);
                    }
                    if (i == 2) assertTrue("covers the picture", crest <= ground.horizon() * 1920f);
                    if (i == LAYERS.length - 1) assertTrue("reaches the bottom", bottom >= 1080f);
                    if (before[i] != null) assertTrue(Math.abs(before[i][k * 2 + 1] - crest) < 8f);
                }
                for (int color : colors) assertEquals(0xFF, color >>> 24);
                before[i] = mesh.clone();
                bottoms = new float[LandGround.COLUMNS + 1];
                for (int k = 0; k < bottoms.length; k++) bottoms[k] = mesh[(LAST_ROW + k) * 2 + 1];
            }
        }
    }

    @Test public void theLandComesToRest() {
        LandGround ground = new LandGround(LAYERS);
        ground.aim("youtube");
        ground.snap();
        ground.aim("netflix");
        int frames = 0;
        while (ground.advance(1f / 60f) && frames < 1000) frames++;
        assertTrue("took " + frames + " frames", frames > 60 && frames < 420);
    }

    @Test public void rocksStandOnTheirLayer() {
        LandGround ground = new LandGround(LAYERS);
        ground.aim("netflix");
        ground.snap();
        ground.mesh(4, 1920f, mesh, colors);
        for (int k = 5; k < LandGround.COLUMNS - 5; k += 9) {
            assertEquals(mesh[k * 2 + 1], (LAYERS[4][1] + ground.lift(4, mesh[k * 2] / 1920f)) * 1920f, 0.5f);
        }
        assertEquals(0f, ground.lift(1, 0.5f), 0f);
        assertEquals(0f, ground.lift(-1, 0.5f), 0f);
    }
}
