package com.gathin.tvhome;

import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * Optional, one-shot, muted local intro behind the Home UI.
 * All callbacks run on the UI thread. The decoded wallpaper remains underneath.
 * No permission, service or background playback is added.
 */
final class HomeIntro {
    static final String FILE_NAME = "home_intro.mp4";
    private static final String TAG = "TvHome.HomeIntro";
    private static final long MAX_BYTES = 16L * 1024 * 1024;
    private static final int MAX_DURATION_MS = 8000;
    private static final long TIMEOUT_MS = 10000;

    private final FrameLayout root;
    private final WallpaperPlayer wallpaper;
    private final File clip;
    private boolean armed;
    private Runnable finished = () -> {};
    private boolean pending;
    private TextureView view;
    private MediaPlayer player;
    private Surface surface;
    private final Runnable begin = this::play;
    private final Runnable timeout = () -> finish("timeout");

    HomeIntro(FrameLayout root, WallpaperPlayer wallpaper, Config config, boolean firstEntry) {
        this.root = root;
        this.wallpaper = wallpaper;
        armed = firstEntry;
        // Only pair the video with the fixed, undimmed poster; never with a rotation or user override.
        if (config.animations && !config.reducedMotion && config.wallpaperEnabled
                && config.wallpaperDim == 0 && config.wallpapers.size() == 1
                && Config.WALLPAPER_NAME.equals(config.wallpapers.get(0).getName())) {
            clip = new File(config.wallpapers.get(0).getParentFile(), FILE_NAME);
        } else {
            clip = null;
        }
    }

    boolean isArmed() { return armed; }

    void onFinished(Runnable action) { finished = action; }

    /** Only a fully stopped activity re-arms the entrance, not focus changes or repeated HOME. */
    void arm() { armed = true; }

    void suppress() {
        armed = false;
        cancel();
    }

    void resume() {
        if (!armed) return;
        armed = false;
        pending = true;
        wallpaper.ensureIntroPoster();
        root.removeCallbacks(begin);
        root.post(begin);
    }

    private void play() {
        int layer = wallpaper.introLayerIndex();
        if (clip == null || !clip.isFile() || clip.length() <= 0
                || clip.length() > MAX_BYTES || layer < 0 || !root.isHardwareAccelerated()) {
            Log.i(TAG, "skip: no compatible local video/poster or hardware layer");
            finish("skip");
            return;
        }
        if (view != null) return;
        TextureView texture = new TextureView(root.getContext());
        view = texture;
        texture.setOpaque(false);
        // Keep the static poster visible until the video renderer reports its first frame.
        texture.setAlpha(0.01f);
        texture.setFocusable(false);
        texture.setClickable(false);
        texture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                if (view == texture) prepare(texture, st);
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
                if (view == texture && player != null) applyCrop(texture, player.getVideoWidth(), player.getVideoHeight());
            }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                if (view == texture) {
                    // Avoid removing the child recursively from inside its surface-destruction callback.
                    view = null;
                    root.removeCallbacks(timeout);
                    releaseMedia();
                    root.post(() -> root.removeView(texture));
                    notifyFinished();
                }
                return true;
            }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
        });
        root.addView(texture, layer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.postDelayed(timeout, TIMEOUT_MS);
        if (texture.isAvailable() && player == null) prepare(texture, texture.getSurfaceTexture());
    }

    private void prepare(TextureView texture, SurfaceTexture st) {
        if (view != texture || player != null || st == null) return;
        try {
            Surface target = new Surface(st);
            surface = target;
            MediaPlayer p = new MediaPlayer();
            player = p;
            p.setSurface(target);
            p.setOnVideoSizeChangedListener((mp, w, h) -> {
                if (player == mp && view == texture) applyCrop(texture, w, h);
            });
            p.setOnPreparedListener(mp -> {
                if (player != mp || view != texture) return;
                try {
                    int duration = mp.getDuration();
                    int w = mp.getVideoWidth(), h = mp.getVideoHeight();
                    if (duration <= 0 || duration > MAX_DURATION_MS
                            || w <= 0 || h <= 0 || w > 1920 || h > 1080) {
                        finish("unsupported duration or resolution");
                        return;
                    }
                    applyCrop(texture, w, h);
                    mp.setVolume(0f, 0f);
                    mp.setLooping(false);
                    mp.start();
                    Log.i(TAG, "start");
                } catch (RuntimeException e) {
                    finish("start failed");
                }
            });
            p.setOnInfoListener((mp, what, extra) -> {
                if (player == mp && view == texture && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    texture.setAlpha(1f);
                    return true;
                }
                return false;
            });
            p.setOnCompletionListener(mp -> {
                if (player == mp) finish("complete");
            });
            p.setOnErrorListener((mp, what, extra) -> {
                if (player == mp) finish("decoder error " + what + "/" + extra);
                return true;
            });
            try (FileInputStream stream = new FileInputStream(clip)) {
                p.setDataSource(stream.getFD());
            }
            p.prepareAsync();
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "unable to prepare local intro", e);
            finish("prepare failed");
        }
    }

    private static void applyCrop(TextureView texture, int videoW, int videoH) {
        int w = texture.getWidth(), h = texture.getHeight();
        if (w <= 0 || h <= 0 || videoW <= 0 || videoH <= 0) return;
        float scale = Math.max((float) w / videoW, (float) h / videoH);
        Matrix transform = new Matrix();
        transform.setScale(videoW * scale / w, videoH * scale / h, w / 2f, h / 2f);
        texture.setTransform(transform);
    }

    void cancel() { finish("cancel"); }

    private void finish(String reason) {
        root.removeCallbacks(begin);
        root.removeCallbacks(timeout);
        TextureView old = view;
        view = null; // Reject late callbacks before releasing the decoder.
        releaseMedia();
        if (old != null) {
            root.removeView(old);
            Log.i(TAG, reason);
        }
        notifyFinished();
    }

    private void notifyFinished() {
        if (!pending) return;
        pending = false;
        finished.run();
    }

    private void releaseMedia() {
        MediaPlayer oldPlayer = player;
        player = null;
        if (oldPlayer != null) {
            try { oldPlayer.release(); }
            catch (RuntimeException e) { Log.w(TAG, "release failed", e); }
        }
        Surface oldSurface = surface;
        surface = null;
        if (oldSurface != null) oldSurface.release();
    }
}
