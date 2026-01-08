package com.example.simplebrowser;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.material.bottomsheet.BottomSheetBehavior;


public class MainActivity extends AppCompatActivity {

    private static final String PREFS = "sensor_prefs";
    private static final String KEY_LAT = "lat";
    private static final String KEY_LON = "lon";
    private static final String KEY_ACC = "acc";
    private static final String KEY_TZ = "tz";
    private static final String KEY_LOCALE = "locale";

    private WebView webView;
    private EditText urlBar;
    private Button btnGo;

//    private Button btnCoordinatesIcon;
//    private Button btnDesktopIcon;

    private BottomSheetBehavior<LinearLayout> sheetBehavior;
    private LinearLayout bottomSheet;

    private EditText etLatitude, etLongitude, etAccuracy, etTimeZone, etLocale;
    private Button btnApply, btnReset, btnCloseSheet;

    private SharedPreferences prefs;
    private boolean isDesktopMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // REQUIRED for keyboard to resize layout
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setContentView(R.layout.activity_main);

        // ---- find views ----
        urlBar = findViewById(R.id.urlBar);
        btnGo = findViewById(R.id.btnGo);
        webView = findViewById(R.id.webView);

//        btnCoordinatesIcon = findViewById(R.id.btnCoordinatesIcon);
//        btnDesktopIcon = findViewById(R.id.btnDesktopIcon);

        bottomSheet = findViewById(R.id.bottomSheet);
        etLatitude = findViewById(R.id.etLatitude);
        etLongitude = findViewById(R.id.etLongitude);
        etAccuracy = findViewById(R.id.etAccuracy);
        etTimeZone = findViewById(R.id.etTimeZone);
        etLocale = findViewById(R.id.etLocale);
        btnApply = findViewById(R.id.btnApply);
        btnReset = findViewById(R.id.btnReset);
        btnCloseSheet = findViewById(R.id.btnCloseSheet);

//        LinearLayout footerBar = findViewById(R.id.footerBar);
        View root = findViewById(R.id.root);

        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        // ---- TOP inset handling ----
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, insets.top, insets.right, 0);
            return windowInsets;
        });

        Button btnMenu = findViewById(R.id.btnMenu);

        btnMenu.setOnClickListener(v -> {
            androidx.appcompat.widget.PopupMenu popup =
                    new androidx.appcompat.widget.PopupMenu(MainActivity.this, btnMenu);
            popup.getMenuInflater().inflate(R.menu.browser_menu, popup.getMenu());

            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();

                if (id == R.id.menu_coordinates) {
                    // open bottom sheet
                    if (sheetBehavior.getState() == BottomSheetBehavior.STATE_HIDDEN) {
                        sheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                    } else {
                        sheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
                    }
                    return true;
                }

                if (id == R.id.menu_desktop) {
                    isDesktopMode = !isDesktopMode;
                    applyDesktopMode();
                    webView.reload();
                    Toast.makeText(this, isDesktopMode ? "Desktop mode ON" : "Desktop mode OFF", Toast.LENGTH_SHORT).show();
                    return true;
                }

                if (id == R.id.menu_refresh) {
                    webView.reload();
                    return true;
                }

                return false;
            });

            popup.show();
        });
        // ---- FOOTER inset handling ----
//        ViewCompat.setOnApplyWindowInsetsListener(footerBar, (v, windowInsets) -> {
//            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
//            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
//            lp.bottomMargin = insets.bottom;
//            v.setLayoutParams(lp);
//            return windowInsets;
//        });

        // ---- BottomSheet inset (Apply/Reset above nav bar) ----
