package com.gathin.tvhome;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class BmwIntroThemeFilesTest {
    @Test public void onlyTheExplicitVideoFileIsAllowed() {
        assertEquals("home_intro.mp4", ThemeFiles.path(Collections.singletonList("home_intro.mp4")));
        assertNull(ThemeFiles.path(Collections.singletonList("other.mp4")));
        assertNull(ThemeFiles.path(Collections.singletonList("../home_intro.mp4")));
        assertNull(ThemeFiles.path(Arrays.asList("wallpapers", "home_intro.mp4")));
    }
}
