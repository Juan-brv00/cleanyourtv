package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class StudioIdleTest {
    @Test public void waitsUntilFullIntroCompletes() {
        StudioIdle gate = new StudioIdle();
        gate.resume(true, true, 0);
        assertEquals(-1, gate.delay(7000));
        gate.introFinished(6000);
        assertEquals(20000, gate.delay(6000));
        assertEquals(1, gate.delay(25999));
        assertEquals(0, gate.delay(26000));
    }

    @Test public void eachInteractionResetsTheEntireInterval() {
        StudioIdle gate = new StudioIdle();
        gate.resume(true, false, 100);
        gate.reset(19999);
        assertEquals(20000, gate.delay(19999));
        assertEquals(0, gate.delay(39999));
    }

    @Test public void backgroundAndScrollNeverRotate() {
        StudioIdle gate = new StudioIdle();
        gate.resume(true, false, 0);
        gate.focus(false, 18000);
        assertEquals(-1, gate.delay(60000));
        gate.focus(true, 60000);
        assertEquals(20000, gate.delay(60000));
        gate.atTop(false, 61000);
        assertEquals(-1, gate.delay(90000));
        gate.atTop(true, 90000);
        assertEquals(20000, gate.delay(90000));
        gate.pause();
        assertEquals(-1, gate.delay(120000));
    }
}
