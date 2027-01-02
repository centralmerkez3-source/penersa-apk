package com.penersa.dograma;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {
    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private String pendingWidgetAction = null;

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                Uri dataUri = result.getData().getData();
                if (dataUri != null) {
                    results = new Uri[]{dataUri};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        });

    public class AndroidBridge {
        @JavascriptInterface
        public void shareJsonBackup(String filename, String jsonContent) {
            runOnUiThread(() -> {
                try {
                    Intent sendIntent = new Intent(Intent.ACTION_SEND);
                    sendIntent.setType("application/json");
                    sendIntent.putExtra(Intent.EXTRA_SUBJECT, filename);
                    sendIntent.putExtra(Intent.EXTRA_TITLE, filename);
                    sendIntent.putExtra(Intent.EXTRA_TEXT, jsonContent);
                    startActivity(Intent.createChooser(sendIntent, "Google Drive / WhatsApp ile Yedek Paylaş"));
                } catch (Exception e) {
                    Intent fallback = new Intent(Intent.ACTION_SEND);
                    fallback.setType("text/plain");
                    fallback.putExtra(Intent.EXTRA_SUBJECT, filename);
                    fallback.putExtra(Intent.EXTRA_TEXT, jsonContent);
                    startActivity(Intent.createChooser(fallback, "Yedeği Paylaş"));
                }
            });
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(() -> {
                PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                if (pm != null && webView != null) {
                    PrintDocumentAdapter adapter = webView.createPrintDocumentAdapter("PENERSA_Rapor");
                    pm.print("PENERSA_Rapor", adapter, new PrintAttributes.Builder().build());
                }
            });
        }

        @JavascriptInterface
        public void updateWidgetSummary(int orderCount, int pozCount, String totalText, String lastCustomer, String updatedTime) {
            runOnUiThread(() -> {
                try {
                    PenersaWidgetProvider.saveSummary(MainActivity.this, orderCount, pozCount, totalText, lastCustomer, updatedTime);
                } catch (Exception ignored) {
                }
            });
        }
    }

    private void dispatchWidgetActionIfReady() {
        if (webView == null || pendingWidgetAction == null || pendingWidgetAction.isEmpty()) return;
        final String action = pendingWidgetAction.replaceAll("[^a-zA-Z0-9_]", "");
        pendingWidgetAction = null;
        if (action.isEmpty()) return;
        webView.postDelayed(() -> {
            if (webView != null) {
                webView.evaluateJavascript("if(window.__handlePenersaWidgetAction){window.__handlePenersaWidgetAction('" + action + "');}", null);
            }
        }, 350);
    }

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        android.view.View root = findViewById(R.id.webView);
        if (root != null && root.getParent() instanceof android.view.View) {
            android.view.View container = (android.view.View) root.getParent();
            container.setBackgroundColor(Color.parseColor("#094c3a"));
            ViewCompat.setOnApplyWindowInsetsListener(container, (v, windowInsets) -> {
                Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsetsCompat.CONSUMED;
            });
        }

        if (getIntent() != null) {
            pendingWidgetAction = getIntent().getStringExtra(PenersaWidgetProvider.EXTRA_WIDGET_ACTION);
        }

        webView = findViewById(R.id.webView);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setCacheMode(WebSettings.LOAD_NO_CACHE);
        webView.clearCache(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setUseWideViewPort(false);
        ws.setLoadWithOverviewMode(false);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                dispatchWidgetActionIfReady();
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                Intent intent = params.createIntent();
                try {
                    fileChooserLauncher.launch(intent);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        webView.loadUrl("file:///android_asset/dograma_cizim_hesaplama.html?v=B90");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null) {
            String act = intent.getStringExtra(PenersaWidgetProvider.EXTRA_WIDGET_ACTION);
            if (act != null && !act.isEmpty()) {
                pendingWidgetAction = act;
                dispatchWidgetActionIfReady();
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript("(function(){return window.__handleAndroidBack ? window.__handleAndroidBack() : false;})()", value -> {
                if (!"true".equals(value)) {
                    if (webView.canGoBack()) {
                        webView.goBack();
                    } else {
                        MainActivity.super.onBackPressed();
                    }
                }
            });
        } else {
            super.onBackPressed();
        }
    }
}
