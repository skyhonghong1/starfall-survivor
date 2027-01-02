package com.starfall.survivor.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InputAudioTest {
    @Test
    public void holdNeedsSixHundredMsAndCancelsOnRelease() {
        Hold h = new Hold();
        h.press();
        assertFalse(h.update(.59f));
        assertTrue("短按", h.release());
        h.press();
        assertFalse(h.update(.3f));
        assertTrue(h.update(.3f));
        assertFalse(h.update(1));
        assertFalse(h.release());
    }

    @Test
    public void stickDeadZoneFollowAndFixed() {
        Stick s = new Stick();
        s.press(100, 100, false, 0, 0);
        s.move(104, 100);
        assertEquals(0, s.vx, 0);
        s.move(200, 100);
        assertEquals(1, s.vx, .001f);
        assertEquals(160, s.cx, .001f);
        s.release();
        s.press(140, 100, true, 100, 100);
        assertEquals(1, s.vx, .001f);
        assertEquals(100, s.cx, 0);
    }

    @Test
    public void arenaLayout() {
        ArenaLayout a = new ArenaLayout(844, 390);
        assertFalse(a.overlay);
        assertTrue(a.x >= ArenaLayout.MIN_WING - .01f);
        assertEquals(390 / 900f, a.scale, .001f);
        assertTrue(new ArenaLayout(500, 390).overlay);
    }

    @Test
    public void synthMakesSoundAndMutes() {
        Synth s = new Synth();
        short[] buf = new short[4096];
        s.volumes(.5f, .5f);
        s.play(Sfx.BUY);
        s.mix(buf);
        assertTrue(peak(buf) > 100);
        s.volumes(0, 0);
        s.play(Sfx.CHEST);
        s.mix(buf);
        assertEquals(0, peak(buf));
        s.volumes(.5f, .5f);
        s.music(true, 1, false);
        for (int i = 0; i < 20; i++) s.mix(buf);
        assertTrue(peak(buf) > 10);
        assertTrue(Synth.tempo(10, true) > Synth.tempo(10, false));
        assertTrue(Synth.tempo(10, false) > Synth.tempo(1, false));
        for (int i = 0; i < 100; i++) s.play(Sfx.CLICK);
        assertTrue(s.activeVoices() <= 24);
    }

    private static int peak(short[] b) {
        int max = 0;
        for (short v : b) max = Math.max(max, Math.abs(v));
        return max;
    }
}
