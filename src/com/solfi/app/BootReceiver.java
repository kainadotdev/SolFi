package com.solfi.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Após reiniciar o aparelho ou atualizar o app, reagenda a virada do dia e redesenha os widgets. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        WidgetUpdater.scheduleMidnight(context);
        WidgetUpdater.updateAll(context);
    }
}
