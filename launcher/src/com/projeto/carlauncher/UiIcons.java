package com.projeto.carlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.Locale;

public class UiIcons {

    public static final int ICON_BRIGHT_DOWN = 1;
    public static final int ICON_BRIGHT_UP = 2;
    public static final int ICON_VOL_DOWN = 3;
    public static final int ICON_VOL_UP = 4;

    private static Typeface cachedRounded = null;
    private static boolean fontChecked = false;

    public static Typeface getRoundedTypeface(Context ctx) {
        if (!fontChecked) {
            fontChecked = true;
            try {
                cachedRounded = Typeface.createFromAsset(ctx.getAssets(), "fonts/rounded.ttf");
            } catch (Exception ignored) {
                cachedRounded = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            }
        }
        return cachedRounded != null ? cachedRounded : Typeface.SANS_SERIF;
    }

    public static String cleanAuthor(String raw) {
        if (raw == null) return "";
        String s = raw;
        s = s.replace("• MPF (Gratuito)", "");
        s = s.replace("MPF (Gratuito)", "");
        s = s.replace("• Turminha do MPF", "");
        s = s.replace("Turminha do MPF", "Coleção Infantil");
        s = s.replace("(Gratuito)", "");
        s = s.replace("Gibi / Livro Ilustrado • ", "");
        s = s.replace("Gibi Ilustrado • ", "");
        s = s.replaceAll("\\s{2,}", " ").trim();
        if (s.endsWith("•")) s = s.substring(0, s.length() - 1).trim();
        return s.length() > 0 ? s : "Coleção Infantil";
    }

