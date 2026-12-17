package com.khayt.game;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#0E1D3A"));
        w.setNavigationBarColor(Color.parseColor("#0E1D3A"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0E1D3A"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setLongClickable(false);
        webView.setHapticFeedbackEnabled(false);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // لحفظ تقدم اللاعب (localStorage)
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);

        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new Bridge(), "KhaytApp");
        setContentView(webView);

        webView.loadUrl("file:///android_asset/index.html");

        // إشعارات التحديث
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        } else {
            checkUpdate();
        }
        UpdateJob.schedule(this);
    }

    // جسر بسيط للنسخ والمشاركة (رمز النسخة الاحتياطية)
    public class Bridge {
        @android.webkit.JavascriptInterface
        public void share(String text) {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(android.content.Intent.EXTRA_TEXT, text);
            android.content.Intent c = android.content.Intent.createChooser(i, null);
            c.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(c);
        }

        @android.webkit.JavascriptInterface
        public void copy(final String text) {
            runOnUiThread(() -> {
                android.content.ClipboardManager m = (android.content.ClipboardManager)
                        getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                m.setPrimaryClip(android.content.ClipData.newPlainText("code", text));
            });
        }
    }

    private void checkUpdate() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> UpdateJob.check(app)).start();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        checkUpdate();
    }

    @Override
    public void onBackPressed() {
        // نسأل اللعبة أولًا: هل عالجت زر الرجوع؟ وإلا نغلق التطبيق.
        webView.evaluateJavascript("window.khaytBack ? window.khaytBack() : false", value -> {
            if (!"true".equals(value)) {
                finish();
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        webView.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
