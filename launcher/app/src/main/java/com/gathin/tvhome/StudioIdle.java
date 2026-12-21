package com.gathin.tvhome;

/** Pure foreground/idle gate. All times are monotonic milliseconds. */
final class StudioIdle {
    static final long INTERVAL_MS = 20_000;
    private long deadline;
    private boolean resumed, focused, atTop = true, intro;

    void resume(boolean focused, boolean intro, long now) {
        resumed = true;
        this.focused = focused;
        this.intro = intro;
        reset(now);
    }

    void pause() { resumed = false; }
    void focus(boolean value, long now) { focused = value; reset(now); }
    void atTop(boolean value, long now) { atTop = value; reset(now); }
    void introFinished(long now) { intro = false; reset(now); }
    void reset(long now) { deadline = now + INTERVAL_MS; }

    boolean eligible() { return resumed && focused && atTop && !intro; }

    /** -1 means no timer may be scheduled. */
    long delay(long now) { return eligible() ? Math.max(0, deadline - now) : -1; }
}
