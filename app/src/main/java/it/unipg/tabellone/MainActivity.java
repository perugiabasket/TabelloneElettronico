package it.unipg.tabellone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.hardware.display.DisplayManager;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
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
    private AudioTrack hornTrack;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = getSharedPreferences("tabellone", MODE_PRIVATE); // impostazioni e partita, conservate tra un avvio e l'altro
        console = new WebView(this);
        setupWebView(console);
        console.addJavascriptInterface(new Bridge(), "AndroidTV");
        setContentView(console);
        enterFullScreen();
        console.loadUrl(PAGE);

        displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        displayManager.registerDisplayListener(this, ui);
        setVolumeControlStream(AudioManager.STREAM_MUSIC); // i tasti volume regolano la sirena
    }

    /** Sirena generata da Android (non dal browser): suona sempre, anche durante il mirroring. */
    @SuppressWarnings("deprecation")
    private void playHorn() {
        try {
            if (hornTrack == null) {
                int sr = 44100, n = (int) (sr * 1.5);
                short[] buf = new short[n];
                double[] fr = {220.0, 277.18, 329.63};
                for (int i = 0; i < n; i++) {
                    double t = (double) i / sr, x = 0;
                    for (double f : fr) x += 2 * ((t * f) % 1.0) - 1;
                    double env = Math.min(1.0, t / 0.03) * Math.min(1.0, (1.5 - t) / 0.15);
                    buf[i] = (short) (x / 3 * env * 0.7 * 32767);
                }
                hornTrack = new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, n * 2, AudioTrack.MODE_STATIC);
                hornTrack.write(buf, 0, n);
            }
            if (hornTrack.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) hornTrack.stop();
            hornTrack.reloadStaticData();
            hornTrack.play();
        } catch (Exception e) {
            hornTrack = null;
        }
    }

    static void setupWebView(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        w.setWebViewClient(new WebViewClient());
        w.setWebChromeClient(new WebChromeClient()); // abilita prompt()/confirm() della pagina
        w.setBackgroundColor(0xFF000000);
    }

    @Override
    protected void onResume() {
        super.onResume();
        enterFullScreen();
        updatePresentation();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enterFullScreen(); // dopo prompt/dialoghi o swipe, nasconde di nuovo le barre
    }

    /** Schermo intero "immersivo": nasconde barra di stato, barra di navigazione e barra delle app (Samsung). */
    @SuppressWarnings("deprecation")
    private void enterFullScreen() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 28) {
            w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    @Override
    protected void onPause() {
        js("window.__save && window.__save()"); // salva subito quando l'app va in secondo piano
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        displayManager.unregisterDisplayListener(this);
        dismissPresentation();
        if (hornTrack != null) hornTrack.release();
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
        public void horn() {
            ui.post(new Runnable() {
                @Override
                public void run() {
                    playHorn();
                }
            });
        }

        @JavascriptInterface
        public void save(String key, String value) {
            prefs.edit().putString(key, value).apply();
        }

        @JavascriptInterface
        public String load(String key) {
            return prefs.getString(key, null);
        }

        @JavascriptInterface
        public boolean hasTv() {
            return presentation != null;
        }
    }
}
