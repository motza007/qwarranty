package com.pmdeveloper.qwarranty;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * Champagne Amber & Sapphire Indigo Aurora Backdrop + Countdown Expiry Ring for QWarranty.
 */
public final class WarrantyCanvasViews {
    private WarrantyCanvasViews() {}

    public static class AuroraBackdropView extends View {
        private final boolean lightMode;
        private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int lastW = -1, lastH = -1;
        private Shader[] orbShaders;
        private float[] orbCx, orbCy, orbR;
        private Shader[] sphereShaders;
        private float[] spCx, spCy, spR;

        public AuroraBackdropView(Context ctx, boolean light) {
            super(ctx);
            this.lightMode = light;
            rimPaint.setStyle(Paint.Style.STROKE);
        }

        private void prepareOrbs(int w, int h) {
            if (w <= 0 || h <= 0) return;
            lastW = w;
            lastH = h;
            orbCx = new float[]{ w * 0.14f, w * 0.88f, w * 0.22f, w * 0.84f };
            orbCy = new float[]{ h * 0.12f, h * 0.34f, h * 0.68f, h * 0.88f };
            orbR  = new float[]{ w * 0.82f, w * 0.80f, w * 0.78f, w * 0.80f };
            int[] cols = lightMode
                    ? new int[]{
                    Color.argb(145, 253, 211, 145), // Warm Champagne Amber
                    Color.argb(140, 129, 140, 248), // Soft Sapphire Indigo
                    Color.argb(120, 244, 182, 214), // Rose Quartz
                    Color.argb(120, 167, 139, 250)  // Violet Mist
            }
                    : new int[]{
                    Color.argb(120, 79, 70, 229),   // Sapphire Indigo
                    Color.argb(100, 124, 58, 237),  // Deep Violet
                    Color.argb(85, 217, 119, 6),    // Amber Glow
                    Color.argb(85, 56, 189, 248)    // Sky Highlight
            };
            orbShaders = new Shader[4];
            for (int i = 0; i < 4; i++) {
                orbShaders[i] = new RadialGradient(orbCx[i], orbCy[i], orbR[i],
                        new int[]{ cols[i], Color.argb(0, Color.red(cols[i]), Color.green(cols[i]), Color.blue(cols[i])) },
                        new float[]{ 0f, 1f }, Shader.TileMode.CLAMP);
            }
            spCx = new float[]{ w * 0.88f, w * 0.12f, w * 0.78f };
            spCy = new float[]{ h * 0.22f, h * 0.56f, h * 0.78f };
            spR  = new float[]{ w * 0.16f, w * 0.13f, w * 0.20f };
            sphereShaders = new Shader[3];
            for (int i = 0; i < 3; i++) {
                float r = spR[i];
                int hi = lightMode ? Color.argb(105, 255, 255, 255) : Color.argb(52, 199, 210, 254);
                int mid = lightMode ? Color.argb(30, 79, 70, 229) : Color.argb(24, 99, 102, 241);
                int edge = lightMode ? Color.argb(10, 255, 255, 255) : Color.argb(6, 129, 140, 248);
                sphereShaders[i] = new RadialGradient(
                        spCx[i] - r * 0.34f, spCy[i] - r * 0.34f, r * 1.15f,
                        new int[]{ hi, mid, edge },
                        new float[]{ 0f, 0.58f, 1f }, Shader.TileMode.CLAMP);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            canvas.drawColor(WarrantyTheme.bg(lightMode));
            if (w != lastW || h != lastH || orbShaders == null) prepareOrbs(w, h);
            if (orbShaders != null) {
                for (int i = 0; i < 4; i++) {
                    orbPaint.setShader(orbShaders[i]);
                    canvas.drawCircle(orbCx[i], orbCy[i], orbR[i], orbPaint);
                }
            }
            if (sphereShaders != null) {
                rimPaint.setStrokeWidth(Math.max(1.5f, getResources().getDisplayMetrics().density));
                rimPaint.setColor(lightMode ? Color.argb(95, 255, 255, 255) : Color.argb(36, 255, 255, 255));
                for (int i = 0; i < 3; i++) {
                    orbPaint.setShader(sphereShaders[i]);
                    canvas.drawCircle(spCx[i], spCy[i], spR[i], orbPaint);
                    canvas.drawCircle(spCx[i], spCy[i], spR[i], rimPaint);
                }
            }
            orbPaint.setShader(null);
        }
    }

    public static class ExpiryRingView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        private float ratio = 1f;
        private String centerText = "365d";

        public ExpiryRingView(Context ctx) {
            super(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(6f * d);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);

            glowPaint.setStyle(Paint.Style.STROKE);
            glowPaint.setStrokeWidth(11f * d);
            glowPaint.setStrokeCap(Paint.Cap.ROUND);

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(6f * d);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);

            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelPaint.setTypeface(Typeface.DEFAULT_BOLD);
            labelPaint.setTextSize(12.5f * d);
        }

        public void setState(long daysLeft, int totalMonths, int trackColor, int textColor) {
            float totalDays = Math.max(30f, totalMonths * 30f);
            this.ratio = daysLeft <= 0 ? 0.08f : Math.max(0.08f, Math.min(1f, daysLeft / totalDays));
            this.centerText = daysLeft <= 0 ? "0d" : (daysLeft + "d");
            int col = WarrantyTheme.expiryColor(daysLeft);
            trackPaint.setColor(trackColor);
            glowPaint.setColor(Color.argb(56, Color.red(col), Color.green(col), Color.blue(col)));
            arcPaint.setColor(col);
            labelPaint.setColor(col);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float pad = 8f * d;
            float size = Math.min(getWidth(), getHeight());
            float left = (getWidth() - size) / 2f + pad;
            float top = (getHeight() - size) / 2f + pad;
            oval.set(left, top, left + size - 2f * pad, top + size - 2f * pad);
            canvas.drawArc(oval, 0f, 360f, false, trackPaint);
            float sweep = 360f * ratio;
            canvas.drawArc(oval, -90f, sweep, false, glowPaint);
            canvas.drawArc(oval, -90f, sweep, false, arcPaint);
            canvas.drawText(centerText, oval.centerX(), oval.centerY() + 4.5f * d, labelPaint);
        }
    }
}