    public static String formatDurationMs(long ms) {
        if (ms <= 0) return "";
        long totalSec = ms / 1000L;
        long hrs = totalSec / 3600L;
        long mins = (totalSec % 3600L) / 60L;
        long secs = totalSec % 60L;
        if (hrs > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs);
        }
        return String.format(Locale.US, "%02d:%02d", mins, secs);
    }

    public static StateListDrawable makeDarkPillBg(Context ctx, int radiusDp) {
        int r = dp(ctx, radiusDp);
        int stroke = dp(ctx, 1);
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0xFF161D29);
        normal.setCornerRadius(r);
        normal.setStroke(stroke, 0x26FFFFFF);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(0xFF243044);
        pressed.setCornerRadius(r);
        pressed.setStroke(stroke, 0x66FFFFFF);

        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{}, normal);
        return states;
    }

    public static View createControlIconButton(
            Context ctx,
            int iconType,
            int tagId,
            View.OnClickListener listener,
            int marginLeftDp
    ) {
        FrameLayout box = new FrameLayout(ctx);
        box.setClickable(true);
        box.setFocusable(true);
        box.setTag(tagId);
        box.setOnClickListener(listener);
        box.setBackground(makeDarkPillBg(ctx, 14));

        int size = dp(ctx, 38);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.leftMargin = dp(ctx, marginLeftDp);
        box.setLayoutParams(lp);

        ControlGlyphView glyph = new ControlGlyphView(ctx, iconType);
        FrameLayout.LayoutParams gLp = new FrameLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22), Gravity.CENTER);
        glyph.setLayoutParams(gLp);
        box.addView(glyph);
        return box;
    }

    public static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()
        ));
    }

    public static class ControlGlyphView extends View {
        private final int type;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public ControlGlyphView(Context ctx, int type) {
            super(ctx);
            this.type = type;
            fillPaint.setColor(0xFFF1F5F9);
            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setColor(0xFFF1F5F9);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;

            if (type == ICON_BRIGHT_DOWN || type == ICON_BRIGHT_UP) {
                boolean big = (type == ICON_BRIGHT_UP);
                float r = Math.min(w, h) * (big ? 0.22f : 0.16f);
                strokePaint.setStrokeWidth(Math.max(2f, w * 0.08f));
                if (big) {
                    canvas.drawCircle(cx, cy, r, fillPaint);
                } else {
                    canvas.drawCircle(cx, cy, r, strokePaint);
                }
                int rays = big ? 8 : 6;
                float r1 = r + w * 0.09f;
                float r2 = r + w * (big ? 0.22f : 0.16f);
                for (int i = 0; i < rays; i++) {
                    double ang = i * (2.0 * Math.PI / rays);
                    canvas.drawLine(
                            (float) (cx + Math.cos(ang) * r1),
                            (float) (cy + Math.sin(ang) * r1),
                            (float) (cx + Math.cos(ang) * r2),
                            (float) (cy + Math.sin(ang) * r2),
                            strokePaint
                    );
                }
            } else if (type == ICON_VOL_DOWN || type == ICON_VOL_UP) {
                boolean loud = (type == ICON_VOL_UP);
                // Speaker cone on left
                Path sp = new Path();
                sp.moveTo(w * 0.14f, h * 0.38f);
                sp.lineTo(w * 0.30f, h * 0.38f);
                sp.lineTo(w * 0.50f, h * 0.20f);
                sp.lineTo(w * 0.50f, h * 0.80f);
                sp.lineTo(w * 0.30f, h * 0.62f);
                sp.lineTo(w * 0.14f, h * 0.62f);
                sp.close();
                canvas.drawPath(sp, fillPaint);

                strokePaint.setStrokeWidth(Math.max(2f, w * 0.085f));
                // Wave 1
                RectF a1 = new RectF(w * 0.44f, h * 0.34f, w * 0.68f, h * 0.66f);
                canvas.drawArc(a1, -45, 90, false, strokePaint);
                if (loud) {
                    // Wave 2
                    RectF a2 = new RectF(w * 0.46f, h * 0.20f, w * 0.84f, h * 0.80f);
                    canvas.drawArc(a2, -50, 100, false, strokePaint);
                }
            }
        }
    }

    public static class WifiIconView extends View {
        private boolean connected = false;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public WifiIconView(Context ctx) {
            super(ctx);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            dotPaint.setStyle(Paint.Style.FILL);
        }

        public void setConnected(boolean isConnected) {
            if (this.connected != isConnected) {
                this.connected = isConnected;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            int col = connected ? 0xFF38BDF8 : 0xFF475569;
            paint.setColor(col);
            dotPaint.setColor(col);
            paint.setStrokeWidth(Math.max(2f, w * 0.10f));

            float cx = w / 2f;
            float baseY = h * 0.78f;
            canvas.drawCircle(cx, baseY, w * 0.08f, dotPaint);

            for (int i = 1; i <= 3; i++) {
                float rad = w * (0.16f * i);
                RectF arc = new RectF(cx - rad, baseY - rad, cx + rad, baseY + rad);
                canvas.drawArc(arc, -135, 90, false, paint);
            }
        }
    }

    public static class BatteryIconView extends View {
        private int level = 100;
        private boolean charging = false;
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public BatteryIconView(Context ctx) {
            super(ctx);
            borderPaint.setColor(0xFFCBD5E1);
            borderPaint.setStyle(Paint.Style.STROKE);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        public void setBattery(int pct, boolean isCharging) {
            this.level = Math.max(0, Math.min(100, pct));
            this.charging = isCharging;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float stroke = Math.max(2f, h * 0.10f);
            borderPaint.setStrokeWidth(stroke);

            float bodyRight = w * 0.88f;
            RectF body = new RectF(stroke, h * 0.18f, bodyRight, h * 0.82f);
            canvas.drawRoundRect(body, h * 0.14f, h * 0.14f, borderPaint);

            // Terminal nub
            fillPaint.setColor(0xFFCBD5E1);
            RectF nub = new RectF(bodyRight + stroke * 0.5f, h * 0.35f, w, h * 0.65f);
            canvas.drawRoundRect(nub, h * 0.08f, h * 0.08f, fillPaint);

            // Dynamic fill
            int fillCol = charging ? 0xFF38BDF8 : (level > 30 ? 0xFF22C55E : (level > 15 ? 0xFFF59E0B : 0xFFEF4444));
            fillPaint.setColor(fillCol);
            float pad = stroke * 1.4f;
            float innerW = (bodyRight - stroke - pad * 2f) * (level / 100f);
            if (innerW > 2f) {
                RectF fill = new RectF(stroke + pad, h * 0.18f + pad, stroke + pad + innerW, h * 0.82f - pad);
                canvas.drawRoundRect(fill, h * 0.08f, h * 0.08f, fillPaint);
            }
        }
    }

    /**
     * Vetor Canvas minimalista de Sol / Amanhecer / Lua conforme o horario do dia.
     * Substitui o titulo textual "Boa tarde! Boa viagem" no topo da Home.
     */
    public static class AmbientTimeIconView extends View {
        public static final int MODE_MORNING = 0;
        public static final int MODE_DAY = 1;
        public static final int MODE_NIGHT = 2;

        private int mode = MODE_DAY;
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public AmbientTimeIconView(Context ctx) {
            super(ctx);
            glowPaint.setStyle(Paint.Style.FILL);
            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        public void setHour(int hourOfDay) {
            int next = (hourOfDay >= 5 && hourOfDay < 11) ? MODE_MORNING
                    : (hourOfDay >= 11 && hourOfDay < 18) ? MODE_DAY
                    : MODE_NIGHT;
            if (next != mode) {
                mode = next;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float s = Math.min(w, h);

            if (mode == MODE_NIGHT) {
                // Lua crescente suave + 2 estrelinhas
                glowPaint.setColor(0x2838BDF8);
                canvas.drawCircle(cx, cy, s * 0.44f, glowPaint);

                fillPaint.setColor(0xFFE0F2FE);
                float r = s * 0.27f;
                canvas.drawCircle(cx - s * 0.04f, cy, r, fillPaint);

                // Recorte da lua usando a cor de fundo do topo
                fillPaint.setColor(0xFF0A0F1A);
                canvas.drawCircle(cx + s * 0.08f, cy - s * 0.06f, r * 0.86f, fillPaint);

                fillPaint.setColor(0xFFBAE6FD);
                canvas.drawCircle(cx + s * 0.24f, cy - s * 0.20f, s * 0.042f, fillPaint);
                canvas.drawCircle(cx + s * 0.30f, cy + s * 0.02f, s * 0.028f, fillPaint);
            } else if (mode == MODE_MORNING) {
                // Sol nascente sobre linha do horizonte
                glowPaint.setColor(0x2AFBBF24);
                canvas.drawCircle(cx, cy + s * 0.04f, s * 0.44f, glowPaint);

                float horizonY = cy + s * 0.16f;
                fillPaint.setColor(0xFFFBBF24);
                RectF semi = new RectF(cx - s * 0.22f, horizonY - s * 0.22f, cx + s * 0.22f, horizonY + s * 0.22f);
                canvas.drawArc(semi, 180f, 180f, true, fillPaint);

                strokePaint.setColor(0xFFFDE68A);
                strokePaint.setStrokeWidth(Math.max(2f, s * 0.065f));
                for (int i = 0; i < 5; i++) {
                    double ang = Math.PI + (i * Math.PI / 4.0);
                    float r1 = s * 0.29f;
                    float r2 = s * 0.39f;
                    canvas.drawLine(
                            (float) (cx + Math.cos(ang) * r1),
                            (float) (horizonY + Math.sin(ang) * r1),
                            (float) (cx + Math.cos(ang) * r2),
                            (float) (horizonY + Math.sin(ang) * r2),
                            strokePaint
                    );
                }
                strokePaint.setColor(0xAA94A3B8);
                canvas.drawLine(cx - s * 0.36f, horizonY + s * 0.06f, cx + s * 0.36f, horizonY + s * 0.06f, strokePaint);
            } else {
                // Sol brilhante de dia
                glowPaint.setColor(0x2CF59E0B);
                canvas.drawCircle(cx, cy, s * 0.46f, glowPaint);

                fillPaint.setColor(0xFFFBBF24);
                float r = s * 0.21f;
                canvas.drawCircle(cx, cy, r, fillPaint);

                strokePaint.setColor(0xFFFDE047);
                strokePaint.setStrokeWidth(Math.max(2f, s * 0.065f));
                int rays = 8;
                float r1 = r + s * 0.09f;
                float r2 = r + s * 0.20f;
                for (int i = 0; i < rays; i++) {
                    double ang = i * (2.0 * Math.PI / rays);
                    canvas.drawLine(
                            (float) (cx + Math.cos(ang) * r1),
                            (float) (cy + Math.sin(ang) * r1),
                            (float) (cx + Math.cos(ang) * r2),
                            (float) (cy + Math.sin(ang) * r2),
                            strokePaint
                    );
                }
            }
        }
    }

    /**
     * Vetor Canvas discreto mostrando espaco ocupado e disponivel no tablet.
     */
    public static class StorageBarView extends View {
        private float usedFraction = 0.25f;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint usedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public StorageBarView(Context ctx) {
            super(ctx);
            trackPaint.setColor(0x3394A3B8);
            trackPaint.setStyle(Paint.Style.FILL);
            usedPaint.setStyle(Paint.Style.FILL);
            iconPaint.setColor(0xFF94A3B8);
            iconPaint.setStyle(Paint.Style.STROKE);
            iconPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        public void setUsedFraction(float fraction) {
            float clamped = Math.max(0.02f, Math.min(1f, fraction));
            if (Math.abs(clamped - usedFraction) > 0.005f) {
                usedFraction = clamped;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            // Mini icone de armazenamento (disco/cartao) a esquerda
            float iconSize = h * 0.72f;
            float iy = (h - iconSize) / 2f;
            float stroke = Math.max(1.8f, iconSize * 0.12f);
            iconPaint.setStrokeWidth(stroke);
            RectF drive = new RectF(stroke, iy + iconSize * 0.18f, iconSize, iy + iconSize * 0.88f);
            canvas.drawRoundRect(drive, iconSize * 0.16f, iconSize * 0.16f, iconPaint);
            canvas.drawLine(iconSize * 0.26f, iy + iconSize * 0.62f, iconSize * 0.42f, iy + iconSize * 0.62f, iconPaint);

            // Barra horizontal discreta (ocupado vs disponivel)
            float barLeft = iconSize + h * 0.45f;
            float barRight = w - 2f;
            float barH = Math.max(4f, h * 0.28f);
            float barTop = (h - barH) / 2f;
            float radius = barH / 2f;

            if (barRight > barLeft + 8f) {
                RectF track = new RectF(barLeft, barTop, barRight, barTop + barH);
                canvas.drawRoundRect(track, radius, radius, trackPaint);

                int fillCol = (usedFraction > 0.85f) ? 0xFFEF4444
                        : (usedFraction > 0.70f) ? 0xFFF59E0B
                        : 0xFF38BDF8;
                usedPaint.setColor(fillCol);
                float usedW = Math.max(barH, (barRight - barLeft) * usedFraction);
                RectF fill = new RectF(barLeft, barTop, barLeft + usedW, barTop + barH);
                canvas.drawRoundRect(fill, radius, radius, usedPaint);
            }
        }
    }
}
