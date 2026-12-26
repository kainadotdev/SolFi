package com.solfi.app;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.*;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import org.json.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Ponte com os calendários Google já sincronizados no aparelho. */
public class CalBridge {
    private final Activity a;
    CalBridge(Activity a) { this.a = a; }

    @JavascriptInterface public boolean granted() {
        return a.checkSelfPermission(Manifest.permission.READ_CALENDAR) == 0
            && a.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == 0;
    }
    @JavascriptInterface public void ask() {
        a.requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, 77);
    }
    @JavascriptInterface public void addAccount() {
        Intent i = new Intent(Settings.ACTION_ADD_ACCOUNT);
        i.putExtra(Settings.EXTRA_ACCOUNT_TYPES, new String[]{"com.google"});
        a.startActivity(i);
    }
    @JavascriptInterface public String calendars() {
        JSONArray out = new JSONArray();
        try {
            Cursor c = a.getContentResolver().query(Calendars.CONTENT_URI,
                new String[]{"_id", "calendar_displayName", "account_name", "calendar_access_level"},
                "account_type=?", new String[]{"com.google"}, "account_name");
            while (c != null && c.moveToNext())
                out.put(new JSONObject().put("id", c.getString(0)).put("name", c.getString(1))
                    .put("account", c.getString(2)).put("write", c.getInt(3) >= 500));
            if (c != null) c.close();
        } catch (Exception e) { }
        return out.toString();
    }
    private static SimpleDateFormat fmt(String p, boolean utc) {
        SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
        if (utc) f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f;
    }
    /** ids: números separados por vírgula. Retorna "null" se a leitura falhar. */
    @JavascriptInterface public String events(String ids) {
        JSONArray out = new JSONArray();
        if (!ids.matches("\\d+(,\\d+)*")) return "[]";
        try {
            long now = System.currentTimeMillis(), day = 86400000L;
            Uri.Builder u = Instances.CONTENT_URI.buildUpon();
            ContentUris.appendId(u, now - 400 * day);
            ContentUris.appendId(u, now + 800 * day);
            Cursor c = a.getContentResolver().query(u.build(),
                new String[]{"event_id", "begin", "end", "allDay", "title", "displayColor"},
                "calendar_id IN (" + ids + ")", null, "begin");
            while (c != null && c.moveToNext()) {
                boolean all = c.getInt(3) == 1;
                Date b = new Date(c.getLong(1)), e = new Date(Math.max(c.getLong(1), c.getLong(2) - (all ? day : 0)));
                out.put(new JSONObject().put("gid", c.getString(0)).put("begin", c.getLong(1)).put("title", c.getString(4))
                    .put("color", String.format("#%06x", c.getInt(5) & 0xFFFFFF)).put("allDay", all).put("date", fmt("yyyy-MM-dd", all).format(b)).put("endDate", fmt("yyyy-MM-dd", all).format(e))
                    .put("start", fmt("HH:mm", false).format(b)).put("end", fmt("HH:mm", false).format(new Date(c.getLong(2)))));
            }
            if (c != null) c.close();
        } catch (Exception e) { return "null"; }
        return out.toString();
    }
    /** Cria ou atualiza; devolve o id no Google, ou "" se falhar. */
    @JavascriptInterface public String save(String json) {
        try {
            JSONObject j = new JSONObject(json);
            boolean all = j.getBoolean("allDay");
            SimpleDateFormat f = fmt("yyyy-MM-dd HH:mm", all);
            String date = j.getString("date"), last = j.optString("endDate", date), rr = j.optString("rrule");
            long begin = f.parse(date + " " + (all ? "00:00" : j.getString("start"))).getTime();
            long end = f.parse(last + " " + (all ? "00:00" : j.getString("end"))).getTime() + (all ? 86400000L : 0);
            if (end <= begin) end = begin + 3600000L;
            ContentValues v = new ContentValues();
            v.put("title", j.getString("title"));
            v.put("eventLocation", j.optString("location"));
            v.put("description", j.optString("description"));
            v.put("dtstart", begin);
            v.put("allDay", all ? 1 : 0);
            v.put("eventTimezone", all ? "UTC" : TimeZone.getDefault().getID());
            if (rr.length() > 0) {
                v.put("rrule", rr);
                v.put("duration", all ? "P1D" : "P" + "T" + ((end - begin) / 1000) + "S");
                v.putNull("dtend");
            } else {
                v.put("dtend", end);
                v.putNull("rrule");
                v.putNull("duration");
            }
            ContentResolver r = a.getContentResolver();
            String gid = j.optString("gid");
            if (gid.length() == 0 || r.update(ContentUris.withAppendedId(Events.CONTENT_URI, Long.parseLong(gid)), v, null, null) == 0) {
                v.put("calendar_id", Long.parseLong(j.getString("cal")));
                if (rr.length() == 0) { v.remove("rrule"); v.remove("duration"); } else v.remove("dtend");
                gid = r.insert(Events.CONTENT_URI, v).getLastPathSegment();
            }
            r.delete(Reminders.CONTENT_URI, "event_id=?", new String[]{gid});
            if (!j.isNull("reminder")) {
                ContentValues m = new ContentValues();
                m.put("event_id", Long.parseLong(gid));
                m.put("minutes", j.getInt("reminder"));
                m.put("method", 1);
                r.insert(Reminders.CONTENT_URI, m);
            }
            return gid;
        } catch (Exception e) { return ""; }
    }
    @JavascriptInterface public void remove(String gid) {
        try { a.getContentResolver().delete(ContentUris.withAppendedId(Events.CONTENT_URI, Long.parseLong(gid)), null, null); }
        catch (Exception e) { }
    }
}
