package com.solfi.app;

import android.webkit.JavascriptInterface;

/** Ponte JS → nativo exposta como window.SolFiNative. */
public class WidgetBridge {

    private final MainActivity activity;

    WidgetBridge(MainActivity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public void updateWidgets(String json) {
        if (json == null || json.isEmpty()) return;
        try {
            WidgetStore.save(activity.getApplicationContext(), json);
            WidgetUpdater.updateAll(activity.getApplicationContext());
        } catch (Exception e) {
            // Uma falha nos widgets nunca deve derrubar o app.
        }
    }

    @JavascriptInterface
    public void saveFile(String filename, String mime, String base64) {
        if (base64 == null) return;
        activity.startSaveFile(filename, mime, base64);
    }
}
