package com.mastergram.extension;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * The glass look: translucent surfaces with a lit top edge and a hairline rim,
 * blurring what is behind a window where the phone can. A View cannot blur
 * what is drawn behind it in its own window, so the bottom bar is tinted glass
 * without blur. With the theme off every method returns the plain look.
 */
final class Glass {

    private static final int BLUR_RADIUS_DP = 24;

    private Glass() {}

    static boolean isEnabled() {
        return Config.getBlocked("glass_theme", true);
    }

    /** Whether windows are blurred right now (Android 12+, not in battery saver). */
    private static boolean canBlur(Context context) {
        if (!isEnabled() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false;
        WindowManager windows = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        return windows != null && windows.isCrossWindowBlurEnabled();
    }

    /** Full-screen page background: see-through only when the blur keeps text readable. */
    static int pageColor(Context context) {
        return canBlur(context) ? 0xD10E0E0E : Settings.SURFACE;
    }

    /** Supporting text, brighter on glass to keep its contrast. */
    static int secondaryText() {
        return isEnabled() ? 0xFFC4C4C4 : Settings.ON_SURFACE_VARIANT;
    }

    static void blurBehind(Window window, Context context) {
        if (!canBlur(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        window.setFormat(PixelFormat.TRANSLUCENT);
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        WindowManager.LayoutParams params = window.getAttributes();
        params.setBlurBehindRadius(Settings.dp(context, BLUR_RADIUS_DP));
        window.setAttributes(params);
    }

    private static boolean dialogsWatched;

    /** Give every pop-up dialog the glass look: blur behind it, a see-through card. */
    static void installDialogs() {
        if (dialogsWatched || !isEnabled() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        dialogsWatched = true;
        Windows.add(root -> root.post(() -> frost(root)));
    }

    private static void frost(View root) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !canBlur(root.getContext())) return;
            if (!(root.getLayoutParams() instanceof WindowManager.LayoutParams)) return;
            WindowManager.LayoutParams params = (WindowManager.LayoutParams) root.getLayoutParams();
            // Only real dialogs: dimmed, and not covering the whole screen.
            if (params.type != WindowManager.LayoutParams.TYPE_APPLICATION
                    || (params.flags & WindowManager.LayoutParams.FLAG_DIM_BEHIND) == 0
                    || (params.flags & WindowManager.LayoutParams.FLAG_BLUR_BEHIND) != 0
                    || params.height == WindowManager.LayoutParams.MATCH_PARENT) return;
            Drawable card = card(root);
            if (card == null) return;
            card.mutate().setAlpha(0xCC);
            params.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            params.setBlurBehindRadius(Settings.dp(root.getContext(), BLUR_RADIUS_DP));
            WindowManager windows =
                    (WindowManager) root.getContext().getSystemService(Context.WINDOW_SERVICE);
            if (windows != null) windows.updateViewLayout(root, params);
        } catch (Throwable ignored) {
            // the dialog stays as Instagram drew it
        }
    }

    /** The first visible background from the window down: the dialog's card. */
    private static Drawable card(View view) {
        Drawable background = view.getBackground();
        if (background != null && !(background instanceof InsetDrawable)
                && !(background instanceof ColorDrawable
                && Color.alpha(((ColorDrawable) background).getColor()) == 0)) return background;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                Drawable found = card(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /** A row, group or tonal button sitting on a page that is already dark. */
    static Drawable surface(Context context, int plain, float topDp, float bottomDp) {
        if (!isEnabled()) return Settings.roundedRect(plain, context, topDp, topDp, bottomDp, bottomDp);
        return pane(context, 0x1FFFFFFF, 0x12FFFFFF, 0x2EFFFFFF, topDp, bottomDp);
    }

    /** A card floating over Instagram itself, so it needs its own dark base. */
    static Drawable sheet(Context context, int plain, float radiusDp) {
        if (!isEnabled()) return Settings.roundedRect(plain, radiusDp, context);
        Drawable base = Settings.roundedRect(canBlur(context) ? 0xBF161616 : 0xF2181818,
                radiusDp, context);
        return new LayerDrawable(new Drawable[] {
                base, pane(context, 0x1FFFFFFF, 0x0AFFFFFF, 0x38FFFFFF, radiusDp, radiusDp)});
    }

    private static GradientDrawable pane(Context context, int top, int bottom, int rim,
                                         float topDp, float bottomDp) {
        GradientDrawable pane = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[] {top, bottom});
        float t = Settings.dp(context, topDp);
        float b = Settings.dp(context, bottomDp);
        pane.setCornerRadii(new float[] {t, t, t, t, b, b, b, b});
        pane.setStroke(Settings.dp(context, 1), rim);
        return pane;
    }

    /**
     * The bar's background: the glass pill, and on it a capsule under the selected
     * tab that glides to the next one. The edge facing the move leads and the
     * other follows, so the capsule stretches on the way.
     */
    private static final class BarGlass extends InsetDrawable {
        private final Paint capsule = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final int side, top, bottom, gap, maxHalf;
        private float left = -1f, right = -1f;
        private int targetLeft = -1, targetRight = -1;
        private ValueAnimator glide;

        BarGlass(Context context, Drawable pill, boolean dark) {
            // Measured against the stock floating bar: 16dp in from the sides, 54dp tall.
            super(pill, Settings.dp(context, 16), Settings.dp(context, 8),
                    Settings.dp(context, 16), Settings.dp(context, 14));
            side = Settings.dp(context, 16);
            top = Settings.dp(context, 8);
            bottom = Settings.dp(context, 14);
            gap = Settings.dp(context, 4);
            maxHalf = Settings.dp(context, 36);
            capsule.setColor(dark ? 0x3DFFFFFF : 0x17000000);
        }

        /** Move under the bar's selected tab, if it changed. Cheap enough for every frame. */
        void follow(ViewGroup bar) {
            for (int i = 0; i < bar.getChildCount(); i++) {
                View tab = bar.getChildAt(i);
                if (!tab.isSelected() || tab.getVisibility() != View.VISIBLE || tab.getWidth() == 0) continue;
                int centre = (tab.getLeft() + tab.getRight()) / 2;
                int half = Math.min(maxHalf, tab.getWidth() / 2);
                moveTo(Math.max(side + gap, centre - half),
                        Math.min(bar.getWidth() - side - gap, centre + half));
                return;
            }
        }

        private void moveTo(int newLeft, int newRight) {
            if (newLeft == targetLeft && newRight == targetRight) return;
            targetLeft = newLeft;
            targetRight = newRight;
            if (glide != null) glide.cancel();
            if (left < 0) {
                left = newLeft;
                right = newRight;
                invalidateSelf();
                return;
            }
            float fromLeft = left, fromRight = right;
            boolean rightwards = newLeft > fromLeft;
            TimeInterpolator lead = new DecelerateInterpolator(2f);
            TimeInterpolator trail = new AccelerateDecelerateInterpolator();
            glide = ValueAnimator.ofFloat(0f, 1f).setDuration(320);
            glide.setInterpolator(new LinearInterpolator());
            glide.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                float fast = lead.getInterpolation(t), slow = trail.getInterpolation(t);
                left = fromLeft + (newLeft - fromLeft) * (rightwards ? slow : fast);
                right = fromRight + (newRight - fromRight) * (rightwards ? fast : slow);
                invalidateSelf();
            });
            glide.start();
        }

        @Override
        public void draw(Canvas canvas) {
            super.draw(canvas);
            if (left < 0) return;
            box.set(left, getBounds().top + top + gap, right, getBounds().bottom - bottom - gap);
            canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, capsule);
        }
    }

    /**
     * Draw the phone's bottom bar as a floating glass pill. Only its background
     * changes: size, padding and icons stay Instagram's.
     */
    static void installTabBar(ViewGroup handle) {
        if (handle == null || !isEnabled()) return;
        // Before every frame, not only on layout: picking a tab only redraws the bar.
        handle.getViewTreeObserver().addOnPreDrawListener(() -> {
            try {
                ViewGroup bar = Hiders.tabBar(handle);
                if (bar == null || !isPhoneBar(bar)) return true;
                if (!(bar.getBackground() instanceof BarGlass)) paint(bar);
                clearTabHighlights(bar, 2);
                ((BarGlass) bar.getBackground()).follow(bar);
            } catch (Throwable ignored) {
                // the plain bar is fine; taking Instagram down is not
            }
            return true;
        });
    }

    private static final class FieldGlass extends LayerDrawable {
        FieldGlass(Drawable pane) {
            super(new Drawable[] {pane});
        }
    }

    /** The search field, and the "Add comment" field under a reel. */
    private static final String[] FIELDS = {"action_bar_search_edit_text", "comment_composer_text_view"};

    private static boolean fieldsWatched;

    /**
     * Give those fields' pills the glass look, in whichever window they open (the
     * reel viewer has its own). They stay where Instagram put them.
     */
    static void installFields() {
        if (fieldsWatched || !isEnabled()) return;
        fieldsWatched = true;
        Windows.add(window -> window.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            for (String field : FIELDS) frostField(window, field);
        }));
    }

    private static void frostField(View window, String name) {
        try {
            int id = Hiders.resolveId(window.getContext(), name);
            View pill = id == 0 ? null : window.findViewById(id);
            // The pill may be the field or a wrapper around it; a full-width
            // background is the strip behind it, which stays.
            for (int up = 0; pill != null && pill.getBackground() == null && up < 2; up++) {
                pill = pill.getParent() instanceof View ? (View) pill.getParent() : null;
            }
            if (pill == null || pill.getBackground() == null || pill.getBackground() instanceof FieldGlass
                    || pill.getWidth() == 0 || pill.getWidth() >= window.getWidth()) return;
            int night = pill.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (night == Configuration.UI_MODE_NIGHT_NO) return;
            int left = pill.getPaddingLeft(), top = pill.getPaddingTop();
            int right = pill.getPaddingRight(), bottom = pill.getPaddingBottom();
            pill.setBackground(new FieldGlass(
                    pane(pill.getContext(), 0x2BFFFFFF, 0x12FFFFFF, 0x47FFFFFF, 24f, 24f)));
            pill.setPadding(left, top, right, bottom);
        } catch (Throwable ignored) {
            // the stock pill is fine; taking Instagram down is not
        }
    }

    /**
     * Instagram gives each tab button its own selected pill, which would sit under
     * the gliding one. It is set again on every switch, so this runs every frame.
     */
    private static void clearTabHighlights(ViewGroup parent, int depth) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child.getBackground() instanceof StateListDrawable) child.setBackground(null);
            if (depth > 1 && child instanceof ViewGroup) clearTabHighlights((ViewGroup) child, depth - 1);
        }
    }

    private static boolean isPhoneBar(View bar) {
        return bar.getId() != View.NO_ID
                && "tab_bar".equals(bar.getResources().getResourceEntryName(bar.getId()));
    }

    private static void paint(View bar) {
        Context context = bar.getContext();
        boolean dark = isDark(bar);
        GradientDrawable pill = dark
                ? pane(context, 0xE0323232, 0xE0121212, 0x59FFFFFF, 32f, 32f)
                : pane(context, 0xE6FFFFFF, 0xE6E8E8E8, 0x2E000000, 32f, 32f);
        int left = bar.getPaddingLeft();
        int top = bar.getPaddingTop();
        int right = bar.getPaddingRight();
        int bottom = bar.getPaddingBottom();
        bar.setBackground(new BarGlass(context, pill, dark));
        // An InsetDrawable reports its insets as padding, which would move the icons.
        bar.setPadding(left, top, right, bottom);
    }

    /** Follow the colour Instagram painted the bar, else the system setting. */
    private static boolean isDark(View bar) {
        Drawable current = bar.getBackground();
        if (current instanceof ColorDrawable) {
            int color = ((ColorDrawable) current).getColor();
            if (Color.alpha(color) > 0x7F) return Color.luminance(color) < 0.4f;
        }
        int night = bar.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night != Configuration.UI_MODE_NIGHT_NO;
    }
}
