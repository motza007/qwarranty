package com.pmdeveloper.qwarranty;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * Dimensional 3D Liquid Glass (Champagne Amber & Sapphire Indigo Aurora) Design Tokens for QWarranty.
 */
public final class WarrantyTheme {
    public static final int LIGHT_BG = Color.parseColor("#F5F4FB");
    public static final int DARK_BG = Color.parseColor("#0B0E17");

    public static final int LIGHT_TEXT = Color.parseColor("#0F172A");
    public static final int DARK_TEXT = Color.parseColor("#F8FAFC");
    public static final int LIGHT_MUTED = Color.parseColor("#475569");
    public static final int DARK_MUTED = Color.parseColor("#CBD5E1");

    public static final int ACCENT_INDIGO = Color.parseColor("#4F46E5");
    public static final int ACCENT_VIOLET = Color.parseColor("#7C3AED");

    public static final int STATUS_SAFE = Color.parseColor("#059669");
    public static final int STATUS_WARN = Color.parseColor("#D97706");
    public static final int STATUS_EXPIRED = Color.parseColor("#E11D48");

    private WarrantyTheme() {}

    public static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static int bg(boolean light) { return light ? LIGHT_BG : DARK_BG; }
    public static int textPrimary(boolean light) { return light ? LIGHT_TEXT : DARK_TEXT; }
    public static int textMuted(boolean light) { return light ? LIGHT_MUTED : DARK_MUTED; }
    public static int primary(boolean light) { return light ? ACCENT_INDIGO : Color.parseColor("#818CF8"); }
    public static int amberTxt(boolean light) { return light ? Color.parseColor("#B45309") : Color.parseColor("#FDE68A"); }

    public static int expiryColor(long daysLeft) {
        if (daysLeft <= 0) return STATUS_EXPIRED;
        if (daysLeft <= 60) return STATUS_WARN;
        return STATUS_SAFE;
    }

    public static Drawable glassSurface(Context ctx, int radiusDp, boolean light) {
        float r = dp(ctx, radiusDp);
        int[] baseCols = light
                ? new int[]{ Color.parseColor("#D8FFFFFF"), Color.parseColor("#A6F6F5FF") }
                : new int[]{ Color.parseColor("#3823284A"), Color.parseColor("#2013162D") };
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, baseCols);
        base.setCornerRadius(r);
        base.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#F2FFFFFF") : Color.parseColor("#54FFFFFF"));

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{ Color.parseColor("#66FFFFFF"), Color.parseColor("#00FFFFFF"), Color.parseColor("#00FFFFFF") }
                        : new int[]{ Color.parseColor("#24FFFFFF"), Color.parseColor("#00FFFFFF"), Color.parseColor("#00FFFFFF") });
        sheen.setCornerRadius(r);

        return new LayerDrawable(new Drawable[]{ base, sheen });
    }

    public static void applyGlassDepth(View v, int radiusDp, boolean light, int elevationDp) {
        v.setBackground(glassSurface(v.getContext(), radiusDp, light));
        v.setElevation(dp(v.getContext(), elevationDp));
        if (Build.VERSION.SDK_INT >= 28) {
            int shadowCol = light ? Color.parseColor("#3B4F46E5") : Color.parseColor("#66000000");
            v.setOutlineAmbientShadowColor(shadowCol);
            v.setOutlineSpotShadowColor(shadowCol);
        }
    }

    public static void attachPressScale(View v) {
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            }
            return false;
        });
    }

    public static GradientDrawable modalSurface(Context ctx, int radiusDp, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#FAFFFFFF"), Color.parseColor("#F6F5F3FF") }
                : new int[]{ Color.parseColor("#F6111426"), Color.parseColor("#F4181D36") };
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, fills);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#FFDDE2F2") : Color.parseColor("#55FFFFFF"));
        return gd;
    }

    public static GradientDrawable modalInput(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(light ? Color.parseColor("#F1F5F9") : Color.parseColor("#EB1E243D"));
        gd.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#CBD5E1") : Color.parseColor("#44FFFFFF"));
        return gd;
    }

    public static GradientDrawable luminousPill(Context ctx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor("#4338CA"), Color.parseColor("#4F46E5"), Color.parseColor("#7C3AED") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), Color.parseColor("#88FFFFFF"));
        return gd;
    }

    public static GradientDrawable solidPill(Context ctx, int radiusDp, int fillColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(fillColor);
        gd.setStroke(Math.max(1, dp(ctx, 1)), Color.parseColor("#55FFFFFF"));
        return gd;
    }

    public static GradientDrawable mutedPill(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(light ? Color.parseColor("#9EFFFFFF") : Color.parseColor("#28FFFFFF"));
        gd.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#DCFFFFFF") : Color.parseColor("#38FFFFFF"));
        return gd;
    }

    public static GradientDrawable amberBento(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{ Color.parseColor("#D8FEF3C7"), Color.parseColor("#BAFDE68A") }
                        : new int[]{ Color.parseColor("#55F59E0B"), Color.parseColor("#35D97706") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#EEFFFFFF") : Color.parseColor("#66FBBF24"));
        return gd;
    }

    public static Drawable floatingDockBg(Context ctx, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#E6FFFFFF"), Color.parseColor("#C8F3F1FF") }
                : new int[]{ Color.parseColor("#581C213D"), Color.parseColor("#420D1021") };
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, fills);
        gd.setCornerRadius(dp(ctx, 28));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#FAFFFFFF") : Color.parseColor("#5CFFFFFF"));
        return gd;
    }

    public static ImageView vectorIcon(Context ctx, int resId, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tintColor, PorterDuff.Mode.SRC_IN);
        int px = dp(ctx, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return iv;
    }
}
