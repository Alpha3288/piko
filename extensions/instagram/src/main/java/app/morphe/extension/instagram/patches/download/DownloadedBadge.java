/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.download;

import static app.morphe.extension.instagram.utils.IgStr.str;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.instagram.db.PikoDownloadHistoryDb;

/**
 * Marks download buttons whose media are all in the download history. The mark is a view overlay
 * so the tints Instagram and Piko apply to the icon itself never recolor it. Main thread only.
 */
final class DownloadedBadge {
    private static final Map<ImageView, Binding> BOUND = new WeakHashMap<>();
    private static boolean listening;

    private DownloadedBadge() {}

    private static final class Binding {
        final BadgeDrawable badge;
        List<String> mediaPks = Collections.emptyList();
        CharSequence description;

        Binding(BadgeDrawable badge) {
            this.badge = badge;
        }
    }

    static void bind(ImageView button, List<String> mediaPks, CharSequence description) {
        PikoDownloadHistoryDb history = PikoDownloadHistoryDb.getInstance(button.getContext());
        if (!listening) {
            listening = true;
            history.addListener(() -> refreshAll(history));
        }
        Binding binding = BOUND.get(button);
        if (binding == null) {
            BadgeDrawable badge = new BadgeDrawable(button.getResources().getDisplayMetrics().density);
            // Overlay drawables are not laid out with the view, so they follow its size by hand.
            button.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                    badge.setBounds(0, 0, right - left, bottom - top));
            badge.setBounds(0, 0, button.getWidth(), button.getHeight());
            binding = new Binding(badge);
            BOUND.put(button, binding);
        }
        binding.mediaPks = mediaPks;
        binding.description = description;
        apply(button, binding, history);
    }

    static void unbind(ImageView button) {
        Binding binding = BOUND.remove(button);
        if (binding != null) button.getOverlay().remove(binding.badge);
    }

    private static void refreshAll(PikoDownloadHistoryDb history) {
        for (Map.Entry<ImageView, Binding> entry : new ArrayList<>(BOUND.entrySet())) {
            ImageView button = entry.getKey();
            if (button != null) apply(button, entry.getValue(), history);
        }
    }

    private static void apply(ImageView button, Binding binding, PikoDownloadHistoryDb history) {
        boolean downloaded = !binding.mediaPks.isEmpty();
        for (String mediaPk : binding.mediaPks) {
            if (!history.containsAnyVisual(mediaPk)) {
                downloaded = false;
                break;
            }
        }
        button.getOverlay().remove(binding.badge);
        binding.badge.setInsets(button.getPaddingRight(), button.getPaddingTop());
        if (downloaded) button.getOverlay().add(binding.badge);
        button.setContentDescription(downloaded
                ? binding.description + ", " + str("piko_downloaded_badge")
                : binding.description);
    }

    /** A filled dot with a check, centred on the icon's top-right corner. */
    private static final class BadgeDrawable extends Drawable {
        private static final int FILL_COLOR = 0xFF0095F6;

        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint check = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float radius;
        private int insetRight;
        private int insetTop;

        BadgeDrawable(float density) {
            radius = 5 * density;
            fill.setColor(FILL_COLOR);
            check.setColor(Color.WHITE);
            check.setStyle(Paint.Style.STROKE);
            check.setStrokeWidth(1.5f * density);
            check.setStrokeCap(Paint.Cap.ROUND);
            check.setStrokeJoin(Paint.Join.ROUND);
        }

        void setInsets(int right, int top) {
            insetRight = right;
            insetTop = top;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            float cx = Math.min(bounds.right - radius, bounds.right - insetRight);
            float cy = Math.max(bounds.top + radius, bounds.top + insetTop);
            canvas.drawCircle(cx, cy, radius, fill);
            path.reset();
            path.moveTo(cx - radius * 0.45f, cy);
            path.lineTo(cx - radius * 0.1f, cy + radius * 0.35f);
            path.lineTo(cx + radius * 0.5f, cy - radius * 0.35f);
            canvas.drawPath(path, check);
        }

        @Override
        public void setAlpha(int alpha) {
            fill.setAlpha(alpha);
            check.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            fill.setColorFilter(colorFilter);
            check.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
