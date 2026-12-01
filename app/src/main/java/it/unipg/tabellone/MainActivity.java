package it.unipg.tabellone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Console del tabellone (sul tablet).
 * Quando il tablet trasmette lo schermo a una TV (Miracast / Smart View / "Trasmetti schermo")
 * o è collegato via HDMI, Android vede la TV come "schermo di presentazione":
 * su quello mostriamo SOLO il tabellone (TvPresentation), mentre il tablet tiene i comandi.
 */
public class MainActivity extends Activity implements DisplayManager.DisplayListener {

    private static final String PAGE = "file:///android_asset/index.html";

    private WebView console;
    private DisplayManager displayManager;
    private volatile TvPresentation presentation;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        console = new WebView(this);
        setupWebView(console);
        console.addJavascriptInterface(new Bridge(), "AndroidTV");
        setContentView(console);
        console.loadUrl(PAGE);

        displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        displayManager.registerDisplayListener(this, ui);
    }

    static void setupWebView(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        w.setWebViewClient(new WebViewClient());
        w.setWebChromeClient(new WebChromeClient()); // abilita prompt()/confirm() della pagina
        w.setBackgroundColor(0xFF000000);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePresentation();
    }

    @Override
    protected void onDestroy() {
        displayManager.unregisterDisplayListener(this);
        dismissPresentation();
        console.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        new AlertDialog.Builder(this)
                .setMessage("Chiudere il tabellone?")
                .setPositiveButton("Esci", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        finish();
                    }
                })
                .setNegativeButton("Annulla", null)
                .show();
    }

    /* ---------- gestione schermo esterno ---------- */

    @Override
    public void onDisplayAdded(int displayId) {
        updatePresentation();
    }

    @Override
    public void onDisplayRemoved(int displayId) {
        updatePresentation();
    }

    @Override
    public void onDisplayChanged(int displayId) {
        updatePresentation();
    }

    private void updatePresentation() {
        Display[] displays = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION);
        Display target = displays.length > 0 ? displays[0] : null;

        TvPresentation p = presentation;
        if (p != null && (target == null || p.getDisplay().getDisplayId() != target.getDisplayId())) {
            dismissPresentation();
        }
        if (target != null && presentation == null) {
            final TvPresentation np = new TvPresentation(this, target, new Runnable() {
                @Override
                public void run() {
                    js("window.__tvReady && window.__tvReady()");
                }
            });
            np.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface d) {
                    if (presentation == np) {
                        presentation = null;
                        js("window.__tvStatus && window.__tvStatus(false)");
                    }
                }
            });
            try {
                np.show();
                presentation = np;
                js("window.__tvStatus && window.__tvStatus(true)");
            } catch (WindowManager.InvalidDisplayException e) {
                presentation = null;
            }
        }
    }

    private void dismissPresentation() {
        TvPresentation p = presentation;
        presentation = null;
        if (p != null) {
            p.dismiss();
            js("window.__tvStatus && window.__tvStatus(false)");
        }
    }

    private void js(String code) {
        if (console != null) console.evaluateJavascript(code, null);
    }

    /* ---------- ponte JavaScript: console -> schermo TV ---------- */

    private class Bridge {
        @JavascriptInterface
        public void send(final String json) {
            ui.post(new Runnable() {
                @Override
                public void run() {
                    TvPresentation p = presentation;
                    if (p != null) p.deliver(json);
                }
            });
        }

        @JavascriptInterface
        public boolean hasTv() {
            return presentation != null;
        }
    }
}
