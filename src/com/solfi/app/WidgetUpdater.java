package com.solfi.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.Calendar;

/** Dispara a atualização de todos os widgets e agenda a virada do dia. */
final class WidgetUpdater {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private WidgetUpdater() { }

    static void updateAll(final Context context) {
        final Context app = context.getApplicationContext();
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                try {
                    AppWidgetManager manager = AppWidgetManager.getInstance(app);
                    int[] ids = manager.getAppWidgetIds(new ComponentName(app, SolWidget.class));
                    if (ids.length > 0) SolWidget.updateWidgets(app, manager, ids);
                } catch (Exception e) {
                    // Widgets são um extra; nunca propagar erro.
                }
            }
        });
    }

    /** Agenda um alarme para a próxima meia-noite local (e o receiver reagenda). */
    static void scheduleMidnight(Context context) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent intent = new Intent(context, MidnightReceiver.class);
            intent.setAction(WidgetUi.ACTION_MIDNIGHT);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(context, 4242, intent, flags);

            Calendar next = Calendar.getInstance();
            next.set(Calendar.HOUR_OF_DAY, 0);
            next.set(Calendar.MINUTE, 0);
            next.set(Calendar.SECOND, 5);
            next.set(Calendar.MILLISECOND, 0);
            next.add(Calendar.DAY_OF_YEAR, 1);

            if (Build.VERSION.SDK_INT >= 23) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
            }
        } catch (Exception e) {
            // sem alarme: os widgets ainda atualizam ao abrir o app e pelo updatePeriodMillis
        }
    }
}
