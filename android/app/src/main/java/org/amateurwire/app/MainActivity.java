package org.amateurwire.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.WebView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.getcapacitor.BridgeActivity;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Thin wrapper around the AmateurWire web client.
 *
 * Every 2 s it asks the page whether the user is in a room (client.js globals
 * `inRoom` / `currentRoom`). While in a room it keeps a foreground service
 * running so audio continues with the screen off or the app in the background.
 */
public class MainActivity extends BridgeActivity {

    public static final String ACTION_LEAVE = "org.amateurwire.app.LEAVE";

    private static final long POLL_MS = 2000;
    private static final String POLL_JS =
        "(function(){try{return JSON.stringify({" +
        "r:(typeof inRoom!=='undefined'&&inRoom)?1:0," +
        "n:(typeof currentRoom!=='undefined'&&currentRoom)?String(currentRoom):''" +
        "})}catch(e){return '{}'}})()";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean inRoom = false;
    private String room = "";
    private String host = "";

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            checkRoom();
            handler.postDelayed(this, POLL_MS);
        }
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Android 15 draws apps edge to edge: pad the page clear of the status
        // bar, navigation bar, camera cutout and keyboard
        View content = findViewById(android.R.id.content);
        content.setBackgroundColor(0xFF0F172A);
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout()
                | WindowInsetsCompat.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
            .setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
            .setAppearanceLightNavigationBars(false);

        WebView wv = webView();
        if (wv != null) {
            // The page is laid out for its own font sizes; the system font
            // scale made labels overflow onto the tile buttons
            wv.getSettings().setTextZoom(100);
        }
        if (wv != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Keep the page's renderer at high priority when the app is in the background
            wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { onBack(this); }
        });

        handler.post(poll);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && ACTION_LEAVE.equals(intent.getAction())) leaveRoom();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(poll);
        CallService.stop(this);
        super.onDestroy();
    }

    private WebView webView() {
        return getBridge() != null ? getBridge().getWebView() : null;
    }

    private void checkRoom() {
        final WebView wv = webView();
        if (wv == null) return;
        wv.evaluateJavascript(POLL_JS, value -> {
            boolean nowIn = false;
            String name = "";
            try {
                // value is a JSON string literal holding our JSON object
                String inner = new JSONArray("[" + value + "]").optString(0, "{}");
                JSONObject o = new JSONObject(inner);
                nowIn = o.optInt("r", 0) == 1;
                name = o.optString("n", "");
            } catch (Exception ignored) { }

            String h = "";
            String url = wv.getUrl();
            if (url != null) {
                Uri u = Uri.parse(url);
                if (u.getHost() != null) h = u.getHost();
            }

            if (nowIn && (!inRoom || !name.equals(room) || !h.equals(host))) {
                CallService.start(this, name, h);
            } else if (!nowIn && inRoom) {
                CallService.stop(this);
            }
            inRoom = nowIn;
            room = name;
            host = h;
        });
    }

    private void leaveRoom() {
        WebView wv = webView();
        if (wv != null) {
            wv.evaluateJavascript("(function(){try{if(typeof logout==='function')logout()}catch(e){}})()", null);
        }
        inRoom = false;
        CallService.stop(this);
    }

    private void onBack(OnBackPressedCallback cb) {
        if (inRoom) {
            new AlertDialog.Builder(this)
                .setTitle(room.isEmpty() ? "Leave the room?" : "Leave " + room + "?")
                .setPositiveButton("Leave", (d, w) -> leaveRoom())
                .setNegativeButton("Stay", null)
                .show();
            return;
        }
        WebView wv = webView();
        if (wv != null && wv.canGoBack()) {
            wv.goBack();
            return;
        }
        cb.setEnabled(false);
        getOnBackPressedDispatcher().onBackPressed();
        cb.setEnabled(true);
    }
}
