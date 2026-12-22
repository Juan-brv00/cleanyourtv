package com.gathin.tvhome;

/** Two-column, non-wrapping remote navigation. -1 means move to the top bar. */
final class ExecutiveNavigation {
    static final int LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3;
    private ExecutiveNavigation() {}

    static int next(int position, int count, int direction) {
        if (count < 1) return -1;
        int p = Math.max(0, Math.min(position, count - 1));
        switch (direction) {
            case LEFT: return p % 2 == 1 ? p - 1 : p;
            case RIGHT: return p % 2 == 0 && p + 1 < count ? p + 1 : p;
            case UP: return p < 2 ? -1 : p - 2;
            case DOWN: return p + 2 < count ? p + 2 : (p + 1 < count && p % 2 == 1 ? p + 1 : p);
            default: return p;
        }
    }
}