//        ViewCompat.setOnApplyWindowInsetsListener(bottomSheet, (v, windowInsets) -> {
//            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
//            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(),sys.bottom + 20, insets.bottom);
//            return windowInsets;
//        });
        ViewCompat.setOnApplyWindowInsetsListener(bottomSheet, (v, windowInsets) -> {
            Insets sys = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());

            v.setPadding(
                    v.getPaddingLeft(),
                    v.getPaddingTop(),
                    v.getPaddingRight(),
                    sys.bottom + 20   // keep Apply/Reset above phone footer
            );

            return windowInsets;
        });

        // ---- BottomSheet behavior ----
        sheetBehavior = BottomSheetBehavior.from(bottomSheet);
        sheetBehavior.setHideable(true);
        sheetBehavior.setSkipCollapsed(false);
        sheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);

        // ---- Setup WebView ----
        setupWebView();
        webView.loadUrl("https://www.google.com");
        urlBar.setText("https://www.google.com");

        // ---- URL BAR ----
        btnGo.setOnClickListener(v -> loadUrlFromBar());
        urlBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO) {
                loadUrlFromBar();
                return true;
            }
            return false;
        });

        // ---- FOOTER BUTTONS ----
//        btnCoordinatesIcon.setOnClickListener(v -> {
//            if (sheetBehavior.getState() == BottomSheetBehavior.STATE_HIDDEN) {
//                sheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
//            } else {
//                sheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
//            }
//        });

