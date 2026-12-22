package com.gathin.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Opt-in local BMW gallery, layered above the fixed poster but behind all interaction.
 * The poster is always the first photograph. Only one decode and one fade can run at a time.
 */
final class StudioGallery {
    private static final String TAG = "TvHome.StudioGallery";
    private static final long FADE_MS = 650;
    private final FrameLayout root, layer;
    private final WallpaperPlayer wallpaper;
    private final LinearLayout title;
    private final TextView model;
    private final ImageView emblem;
    private final List<File> photos = new ArrayList<>();
    private final StudioIdle idle = new StudioIdle();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private final boolean fade;
    private final Runnable tick = this::advance;
    private final View.OnLayoutChangeListener layoutListener;
    private boolean closed, loading, atTop = true;
    private boolean executiveLayout;
    private int index, generation;
    private ImageView shown, incoming;

    static StudioGallery create(FrameLayout root, WallpaperPlayer wallpaper, Config config) {
        // Preserve the user's ordinary wallpaper choice and the intro's requirements.
        if (!config.bmwStudio || !config.wallpaperEnabled || config.wallpapers.size() != 1
                || config.wallpaperRotationMinutes != 0 || config.cinematicHome || config.dockTitle
                || !config.dockRow || config.wallpaperDim != 0
                || !Config.WALLPAPER_NAME.equals(config.wallpapers.get(0).getName())
                || wallpaper.introLayerIndex() < 0) return null;
        return new StudioGallery(root, wallpaper, config);
    }

    private StudioGallery(FrameLayout root, WallpaperPlayer wallpaper, Config config) {
        this.root = root;
        this.wallpaper = wallpaper;
        fade = config.animations && !config.reducedMotion;
        File poster = config.wallpapers.get(0);
        photos.add(poster);
        File dir = new File(poster.getParentFile(), ThemeFiles.WALLPAPERS);
        for (String name : new String[]{"02-profile.jpg", "03-rear.jpg", "04-front-alt.jpg"}) {
            File file = new File(dir, name);
            if (file.isFile() && file.length() > 0 && file.length() <= 10L * 1024 * 1024) photos.add(file);
        }
        layer = new FrameLayout(root.getContext());
        layer.setFocusable(false);
        layer.setClickable(false);
        layer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int slot = wallpaper.introLayerIndex();
        root.addView(layer, slot, full());
        title = new LinearLayout(root.getContext());
        title.setOrientation(LinearLayout.VERTICAL);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        title.setFocusable(false);
        title.setClickable(false);
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        model = line("BMW F30", 0xFFF1F3F0, "sans-serif-light", 0.01f);
        model.setGravity(Gravity.CENTER_HORIZONTAL);
        emblem = new ImageView(root.getContext());
        emblem.setImageResource(R.drawable.bmw_roundel);
        emblem.setScaleType(ImageView.ScaleType.FIT_CENTER);
        emblem.setFocusable(false);
        emblem.setClickable(false);
        emblem.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        title.addView(emblem, new LinearLayout.LayoutParams(1, 1));
        root.addView(title, slot + 1, new FrameLayout.LayoutParams(1, -2, Gravity.TOP | Gravity.LEFT));
        layoutListener = (v, l, t, r, b, ol, ot, or, ob) -> {
            if (r-l != or-ol || b-t != ob-ot) positionTitle();
        };
        root.addOnLayoutChangeListener(layoutListener);
        positionTitle();
        Log.i(TAG, "ready: " + photos.size() + " photographs");
    }

    private TextView line(String value, int color, String font, float spacing) {
        TextView text = new TextView(root.getContext());
        text.setText(value);
        text.setTextColor(color);
        text.setTypeface(Typeface.create(font, Typeface.NORMAL));
        text.setLetterSpacing(spacing);
        text.setIncludeFontPadding(false);
        text.setSingleLine(true);
        text.setFocusable(false);
        title.addView(text, new LinearLayout.LayoutParams(-1, -2));
        return text;
    }

