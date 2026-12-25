package com.solfi.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * SolFi Android: uma WebView carregando o solfi.html embutido em assets/.
 * O HTML é servido em https://solfi.local/ via shouldInterceptRequest, o que dá
 * uma origem segura e estável para o IndexedDB funcionar offline, sem internet.
 */
public class MainActivity extends Activity {

    private static final int REQ_FILE = 1001;
    private static final int REQ_SAVE = 1002;
    private static final String HOST = "solfi.local";
    private static final String START_URL = "https://solfi.local/solfi.html";

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private byte[] pendingSaveBytes;
    private String pendingOpenDate;
    private boolean pageLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = (WebView) findViewById(R.id.webview);
        webView.setBackgroundColor(0xFFFAF6F0);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setLoadWithOverviewMode(false);
        s.setUseWideViewPort(false);
        s.setTextZoom(100);

        webView.addJavascriptInterface(new WidgetBridge(this), "SolFiNative");
        webView.addJavascriptInterface(new CalBridge(this), "SolFiCal");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri != null && HOST.equals(uri.getHost())) {
                    String path = uri.getPath();
                    if (path == null || path.equals("/") || path.equals("/solfi.html") || path.equals("/index.html")) {
                        try {
                            InputStream in = getAssets().open("solfi.html");
                            Map<String, String> headers = new HashMap<String, String>();
                            headers.put("Cache-Control", "no-store");
                            headers.put("Access-Control-Allow-Origin", "*");
                            return new WebResourceResponse("text/html", "utf-8", 200, "OK", headers, in);
                        } catch (IOException e) {
                            return null;
                        }
                    }
                    return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                            new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageLoaded = true;
                deliverPendingOpenDate();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    String[] accept = params.getAcceptTypes();
                    boolean imageOnly = accept != null && accept.length > 0 && accept[0] != null
                            && accept[0].trim().toLowerCase().startsWith("image/");
                    intent.setType(imageOnly ? "image/*" : "*/*");
                    if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    startActivityForResult(intent, REQ_FILE);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
            }
        });

        handleIntent(getIntent());
        webView.loadUrl(START_URL);
        WidgetUpdater.scheduleMidnight(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String date = intent.getStringExtra("open_date");
        if (date != null && date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            pendingOpenDate = date;
            deliverPendingOpenDate();
        }
    }

    private void deliverPendingOpenDate() {
        if (!pageLoaded || pendingOpenDate == null || webView == null) return;
        final String date = pendingOpenDate;
        pendingOpenDate = null;
        webView.post(new Runnable() {
            @Override
            public void run() {
                webView.evaluateJavascript(
                        "window.__solfiOpenDay && window.__solfiOpenDay('" + date + "')", null);
            }
        });
    }

    /** Chamado pela ponte JS (thread da UI) para exportar o backup via SAF. */
    public void startSaveFile(final String filename, final String mime, final String base64) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    pendingSaveBytes = Base64.decode(base64, Base64.DEFAULT);
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType(mime == null || mime.isEmpty() ? "application/json" : mime);
                    intent.putExtra(Intent.EXTRA_TITLE,
                            filename == null || filename.isEmpty() ? "solfi-backup.solfi.json" : filename);
                    startActivityForResult(intent, REQ_SAVE);
                } catch (Exception e) {
                    pendingSaveBytes = null;
                    Toast.makeText(MainActivity.this, "Não foi possível abrir o salvamento do backup.", Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            if (filePathCallback != null) {
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
            return;
        }
        if (requestCode == REQ_SAVE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingSaveBytes != null) {
                OutputStream out = null;
                try {
                    out = getContentResolver().openOutputStream(data.getData(), "w");
                    if (out != null) {
                        out.write(pendingSaveBytes);
                        out.flush();
                        Toast.makeText(this, "Backup salvo.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Não foi possível salvar o backup.", Toast.LENGTH_LONG).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "Não foi possível salvar o backup.", Toast.LENGTH_LONG).show();
                } finally {
                    try { if (out != null) out.close(); } catch (IOException ignored) { }
                    pendingSaveBytes = null;
                }
            } else {
                pendingSaveBytes = null;
                Toast.makeText(this, "Backup cancelado.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView != null && webView.canGoBack()) {
            webView.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (webView != null) {
            webView.removeJavascriptInterface("SolFiNative");
        }
        super.onDestroy();
    }

    private void syncCalendar() {
        if (webView != null) webView.evaluateJavascript("window.__gsync && window.__gsync()", null);
    }
    @Override protected void onResume() { super.onResume(); syncCalendar(); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        syncCalendar();
    }
}