//        btnDesktopIcon.setOnClickListener(v -> {
//            isDesktopMode = !isDesktopMode;
//            applyDesktopMode();
//            webView.reload();
//            Toast.makeText(this, isDesktopMode ? "Desktop mode ON" : "Desktop mode OFF", Toast.LENGTH_SHORT).show();
//        });

        // ---- BOTTOM SHEET BUTTONS ----
        btnCloseSheet.setOnClickListener(v -> sheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN));

        btnApply.setOnClickListener(v -> {
            saveValues();
            applyInjectionToWebView();
            sheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
            webView.reload();
            Toast.makeText(this, "Sensor values applied", Toast.LENGTH_SHORT).show();
        });

        btnReset.setOnClickListener(v -> {
            prefs.edit().clear().apply();
            loadSavedValues();
            applyInjectionToWebView();
            sheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
            webView.reload();
            Toast.makeText(this, "Sensor values reset", Toast.LENGTH_SHORT).show();
        });

        loadSavedValues();

        // ---- BACK BUTTON ----
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack();
                else {
                    setEnabled(false);
                    MainActivity.super.onBackPressed();
                }
            }
        });

        // =====================================================================
        //  KEYBOARD AUTO–LIFT FOR BOTTOM SHEET  (Your Requested Feature)
        // =====================================================================
        final View content = findViewById(android.R.id.content);
        final LinearLayout bs = bottomSheet;
        final BottomSheetBehavior<LinearLayout> behavior = sheetBehavior;

        content.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            private final Rect rect = new Rect();

            @Override
            public void onGlobalLayout() {
                content.getWindowVisibleDisplayFrame(rect);

                int screenHeight = content.getRootView().getHeight();
                int visibleHeight = rect.height();
                int keyboardHeight = screenHeight - visibleHeight;

                boolean kbVisible = keyboardHeight > screenHeight * 0.15;

                View focused = getCurrentFocus();

                if (kbVisible && focused != null && isCoordinatesField(focused)) {

                    // Only expand if user is typing coordinates
                    behavior.setState(BottomSheetBehavior.STATE_EXPANDED);

                    // Lift sheet above keyboard
                    bs.setPadding(
                            bs.getPaddingLeft(),
                            bs.getPaddingTop(),
                            bs.getPaddingRight(),
                            keyboardHeight
                    );

                    // Ensure field stays visible
                    focused.post(focused::requestFocus);

                } else {
                    // Reset padding when keyboard hidden or unrelated field opened
                    bs.setPadding(
                            bs.getPaddingLeft(),
                            bs.getPaddingTop(),
                            bs.getPaddingRight(),
                            0
                    );
                }
            }
        });

    }

    // =====================================================
    //            REMAINING METHODS ARE UNCHANGED
    // =====================================================
    private boolean isCoordinatesField(View v) {
        return v == etLatitude ||
                v == etLongitude ||
                v == etAccuracy ||
                v == etTimeZone ||
                v == etLocale;
    }

    private void loadUrlFromBar() {
        String url = urlBar.getText().toString().trim();
        if (url.isEmpty()) return;
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://www.google.com/search?q=" + url.replace(" ", "+");
        }
        webView.loadUrl(url);
    }

    private void applyDesktopMode() {
        WebSettings ws = webView.getSettings();
        if (isDesktopMode) {
            ws.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119 Safari/537.36");
            ws.setLoadWithOverviewMode(true);
            ws.setUseWideViewPort(true);
            webView.setInitialScale(100);
        } else {
            ws.setUserAgentString(null);
            ws.setLoadWithOverviewMode(false);
            ws.setUseWideViewPort(false);
            webView.setInitialScale(0);
        }
    }

    private void setupWebView() {

        // ----- ENABLE COOKIE STORAGE -----
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        // ----- WEBVIEW CLIENT -----
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                applyInjectionToWebView();

                // Persist login cookies
                CookieManager.getInstance().flush();
            }
        });

        // ----- CHROME CLIENT (GEOLOCATION) -----
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin,
                                                           android.webkit.GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }
        });

        // ----- WEBVIEW SETTINGS -----
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);

        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);

        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
    }


    private void loadSavedValues() {
        etLatitude.setText(prefs.getString(KEY_LAT, ""));
        etLongitude.setText(prefs.getString(KEY_LON, ""));
        etAccuracy.setText(prefs.getString(KEY_ACC, ""));
        etTimeZone.setText(prefs.getString(KEY_TZ, ""));
        etLocale.setText(prefs.getString(KEY_LOCALE, ""));
    }

    private void saveValues() {
        prefs.edit()
                .putString(KEY_LAT, etLatitude.getText().toString().trim())
                .putString(KEY_LON, etLongitude.getText().toString().trim())
                .putString(KEY_ACC, etAccuracy.getText().toString().trim())
                .putString(KEY_TZ, etTimeZone.getText().toString().trim())
                .putString(KEY_LOCALE, etLocale.getText().toString().trim())
                .apply();
    }

    private void applyInjectionToWebView() {
        String lat = prefs.getString(KEY_LAT, "");
        String lon = prefs.getString(KEY_LON, "");
        String acc = prefs.getString(KEY_ACC, "10");
        String tz = prefs.getString(KEY_TZ, "");
        String locale = prefs.getString(KEY_LOCALE, "");

        String jsLat = lat.isEmpty() ? "null" : lat;
        String jsLon = lon.isEmpty() ? "null" : lon;
        String jsAcc = acc.isEmpty() ? "10" : acc;
        String jsTz = tz.replace("'", "\\'");
        String jsLocale = locale.replace("'", "\\'");

        StringBuilder js = new StringBuilder();
        js.append("(function(){");

        if (!locale.isEmpty()) {
            js.append("try{Object.defineProperty(navigator,'language',{get:()=>'"
                            + jsLocale + "'});")
                    .append("Object.defineProperty(navigator,'languages',{get:()=>['"
                            + jsLocale + "']});")
                    .append("document.documentElement.lang='" + jsLocale + "';}catch(e){};");
        }

        if (!tz.isEmpty()) {
            js.append("try{const orig=Intl.DateTimeFormat.prototype.resolvedOptions;")
                    .append("Intl.DateTimeFormat.prototype.resolvedOptions=function(){")
                    .append("const r=orig.call(this)||{};r.timeZone='" + jsTz + "';return r;};}catch(e){};");
        }

        if (!lat.isEmpty() && !lon.isEmpty()) {
            js.append("try{function makePos(){return{coords:{latitude:"
                            + jsLat + ",longitude:" + jsLon + ",accuracy:" + jsAcc + "},timestamp:Date.now()};}")
                    .append("navigator.geolocation.getCurrentPosition=function(s,e){s(makePos());};")
                    .append("navigator.geolocation.watchPosition=function(s,e){s(makePos());return 1;};")
                    .append("navigator.geolocation.clearWatch=function(id){};}catch(e){};");
        }

        js.append("})();");

        final String script = js.toString();

        runOnUiThread(() -> {
            try { webView.evaluateJavascript(script, null); }
            catch (Exception e) { webView.loadUrl("javascript:(function(){" + script + "})()"); }
        });
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.loadUrl("about:blank");
            webView.stopLoading();
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
