package com.curolia.app;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.webkit.WebView;
import androidx.core.graphics.Insets;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.curolia.app.nav.NativeScreenPlugin;
import com.curolia.app.session.SessionPlugin;
import com.getcapacitor.BridgeActivity;
import com.getcapacitor.WebViewListener;
import org.json.JSONObject;

/** The app as a web view with native screens over it: what ships until the app's own router ({@link MainActivity}) has taken over. */
public class WebActivity extends BridgeActivity {

    private String pendingShareText = null;
    private Insets safeAreaInsets = null;

    /** The logo shows at most this long, so that a web app that fails to load is not hidden by it. */
    private static final long OPENING_MILLIS = 8000;

    private final long startedAt = SystemClock.elapsedRealtime();
    private boolean opening = true;

    /**
     * Takes Android's opening screen with the logo away. Until then it covers the web app while
     * that loads, which has a logo of its own. {@code what} is the screen that is ready, for the log.
     */
    public void opened(String what) {
        if (!opening) return;
        opening = false;
        Log.i("CuroliaLaunch", "Opened with " + what + " after " + (SystemClock.elapsedRealtime() - startedAt) + " ms");
        // Android asks again when it draws a frame, which nothing may cause by itself.
        getWindow().getDecorView().invalidate();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this).setKeepOnScreenCondition(() -> opening);
        new Handler(Looper.getMainLooper()).postDelayed(() -> opened("nothing ready yet"), OPENING_MILLIS);
        // Render behind system bars; web content applies its own safe-area offsets.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        registerPlugin(SessionPlugin.class);
        registerPlugin(NativeScreenPlugin.class);
        super.onCreate(savedInstanceState);
        installSafeAreaInsetsBridge();
        handleShareIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShareIntent(intent);
    }

    @Override
    public void onResume() {
        super.onResume();
        flushPendingShare();
    }

    private void handleShareIntent(Intent intent) {
        if (intent == null) return;
        if (!Intent.ACTION_SEND.equals(intent.getAction())) return;

        String type = intent.getType();
        if (type == null || !type.startsWith("text/")) return;

        String sharedText = extractShareText(intent);
        if (sharedText == null || sharedText.isEmpty()) return;

        intent.setAction(null);
        deliverShareToWebView(sharedText);
    }

    private String extractShareText(Intent intent) {
        CharSequence extra = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (extra == null) return null;
        return extra.toString().trim();
    }

    private void deliverShareToWebView(String text) {
        if (getBridge() == null || getBridge().getWebView() == null) {
            pendingShareText = text;
            return;
        }

        String script =
            "try {"
                + "window.dispatchEvent(new CustomEvent('curolia:native-share', { detail: { text: "
                + JSONObject.quote(text)
                + " } }));"
                + "} catch (e) {}";

        getBridge()
            .getWebView()
            .post(() -> getBridge().getWebView().evaluateJavascript(script, null));
    }

    private void flushPendingShare() {
        if (pendingShareText == null) return;
        if (getBridge() == null || getBridge().getWebView() == null) return;
        String text = pendingShareText;
        pendingShareText = null;
        deliverShareToWebView(text);
    }

    private void installSafeAreaInsetsBridge() {
        if (getBridge() == null || getBridge().getWebView() == null) {
            return;
        }

        View root = (View) getBridge().getWebView().getParent();
        if (root == null) {
            return;
        }

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            safeAreaInsets = safe;
            injectSafeAreaCss(safe);
            return insets;
        });

        // A page load drops the injected values, and insets are only dispatched on change.
        getBridge().addWebViewListener(new WebViewListener() {
            @Override
            public void onPageCommitVisible(WebView view, String url) {
                if (safeAreaInsets != null) injectSafeAreaCss(safeAreaInsets);
            }
        });

        root.requestApplyInsets();
    }

    private void injectSafeAreaCss(Insets safe) {
        if (getBridge() == null || getBridge().getWebView() == null) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int top = Math.round(safe.top / density);
        int right = Math.round(safe.right / density);
        int bottom = Math.round(safe.bottom / density);
        int left = Math.round(safe.left / density);

        String script =
            "try {" +
            "document.documentElement.style.setProperty('--safe-area-inset-top', '" + top + "px');" +
            "document.documentElement.style.setProperty('--safe-area-inset-right', '" + right + "px');" +
            "document.documentElement.style.setProperty('--safe-area-inset-bottom', '" + bottom + "px');" +
            "document.documentElement.style.setProperty('--safe-area-inset-left', '" + left + "px');" +
            "} catch (e) {}";

        getBridge().getWebView().post(() -> getBridge().getWebView().evaluateJavascript(script, null));
    }
}
