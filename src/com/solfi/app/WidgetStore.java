package com.solfi.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Cache nativo dos widgets: metadados em SharedPreferences e imagens em arquivos
 * no diretório privado do app. Os widgets nunca leem o IndexedDB da WebView.
 */
final class WidgetStore {

    private static final String PREFS = "solfi_widgets";
    private static final String KEY_PAYLOAD = "payload";
    private static final String DIR = "widgets";

    private WidgetStore() { }

    static File dir(Context context) {
        File d = new File(context.getFilesDir(), DIR);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File photoFile(Context context) { return new File(dir(context), "photo.jpg"); }
    static File weekFile(Context context, int i) { return new File(dir(context), "week_" + i + ".jpg"); }
    static File onThisDayFile(Context context) { return new File(dir(context), "otd.jpg"); }

    static void save(Context context, String json) throws Exception {
        JSONObject payload = new JSONObject(json);
        JSONObject clean = new JSONObject(json);

        File[] old = dir(context).listFiles();
        if (old != null) for (File f : old) deleteQuietly(f);
        JSONArray slides = payload.optJSONArray("slides");
        if (slides != null) for (int i = 0; i < slides.length(); i++) writeBase64(new File(dir(context), "s_" + i + ".jpg"), slides.optString(i));
        JSONObject photos = payload.optJSONObject("photos");
        if (photos != null) {
            java.util.Iterator<String> it = photos.keys();
            while (it.hasNext()) {
                String d = it.next();
                writeBase64(new File(dir(context), "p_" + d + ".jpg"), photos.optString(d));
            }
        }
        clean.remove("slides");
        clean.remove("photos");

        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_PAYLOAD, clean.toString()).commit();
    }

    static JSONObject load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String json = prefs.getString(KEY_PAYLOAD, null);
        if (json == null || json.isEmpty()) return null;
        try {
            return new JSONObject(json);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean writeBase64(File file, String base64) {
        if (base64 == null || base64.isEmpty()) return false;
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            if (bytes.length == 0) return false;
            FileOutputStream out = new FileOutputStream(file);
            try {
                out.write(bytes);
                out.flush();
            } finally {
                out.close();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static Bitmap decodeScaled(File file, int maxSide) {
        if (file == null || !file.exists() || file.length() == 0) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            int w = bounds.outWidth;
            int h = bounds.outHeight;
            if (w <= 0 || h <= 0) return null;
            int sample = 1;
            while (Math.max(w, h) / sample > maxSide * 2) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Exception e) {
            return null;
        }
    }

    static void deleteQuietly(File f) {
        try { if (f != null && f.exists()) f.delete(); } catch (Exception ignored) { }
    }
}