    private void positionTitle() {
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) title.getLayoutParams();
        p.width = Math.round(w * (executiveLayout ? 0.326f : 0.29f));
        p.leftMargin = Math.round(w * (executiveLayout ? 0.029f : 0.06f));
        p.topMargin = Math.round(h * (executiveLayout ? 0.145f : 0.245f));
        title.setLayoutParams(p);
        model.setTextSize(TypedValue.COMPLEX_UNIT_PX, h * 0.050f);
        int emblemSize = Math.round(h * 0.078f);
        LinearLayout.LayoutParams logo = (LinearLayout.LayoutParams) emblem.getLayoutParams();
        logo.width = emblemSize;
        logo.height = emblemSize;
        logo.topMargin = Math.round(h * 0.018f);
        logo.gravity = Gravity.CENTER_HORIZONTAL;
        emblem.setLayoutParams(logo);
    }

    void setExecutiveLayout(boolean executive) {
        executiveLayout = executive;
        positionTitle();
    }

    private static FrameLayout.LayoutParams full() {
        return new FrameLayout.LayoutParams(-1, -1);
    }

    private static long now() { return SystemClock.uptimeMillis(); }

    void resume(boolean introPending) {
        idle.resume(root.hasWindowFocus(), introPending, now());
        interrupted();
        if (introPending) resetToPoster();
        schedule();
    }

    void introFinished() {
        idle.introFinished(now());
        schedule();
    }

    void interact() {
        idle.reset(now());
        interrupted();
        schedule();
    }

    void focus(boolean focused) {
        idle.focus(focused, now());
        interrupted();
        schedule();
    }

    void scrolledAway(boolean away) {
        if (atTop == !away) return;
        atTop = !away;
        title.setVisibility(atTop ? View.VISIBLE : View.INVISIBLE);
        idle.atTop(atTop, now());
        interrupted();
        schedule();
    }

    void pause() {
        idle.pause();
        interrupted();
    }

    /** Called only when Home is fully covered; the next intro has its own fixed final frame. */
    void resetToPoster() {
        interrupted();
        if (shown != null) {
            layer.removeView(shown);
            shown.setImageDrawable(null);
            shown = null;
        }
        index = 0;
    }

    private void interrupted() {
        generation++;
        handler.removeCallbacks(tick);
        if (incoming != null) {
            ImageView old = incoming;
            incoming = null;
            old.animate().setListener(null).cancel();
            layer.removeView(old);
            old.setImageDrawable(null);
        }
        if (shown != null) {
            shown.animate().setListener(null).cancel();
            shown.setAlpha(1f);
        }
    }

    private void schedule() {
        handler.removeCallbacks(tick);
        long delay = idle.delay(now());
        if (!closed && photos.size() > 1 && !loading && incoming == null && delay >= 0) {
            handler.postDelayed(tick, delay);
        }
    }

    private void advance() {
        if (closed || !idle.eligible() || loading || incoming != null || photos.size() < 2) return;
        if (idle.delay(now()) > 0) { schedule(); return; }
        final int next = (index + 1) % photos.size();
        final int request = generation;
        if (next == 0) {
            present(null, next, request);
            return;
        }
        loading = true;
        File file = photos.get(next);
        decoder.execute(() -> {
            Bitmap bitmap = wallpaper.decode(file);
            handler.post(() -> {
                loading = false;
                if (closed || request != generation || !idle.eligible()) {
                    // This bitmap was never attached to a View.
                    if (bitmap != null) bitmap.recycle();
                    schedule();
                    return;
                }
                if (bitmap == null) {
                    Log.w(TAG, "unreadable: " + file.getName());
                    photos.remove(next);
                    if (next < index) index--;
                    idle.reset(now());
                    schedule();
                    return;
                }
                present(bitmap, next, request);
            });
        });
    }

    private void present(Bitmap bitmap, int next, int request) {
        if (next == 0) {
            if (shown == null || !fade) { commit(null, next); return; }
            // The underlying fixed poster is revealed by fading the old image out.
            ImageView old = shown;
            old.animate().alpha(0f).setDuration(FADE_MS).setListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    if (request == generation && idle.eligible() && shown == old) commit(null, next);
                }
            }).start();
            return;
        }
        ImageView fresh = new ImageView(root.getContext());
        fresh.setScaleType(ImageView.ScaleType.CENTER_CROP);
        fresh.setFocusable(false);
        fresh.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        fresh.setImageBitmap(bitmap);
        fresh.setAlpha(fade ? 0f : 1f);
        incoming = fresh;
        layer.addView(fresh, full());
        if (!fade) { commit(fresh, next); return; }
        fresh.animate().alpha(1f).setDuration(FADE_MS).setListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                if (request == generation && idle.eligible() && incoming == fresh) commit(fresh, next);
            }
        }).start();
    }

    private void commit(ImageView fresh, int next) {
        if (shown != null && shown != fresh) {
            layer.removeView(shown);
            shown.setImageDrawable(null);
        }
        shown = fresh;
        incoming = null;
        if (shown != null) shown.animate().setListener(null);
        index = next;
        Log.i(TAG, "show: " + photos.get(index).getName());
        idle.reset(now());
        schedule();
    }

    void close() {
        closed = true;
        idle.pause();
        resetToPoster();
        decoder.shutdownNow();
        root.removeOnLayoutChangeListener(layoutListener);
        root.removeView(layer);
        root.removeView(title);
    }
}
