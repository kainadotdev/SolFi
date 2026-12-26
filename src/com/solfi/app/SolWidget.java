package com.solfi.app;

import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.*;
import android.widget.RemoteViews;
import org.json.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/** Widget único: dia, data, evento (ou contagem) e foto. */
public class SolWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        updateWidgets(c, m, ids);
        WidgetUpdater.scheduleMidnight(c);
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        updateWidgets(c, m, new int[]{id});
    }
    static void updateWidgets(Context c, AppWidgetManager m, int[] ids) {
        JSONObject p = WidgetStore.load(c);
        String today = WidgetUi.todayIso();
        JSONArray items = p == null ? null : p.optJSONArray("items");
        String own = "", other = "", next = "";
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            String d = it.optString("d"), n = it.optString("n");
            if (d.equals(today)) {
                if (it.optBoolean("m")) own += (own.length() > 0 ? "\n" : "") + n;
                else if (other.length() == 0) other = n;
            } else if (d.compareTo(today) > 0 && next.length() == 0) {
                int days = WidgetUi.daysUntil(d);
                next = days + (days == 1 ? " dia até " : " dias até ") + n;
            }
        }
        String info = own.length() > 0 ? own : other.length() > 0 ? other : next;
        File f = new File(WidgetStore.dir(c), "p_" + today + ".jpg");
        // Sem foto no dia: usa a padrão
        List<Bitmap> photos = new ArrayList<Bitmap>();
        Bitmap special = WidgetStore.decodeScaled(f, 360);
        if (special != null) photos.add(special);
        for (int i = 0; special == null && i < 8; i++) {
            Bitmap b = WidgetStore.decodeScaled(new File(WidgetStore.dir(c), "s_" + i + ".jpg"), 360);
            if (b != null) photos.add(b);
        }
        Bitmap photo = photos.isEmpty() ? null : photos.get(0);
        Date now = new Date();
        Locale br = new Locale("pt", "BR");
        for (int id : ids) {
            Bundle o = m.getAppWidgetOptions(id);
            int w = Math.max(40, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110));
            int h = Math.max(40, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110));
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_sol);
            v.setImageViewBitmap(R.id.w_photo, background(photo, w, h));
            v.setViewVisibility(R.id.w_flip, photos.size() > 1 ? View.VISIBLE : View.GONE);
            if (photos.size() > 1) {
                Intent s = new Intent(c, SlideService.class).putExtra("w", w).putExtra("h", h)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                s.setData(android.net.Uri.parse(s.toUri(Intent.URI_INTENT_SCHEME)));
                v.setRemoteAdapter(R.id.w_flip, s);
            }
            v.setOnClickPendingIntent(R.id.w_box, WidgetUi.openDay(c, today, 101));
            v.setInt(R.id.w_box, "setGravity", photo != null ? Gravity.BOTTOM | Gravity.LEFT : Gravity.CENTER);
            v.setTextViewText(R.id.w_day, new SimpleDateFormat("d", br).format(now));
            v.setTextViewTextSize(R.id.w_day, TypedValue.COMPLEX_UNIT_SP, Math.max(20, Math.min(64, Math.min(w, h) / 3)));
            v.setTextViewText(R.id.w_date, new SimpleDateFormat(w < 150 ? "EEE, MMM" : "EEEE, MMMM", br).format(now));
            v.setTextViewText(R.id.w_info, info);
            v.setViewVisibility(R.id.w_date, h < 80 ? View.GONE : View.VISIBLE);
            v.setViewVisibility(R.id.w_info, h < 110 ? View.GONE : View.VISIBLE);
            v.setOnClickPendingIntent(R.id.w_root, WidgetUi.openDay(c, today, 101));
            m.updateAppWidget(id, v);
            if (photos.size() > 1) m.notifyAppWidgetViewDataChanged(id, R.id.w_flip);
        }
    }
    /** Recorta a foto na proporção do widget, escurece e arredonda. */
    static Bitmap background(Bitmap src, int w, int h) {
        float k = Math.min(1f, 500f / Math.max(w, h));
        int bw = Math.max(1, (int) (w * k)), bh = Math.max(1, (int) (h * k));
        Bitmap out = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setColor(0xFF181A1B);
        if (src != null) {
            BitmapShader s = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float z = Math.max(bw / (float) src.getWidth(), bh / (float) src.getHeight());
            Matrix mx = new Matrix();
            mx.setScale(z, z);
            mx.postTranslate((bw - src.getWidth() * z) / 2, (bh - src.getHeight() * z) / 2);
            s.setLocalMatrix(mx);
            paint.setShader(s);
        }
        float r = 18 * k;
        cv.drawRoundRect(new RectF(0, 0, bw, bh), r, r, paint);
        if (src != null) {
            paint.setShader(null);
            paint.setColor(0x66000000);
            cv.drawRoundRect(new RectF(0, 0, bw, bh), r, r, paint);
        }
        return out;
    }
}
