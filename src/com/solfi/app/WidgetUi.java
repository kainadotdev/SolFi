package com.solfi.app;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;

import org.json.JSONObject;

import java.util.Calendar;

/** Utilidades compartilhadas pelos widgets (cores, intents, bitmaps). */
final class WidgetUi {

    static final String ACTION_MIDNIGHT = "com.solfi.app.action.MIDNIGHT";

    static final int LIGHT_BG = 0xFFFFFFFF;
    static final int LIGHT_INK = 0xFF2C2520;
    static final int LIGHT_MUTED = 0xFF8F8378;
    static final int LIGHT_TILE = 0xFFF6F0E8;
    static final int DARK_BG = 0xFF201B17;
    static final int DARK_INK = 0xFFF5EDE4;
    static final int DARK_MUTED = 0xFFA09284;
    static final int DARK_TILE = 0xFF2A231E;
    static final int ACCENT = 0xFFD95F38;
    static final int ACCENT_LIGHT = 0xFFF0865A;
    static final int GOLD = 0xFFF6BE76;

    private WidgetUi() { }

    static boolean isDark(JSONObject payload) {
        return payload != null && "dark".equals(payload.optString("theme", "light"));
    }

    static int bg(boolean dark) { return dark ? DARK_BG : LIGHT_BG; }
    static int ink(boolean dark) { return dark ? DARK_INK : LIGHT_INK; }
    static int muted(boolean dark) { return dark ? DARK_MUTED : LIGHT_MUTED; }
    static int tile(boolean dark) { return dark ? DARK_TILE : LIGHT_TILE; }

    static int parseColor(String hex, int fallback) {
        if (hex == null) return fallback;
        try { return Color.parseColor(hex); } catch (Exception e) { return fallback; }
    }

    static PendingIntent openDay(Context context, String date, int requestCode) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setAction(Intent.ACTION_VIEW);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (date != null && date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            intent.putExtra("open_date", date);
            intent.setData(Uri.parse("solfi://day/" + date));
        } else {
            intent.setData(Uri.parse("solfi://home"));
        }
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(context, requestCode, intent, flags);
    }

    static Bitmap roundBitmap(Bitmap src, float radiusPx) {
        if (src == null) return null;
        try {
            int w = src.getWidth();
            int h = src.getHeight();
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(0, 0, w, h), radiusPx, radiusPx, paint);
            if (out != src) src.recycle();
            return out;
        } catch (Exception e) {
            return src;
        }
    }

    /** Data de hoje no formato aaaa-mm-dd (fuso local do aparelho). */
    static String todayIso() {
        Calendar c = Calendar.getInstance();
        return String.format(java.util.Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    static long[] ymd(String iso) {
        try {
            String[] p = iso.split("-");
            return new long[]{Long.parseLong(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2])};
        } catch (Exception e) {
            return null;
        }
    }

    /** Dias inteiros de hoje até a data informada (negativo se já passou). */
    static int daysUntil(String iso) {
        long[] p = ymd(iso);
        if (p == null) return 0;
        Calendar target = Calendar.getInstance();
        target.set((int) p[0], (int) p[1] - 1, (int) p[2], 0, 0, 0);
        target.set(Calendar.MILLISECOND, 0);
        Calendar now = Calendar.getInstance();
        now.set(Calendar.HOUR_OF_DAY, 0);
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);
        long diff = target.getTimeInMillis() - now.getTimeInMillis();
        return (int) Math.round(diff / 86400000.0);
    }

    static final String[] MONTHS = {
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    };
    static final String[] MONTHS_SHORT = {
            "jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"
    };
    static final String[] WEEKDAYS_SHORT = {"dom", "seg", "ter", "qua", "qui", "sex", "sáb"};

    static String monthName(int monthIndex) {
        if (monthIndex < 0 || monthIndex > 11) return "";
        return MONTHS[monthIndex];
    }

    /** Desenha um calendário do mês atual para o widget quando não há foto. */
    static Bitmap calendarBitmap(Context context, String todayIso, boolean dark, int sizePx) {
        long[] p = ymd(todayIso);
        if (p == null) p = ymd(todayIso());
        int year = (int) p[0];
        int month = (int) p[1] - 1;
        int todayDay = (int) p[2];

        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(dark ? DARK_BG : 0xFFFFF7EF);

        float pad = sizePx * 0.075f;
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        title.setTextSize(sizePx * 0.095f);
        title.setColor(dark ? DARK_INK : LIGHT_INK);
        String titleText = capitalize(monthName(month)) + " " + year;
        c.drawText(titleText, pad, pad + sizePx * 0.085f, title);

        Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
        small.setTextSize(sizePx * 0.052f);
        small.setColor(dark ? DARK_MUTED : LIGHT_MUTED);
        small.setTextAlign(Paint.Align.CENTER);

        float gridTop = pad + sizePx * 0.16f;
        float cellW = (sizePx - pad * 2) / 7f;
        float bottomReserve = sizePx * 0.34f;
        float cellH = (sizePx - gridTop - bottomReserve) / 6.2f;

        for (int i = 0; i < 7; i++) {
            float cx = pad + cellW * i + cellW / 2f;
            c.drawText(WEEKDAYS_SHORT[i].toUpperCase(), cx, gridTop + cellH * 0.55f, small);
        }

        Calendar first = Calendar.getInstance();
        first.set(year, month, 1);
        int offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7; // segunda = 0
        int daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH);

        Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
        num.setTextAlign(Paint.Align.CENTER);
        num.setTextSize(sizePx * 0.068f);
        Paint circle = new Paint(Paint.ANTI_ALIAS_FLAG);
        circle.setColor(ACCENT);

        for (int d = 1; d <= daysInMonth; d++) {
            int idx = offset + d - 1;
            int row = idx / 7;
            int col = idx % 7;
            float cx = pad + cellW * col + cellW / 2f;
            float cy = gridTop + cellH * (row + 1.15f);
            if (d == todayDay) {
                c.drawCircle(cx, cy, cellW * 0.36f, circle);
                num.setColor(Color.WHITE);
                num.setTypeface(Typeface.DEFAULT_BOLD);
            } else {
                num.setColor(dark ? DARK_INK : LIGHT_INK);
                num.setTypeface(Typeface.DEFAULT);
            }
            Paint.FontMetrics fm = num.getFontMetrics();
            c.drawText(String.valueOf(d), cx, cy - (fm.ascent + fm.descent) / 2f, num);
        }
        return bmp;
    }

    static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
