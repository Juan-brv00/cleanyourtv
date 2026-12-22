package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ExecutiveNavigationTest {
    @Test public void horizontalNeverWraps() {
        assertEquals(0, ExecutiveNavigation.next(0, 6, ExecutiveNavigation.LEFT));
        assertEquals(1, ExecutiveNavigation.next(0, 6, ExecutiveNavigation.RIGHT));
        assertEquals(1, ExecutiveNavigation.next(1, 6, ExecutiveNavigation.RIGHT));
        assertEquals(0, ExecutiveNavigation.next(1, 6, ExecutiveNavigation.LEFT));
        assertEquals(2, ExecutiveNavigation.next(2, 6, ExecutiveNavigation.LEFT));
        assertEquals(5, ExecutiveNavigation.next(5, 6, ExecutiveNavigation.RIGHT));
    }
    @Test public void verticalMovesByRowAndReturnsToHeader() {
        assertEquals(-1, ExecutiveNavigation.next(0, 6, ExecutiveNavigation.UP));
        assertEquals(-1, ExecutiveNavigation.next(1, 6, ExecutiveNavigation.UP));
        assertEquals(2, ExecutiveNavigation.next(0, 6, ExecutiveNavigation.DOWN));
        assertEquals(5, ExecutiveNavigation.next(3, 6, ExecutiveNavigation.DOWN));
        assertEquals(3, ExecutiveNavigation.next(5, 6, ExecutiveNavigation.UP));
        assertEquals(5, ExecutiveNavigation.next(5, 6, ExecutiveNavigation.DOWN));
    }
    @Test public void shortListsKeepAllAppsReachable() {
        assertEquals(2, ExecutiveNavigation.next(1, 3, ExecutiveNavigation.DOWN));
        assertEquals(2, ExecutiveNavigation.next(2, 3, ExecutiveNavigation.RIGHT));
        assertEquals(0, ExecutiveNavigation.next(0, 1, ExecutiveNavigation.DOWN));
        assertEquals(-1, ExecutiveNavigation.next(0, 1, ExecutiveNavigation.UP));
    }
}
