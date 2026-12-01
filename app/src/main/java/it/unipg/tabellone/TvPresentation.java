package it.unipg.tabellone;

import android.app.Presentation;
import android.content.Context;
import android.os.Bundle;
import android.view.Display;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

/** Contenuto mostrato sulla TV: solo il tabellone, aggiornato dalla console del tablet. */
class TvPresentation extends Presentation {

    private WebView tv;
    private boolean ready = false;
    private String pendingState = null;
    private final Runnable onReady;

    TvPresentation(Context outerContext, Display display, Runnable onReady) {
        super(outerContext, display, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        this.onReady = onReady;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        tv = new WebView(getContext());
        MainActivity.setupWebView(tv);
        tv.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                ready = true;
                if (pendingState != null) {
                    deliver(pendingState);
                    pendingState = null;
                }
                onReady.run();
            }
        });
        setContentView(tv);
        tv.loadUrl("file:///android_asset/index.html#tv-local");
    }

    void deliver(String json) {
        if (tv == null) return;
        if (!ready) {
            if (json.startsWith("{\"t\":\"s\"")) pendingState = json; // tiene solo l'ultimo stato
            return;
        }
        tv.evaluateJavascript("window.__tvMsg && window.__tvMsg(" + JSONObject.quote(json) + ")", null);
    }

    @Override
    protected void onStop() {
        if (tv != null) {
            tv.destroy();
            tv = null;
            ready = false;
        }
        super.onStop();
    }
}
