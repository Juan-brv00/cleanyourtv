package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import android.widget.FrameLayout;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

/** Passive overlay for Executive Home only. No bitmaps, focus targets or continuous animation. */
final class ExecutiveTimeView extends View {
    private static final int PRIMARY = 0xFFE6EDE9;
    private static final int SECONDARY = 0xFFAABBB2;
    private static final int HIGHLIGHT = 0xFF4B7965;
    private static final int HIGHLIGHT_EDGE = 0xFFBDDFCA;
    private static final String[] DAYS = new String[32];
    static {
        for (int i = 1; i < DAYS.length; i++) DAYS[i] = Integer.toString(i);
    }

    private final FrameLayout root;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Typeface clockFace;
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL);
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private ExecutiveCalendar snapshot;
    private boolean running;
    private final Runnable minute = this::refresh;

    ExecutiveTimeView(FrameLayout root) {
        super(root.getContext());
        this.root = root;
        clockFace = getResources().getFont(R.font.bmw_clock_light);
        paint.setTextAlign(Paint.Align.CENTER);
        setFocusable(false);
        setClickable(false);
        setLongClickable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(INVISIBLE);
        root.addView(this, new FrameLayout.LayoutParams(-1, -1));
    }

    void setShown(boolean shown, boolean active) {
        running = shown && active;
        setVisibility(shown ? VISIBLE : INVISIBLE);
        removeCallbacks(minute);
        if (shown) refresh();
    }

    private void refresh() {
        removeCallbacks(minute);
        if (getVisibility() != VISIBLE) return;
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        long wallTime = System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.ofInstant(Instant.ofEpochMilli(wallTime), ZoneId.systemDefault());
        snapshot = new ExecutiveCalendar(now, locale);
        invalidate();
        if (running && isAttachedToWindow()) {
            postDelayed(minute, ExecutiveCalendar.nextMinuteDelay(wallTime));
        }
    }

    void pauseUpdates() {
        running = false;
        removeCallbacks(minute);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE) refresh();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(minute);
        super.onDetachedFromWindow();
    }

    void close() {
        pauseUpdates();
        root.removeView(this);
    }

    private void text(Canvas c, String value, float x, float baseline, float size,
                      Typeface face, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(face);
        paint.setTextSize(size);
        paint.setColor(color);
        c.drawText(value, x, baseline, paint);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (snapshot == null) return;
        int save = c.save();
        // The Studio wallpapers and ExecutivePanel use the same 1920 x 1080 reference.
        c.scale(getWidth() / 1920f, getHeight() / 1080f);

        final float startX = 800f;
        final float step = 57f;
        text(c, snapshot.month, startX + 3 * step, 787f, 29f, light, PRIMARY);
        for (int col = 0; col < 7; col++) {
            text(c, snapshot.weekdays[col], startX + col * step, 831f, 22f, medium, SECONDARY);
        }
        // Five-row months match the mockup; a six-row month still fits within the safe bottom margin.
        final float rowStep = snapshot.dayAt(35) > 0 ? 34f : 38f;
        for (int cell = 0; cell < ExecutiveCalendar.CELLS; cell++) {
            int day = snapshot.dayAt(cell);
            if (day == 0) continue;
            float x = startX + (cell % 7) * step;
            float y = 868f + (cell / 7) * rowStep;
            boolean today = cell == snapshot.highlightedCell();
            if (today) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(HIGHLIGHT);
                c.drawCircle(x, y - 9f, 17f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                paint.setColor(HIGHLIGHT_EDGE);
                c.drawCircle(x, y - 9f, 17f, paint);
            }
            text(c, DAYS[day], x, y, 25f, today ? medium : regular,
                    today ? 0xFFF4FCF7 : PRIMARY);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(0x47779284);
        c.drawLine(1274f, 798f, 1274f, 1017f, paint);
        text(c, snapshot.time, 1570f, 948f, 164f, clockFace, PRIMARY);
        c.restoreToCount(save);
    }
}
