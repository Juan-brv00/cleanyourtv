package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Native, opt-in app panel. Retains the stock app grid for the complete catalogue. */
final class ExecutivePanel extends FrameLayout {
    static final int MAX_FAVOURITES = 5;
    private static final int ACCENT = 0xFFA5C7AF;
    private final FrameLayout root;
    private final Runnable openAll, focusTop;
    private final java.util.function.Consumer<Intent> openApp;
    private final LinearLayout content;
    private final List<View> tiles = new ArrayList<>();
    private final List<TextView> labels = new ArrayList<>();
    private final TextView heading;
    private final View.OnLayoutChangeListener layoutListener;
    private int last = 0;
    private String lastKey;
    private final List<String> keys = new ArrayList<>();

    ExecutivePanel(FrameLayout root, Runnable openAll, Runnable focusTop,
                   java.util.function.Consumer<Intent> openApp) {
        super(root.getContext());
        this.root = root;
        this.openAll = openAll;
        this.focusTop = focusTop;
        this.openApp = openApp;
        setFocusable(false);
        setClipChildren(false);
        setClipToPadding(false);
        content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setFocusable(false);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        addView(content, new FrameLayout.LayoutParams(-1, -1));
        heading = new TextView(getContext());
        heading.setText(R.string.bmw_executive_favourites);
        heading.setTextColor(0xFFB5C3B9);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setIncludeFontPadding(false);
        heading.setFocusable(false);
        root.addView(this, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT));
        layoutListener = (v, l, t, r, b, ol, ot, or, ob) -> {
            if (r-l != or-ol || b-t != ob-ot) position();
        };
        root.addOnLayoutChangeListener(layoutListener);
        position();
    }

    private static GradientDrawable rounded(int colour, float radius, int stroke, int width) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(colour);
        shape.setCornerRadius(radius);
        if (width > 0) shape.setStroke(width, stroke);
        return shape;
    }

    private Drawable tileBackground(float ratio) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, rounded(0xFF283B30,
                23 * ratio, ACCENT, Math.max(1, Math.round(3 * ratio))));
        states.addState(new int[0], rounded(0xFF1C2421,
                23 * ratio, 0xFF35443B, Math.max(1, Math.round(ratio))));
        return states;
    }

    private float scale() {
        return Math.max(0.5f, root.getHeight() > 0 ? root.getHeight() / 1080f :
                getResources().getDisplayMetrics().heightPixels / 1080f);
    }

    private int px(float units) { return Math.round(units * scale()); }

    private void position() {
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) getLayoutParams();
        p.leftMargin = Math.round(w * .029f);
        p.topMargin = Math.round(h * .331f);
        p.width = Math.round(w * .326f);
        p.height = Math.round(h * .595f);
        setLayoutParams(p);
        setBackground(rounded(0xF716201B, px(30), 0xFF3B4B40, Math.max(1, px(1))));
        content.setPadding(px(25), px(23), px(25), px(23));
        heading.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(24));
        for (TextView label : labels) label.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(26));
        for (View tile : tiles) tile.setBackground(tileBackground(scale()));
    }

    /** Prefer the existing dock order. Skip duplicate, hidden or non-launchable packages. */
    void refresh(List<String> candidates) {
        final boolean hadFocus = hasFocus();
        String priorKey = lastKey;
        boolean previouslyOnlyAllApps = keys.size() == 1 && "".equals(keys.get(0));
        PackageManager pm = getContext().getPackageManager();
        List<Entry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String pkg : candidates) {
            if (pkg == null || pkg.isEmpty() || pkg.equals(getContext().getPackageName()) || !seen.add(pkg)) continue;
            try {
                Intent intent = pm.getLeanbackLaunchIntentForPackage(pkg);
                if (intent == null) intent = pm.getLaunchIntentForPackage(pkg);
                if (intent == null) continue;
                android.content.pm.ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                entries.add(new Entry(pkg, pm.getApplicationLabel(info).toString(), pm.getApplicationIcon(info), intent));
            } catch (PackageManager.NameNotFoundException | SecurityException ignored) { continue; }
            if (entries.size() == MAX_FAVOURITES) break;
        }
        entries.add(new Entry("", getContext().getString(R.string.bmw_executive_all_apps),
                getContext().getDrawable(R.drawable.ic_apps_pill), null));
        content.removeAllViews();
        tiles.clear();
        labels.clear();
        keys.clear();
        // Always reserve three rows to preserve the visual proportions even with fewer apps.
        LinearLayout.LayoutParams header = new LinearLayout.LayoutParams(-1, -2);
        header.bottomMargin = px(14);
        content.addView(heading, header);
        for (int row = 0; row < 3; row++) {
            LinearLayout line = new LinearLayout(getContext());
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setFocusable(false);
            line.setClipChildren(false);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, 0, 1f);
            if (row > 0) rowLp.topMargin = px(14);
            content.addView(line, rowLp);
            for (int col = 0; col < 2; col++) {
                int i = row * 2 + col;
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, -1, 1f);
                if (col > 0) cellLp.leftMargin = px(16);
                if (i >= entries.size()) {
                    View empty = new View(getContext());
                    empty.setFocusable(false);
                    line.addView(empty, cellLp);
                    continue;
                }
                Entry entry = entries.get(i);
                LinearLayout tile = makeTile(entry, i);
                line.addView(tile, cellLp);
                tiles.add(tile);
                keys.add(entry.key);
            }
        }
        int previous = keys.indexOf(priorKey);
        last = previouslyOnlyAllApps && keys.size() > 1 ? 0
                : previous >= 0 ? previous : Math.max(0, Math.min(last, tiles.size()-1));
        lastKey = keys.get(last);
        position();
        if (hadFocus && getVisibility() == VISIBLE) post(this::focusLast);
    }

    private LinearLayout makeTile(Entry entry, int i) {
        Context ctx = getContext();
        LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(px(12), px(10), px(12), px(13));
        tile.setFocusable(true);
        tile.setFocusableInTouchMode(true);
        tile.setClickable(true);
        tile.setDefaultFocusHighlightEnabled(false);
        tile.setContentDescription(entry.label);
        tile.setBackground(tileBackground(scale()));
        ImageView icon = new ImageView(ctx);
        icon.setImageDrawable(entry.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        icon.setPadding(px(32), px(4), px(32), px(4));
        tile.addView(icon, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView label = new TextView(ctx);
        label.setText(entry.label);
        label.setTextColor(0xFFE4EAE5);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(26));
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setIncludeFontPadding(false);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(label, new LinearLayout.LayoutParams(-1, -2));
        labels.add(label);
        tile.setOnFocusChangeListener((v, focused) -> {
            if (focused) { last = i; lastKey = entry.key; }
        });
        tile.setOnClickListener(v -> {
            if (entry.intent == null) openAll.run();
            else openApp.accept(new Intent(entry.intent));
        });
        // Navigation deliberately stays inside the grid, except ascending to the real top controls.
        tile.setOnKeyListener((v, code, event) -> {
            int direction;
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT: direction = ExecutiveNavigation.LEFT; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: direction = ExecutiveNavigation.RIGHT; break;
                case KeyEvent.KEYCODE_DPAD_UP: direction = ExecutiveNavigation.UP; break;
                case KeyEvent.KEYCODE_DPAD_DOWN: direction = ExecutiveNavigation.DOWN; break;
                default: return false;
            }
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                int to = ExecutiveNavigation.next(i, tiles.size(), direction);
                if (to < 0) focusTop.run();
                else if (to != i) tiles.get(to).requestFocus();
            }
            return true;
        });
        return tile;
    }

    void focusLast() {
        if (getVisibility() != VISIBLE || tiles.isEmpty()) return;
        tiles.get(Math.max(0, Math.min(last, tiles.size()-1))).requestFocus();
    }

    void close() {
        root.removeOnLayoutChangeListener(layoutListener);
        root.removeView(this);
    }

    private static final class Entry {
        final String key, label;
        final Drawable icon;
        final Intent intent;
        Entry(String key, String label, Drawable icon, Intent intent) {
            this.key = key; this.label = label; this.icon = icon; this.intent = intent;
        }
    }
}
