package com.mastergram.extension;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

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

    /** Marks the background this class gave the bar, so it is applied only once. */
    private static final class BarGlass extends InsetDrawable {
        BarGlass(Drawable pill, int side, int top, int bottom) {
            super(pill, side, top, side, bottom);
        }
    }

    /**
     * Draw the phone's bottom bar as a floating glass pill. Only its background
     * changes: size, padding and icons stay Instagram's.
     */
    static void installTabBar(ViewGroup handle) {
        if (handle == null || !isEnabled()) return;
        handle.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            try {
                ViewGroup bar = Hiders.tabBar(handle);
                if (bar == null || bar.getBackground() instanceof BarGlass || !isPhoneBar(bar)) return;
                paint(bar);
            } catch (Throwable ignored) {
                // the plain bar is fine; taking Instagram down is not
            }
        });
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
        // Measured against the stock floating bar: 16dp in from the sides, 54dp tall.
        bar.setBackground(new BarGlass(pill, Settings.dp(context, 16), Settings.dp(context, 8),
                Settings.dp(context, 14)));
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
