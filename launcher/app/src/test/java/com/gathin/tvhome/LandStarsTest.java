package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LandStarsTest {
    private static final float[] SKY = {0.5f, 0.15f, 0.32f, 0.001f, -0.19f, -0.09f, 0f, 722f, 600f, LandStars.STARS};
    private final float[] star = new float[4];

    private int visible(LandStars stars) {
        int n = 0;
        for (int i = 0; i < stars.count(); i++) {
            stars.star(i, 1920f, 0f, star);
            if (star[2] > 0f) n++;
        }
        return n;
    }

    @Test public void sevenStarsBecomeAWordAndSevenStarsAgain() {
        LandStars stars = new LandStars(SKY);
        assertEquals(7, visible(stars));
        stars.turn();
        stars.snap();
        assertTrue(stars.spelled());
        assertEquals(stars.count(), visible(stars));
        stars.turn();
        stars.snap();
        assertFalse(stars.spelled());
        assertEquals(7, visible(stars));
    }

    @Test public void theyNeverJumpAndComeToRest() {
        LandStars stars = new LandStars(SKY);
        float[][] before = new float[stars.count()][];
        int still = 0;
        for (int frame = 0; frame < 2400; frame++) {
            if (frame % (frame < 1200 ? 20 : 400) == 0) stars.turn();
            still = stars.advance(1f / 60f) ? 0 : still + 1;
            for (int i = 0; i < stars.count(); i++) {
                stars.star(i, 1920f, 0f, star);
                if (before[i] != null) {
                    assertTrue(Math.abs(star[0] - before[i][0]) < 26f && Math.abs(star[1] - before[i][1]) < 26f);
                }
                before[i] = star.clone();
            }
        }
        assertTrue(still > 0);
    }

    @Test public void theLettersLightUpAsTheStarsArriveAndPutThemOut() {
        LandStars stars = new LandStars(SKY);
        assertEquals(0f, stars.light(), 0f);
        stars.turn();
        float before = 0f;
        for (int frame = 0; frame < 400; frame++) {
            stars.advance(1f / 60f);
            float light = stars.light();
            assertTrue("no flash", light >= before - 0.0001f && light - before < 0.08f);
            before = light;
        }
        assertEquals(1f, before, 0.001f);
        for (int i = 0; i < stars.count(); i++) {
            stars.star(i, 1920f, before, star);
            assertEquals(0f, star[2], 0.05f);
        }
    }

    @Test public void theMarksLieInsideTheLetters() {
        LandStars stars = new LandStars(SKY);
        stars.turn();
        stars.snap();
        float[] box = new float[4];
        stars.bounds(null, 1f, 1920f, box);
        for (int i = 0; i < stars.count(); i++) {
            stars.star(i, 1920f, 0f, star);
            assertTrue(star[0] > box[0] && star[0] < box[2] && star[1] > box[1] && star[1] < box[3]);
        }
    }

    @Test public void theLightOpensFromItsPointBeforeTheLetters() {
        float[] beam = {0.5f, 0.31f, 0.001f, 0.001f, -0.22f, -0.23f, 0f, 844.8f, 470f, LandStars.BEAM};
        LandStars stars = new LandStars(SKY);
        assertEquals(0f, stars.beam(), 0f);
        stars.turn();
        float wide = 0f;
        for (int frame = 0; frame < 400; frame++) {
            stars.advance(1f / 60f);
            assertTrue(stars.beam() >= stars.light());
            LandStars.beam(beam, stars.beam(), 1920f, star);
            assertEquals("stays on its point", 960f, (star[0] + star[2]) / 2f, 0.5f);
            assertTrue(star[2] - star[0] >= wide - 0.01f);
            wide = star[2] - star[0];
        }
        assertEquals(844.8f, wide, 1f);
    }
}
