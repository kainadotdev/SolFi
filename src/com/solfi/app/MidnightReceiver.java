package com.solfi.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Recebe o alarme da meia-noite, atualiza os widgets e agenda o próximo dia. */
public class MidnightReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        WidgetUpdater.updateAll(context);
        WidgetUpdater.scheduleMidnight(context);
    }
}
