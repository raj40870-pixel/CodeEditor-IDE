package com.rajkumar.codereditor.browser;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.rajkumar.codereditor.databinding.LayoutTabBrowserBinding;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * In-App Chromium WebView Controller supporting full-stack localhost debugging,
 * live Google/web browsing, Mobile/Desktop UA toggle, and collapsible DevTools Console.
 */
public class ProBrowserController {

    private static final String DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36";

    private final Context context;
    private final LayoutTabBrowserBinding binding;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final StringBuilder consoleBuffer = new StringBuilder();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private String mobileUserAgent;
    private boolean desktopMode = false;
    private boolean consoleExpanded = false;
    private int consoleCount = 0;

    public ProBrowserController(Context context, LayoutTabBrowserBinding binding) {
        this.context = context;
        this.binding = binding;
    }

    @SuppressLint("SetJavaScriptEnabled")
    public void init() {
        WebView webView = binding.proWebView;
        WebSettings settings = webView.getSettings();
        this.mobileUserAgent = settings.getUserAgentString();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        try {
            CookieManager.getInstance().setAcceptCookie(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        } catch (Exception ignored) {}

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    binding.pbBrowserLoading.setVisibility(View.VISIBLE);
                    binding.pbBrowserLoading.setProgress(newProgress);
                } else {
                    binding.pbBrowserLoading.setVisibility(View.GONE);
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                if (consoleMessage != null) {
                    String level = consoleMessage.messageLevel() != null
                            ? consoleMessage.messageLevel().name()
                            : "LOG";
                    String src = consoleMessage.sourceId();
                    if (src != null && src.length() > 36) {
                        int slash = src.lastIndexOf('/');
                        if (slash >= 0 && slash + 1 < src.length()) {
                            src = src.substring(slash + 1);
                        }
                    }
                    String line = "[" + level + "] " + consoleMessage.message()
                            + (src != null && !src.isEmpty() ? " (" + src + ":" + consoleMessage.lineNumber() + ")" : "");
                    appendConsole(line);
                }
                return super.onConsoleMessage(consoleMessage);
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return false;
                String scheme = request.getUrl().getScheme();
                if (scheme == null) return false;
                String lower = scheme.toLowerCase(Locale.US);
                if (lower.equals("http") || lower.equals("https") || lower.equals("file") || lower.equals("about") || lower.equals("data")) {
                    return false;
                }
                appendConsole("[BLOCKED] External scheme ignored: " + request.getUrl());
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (url != null && !url.startsWith("data:") && !url.equals("about:home")) {
                    binding.etBrowserUrl.setText(url);
                }
                updateNavButtons();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                updateNavButtons();
                if (desktopMode && url != null && !url.startsWith("about:")) {
                    view.evaluateJavascript(
                            "(function(){var m=document.querySelector('meta[name=viewport]');if(!m){m=document.createElement('meta');m.name='viewport';document.head&&document.head.appendChild(m);}m.content='width=1280,initial-scale=0.6';})();",
                            null
                    );
                }
                if (url != null && !url.startsWith("data:")) {
                    appendConsole("[NET] 200 OK -> " + url);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame() && error != null) {
                    String desc = error.getDescription() != null ? error.getDescription().toString() : "Load error";
                    String failingUrl = request.getUrl() != null ? request.getUrl().toString() : "";
                    appendConsole("[ERR] " + desc + " @ " + failingUrl);
                    if (failingUrl.contains("localhost") || failingUrl.contains("127.0.0.1")) {
                        appendConsole("[HINT] Start your local web server in Terminal or press RUN on an HTML/Node/Python server file.");
                    }
                }
            }
        });

        binding.btnBrowserBack.setOnClickListener(v -> {
            if (webView.canGoBack()) {
                webView.goBack();
            }
        });

        binding.btnBrowserForward.setOnClickListener(v -> {
            if (webView.canGoForward()) {
                webView.goForward();
            }
        });

        binding.btnBrowserRefresh.setOnClickListener(v -> {
            String current = webView.getUrl();
            if (current == null || current.isEmpty() || current.startsWith("data:") || current.equals("about:home")) {
                String typed = binding.etBrowserUrl.getText().toString().trim();
                if (!typed.isEmpty()) {
                    loadUrl(typed);
                } else {
                    loadHomePage();
                }
            } else {
                webView.reload();
            }
        });

        binding.btnBrowserViewport.setOnClickListener(v -> toggleViewportMode());
        binding.btnBrowserExternal.setOnClickListener(v -> openInExternalBrowser());

        binding.etBrowserUrl.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || actionId == EditorInfo.IME_ACTION_SEARCH
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                hideKeyboard(v);
                loadUrl(binding.etBrowserUrl.getText().toString().trim());
                return true;
            }
            return false;
        });

        binding.btnBrowserDevtoolsToggle.setOnClickListener(v -> {
            consoleExpanded = !consoleExpanded;
            binding.svBrowserConsole.setVisibility(consoleExpanded ? View.VISIBLE : View.GONE);
        });

        binding.btnBrowserConsoleClear.setOnClickListener(v -> {
            consoleBuffer.setLength(0);
            consoleCount = 0;
            binding.tvBrowserConsoleTitle.setText("DevTools Console (0)");
            binding.tvBrowserConsoleLogs.setText("[Browser] Console cleared.");
        });

        updateNavButtons();
        loadHomePage();
    }

    public void loadUrl(String rawInput) {
        if (rawInput == null || rawInput.trim().isEmpty()) {
            loadHomePage();
            return;
        }
        String url = resolveAddress(rawInput.trim());
        binding.etBrowserUrl.setText(url);
        binding.etBrowserUrl.clearFocus();
        appendConsole("[NAV] Loading " + url);
        binding.proWebView.loadUrl(url);
    }

    public void loadLocalPreview(String url) {
        appendConsole("[PREVIEW] Opening " + url);
        loadUrl(url);
    }

    public void openInExternalBrowser() {
        try {
            String current = binding.proWebView.getUrl();
            if (current == null || current.isEmpty() || current.startsWith("data:") || current.equals("about:home")) {
                current = binding.etBrowserUrl.getText().toString().trim();
            }
            String resolved = resolveAddress(current.isEmpty() ? "http://localhost:8080" : current);
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(resolved));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            appendConsole("[ERR] Could not launch Chrome: " + e.getMessage());
        }
    }

    public boolean handleBackPressed() {
        if (binding.proWebView.canGoBack()) {
            binding.proWebView.goBack();
            return true;
        }
        return false;
    }

    private void toggleViewportMode() {
        desktopMode = !desktopMode;
        WebSettings settings = binding.proWebView.getSettings();
        if (desktopMode) {
            settings.setUserAgentString(DESKTOP_USER_AGENT);
            binding.btnBrowserViewport.setText("DSK");
            binding.btnBrowserViewport.setTextColor(Color.parseColor("#F59E0B"));
            appendConsole("[VIEWPORT] Switched to Desktop mode (1280px UA)");
        } else {
            settings.setUserAgentString(mobileUserAgent);
            binding.btnBrowserViewport.setText("MOB");
            binding.btnBrowserViewport.setTextColor(Color.parseColor("#5B9DF5"));
            appendConsole("[VIEWPORT] Switched to Mobile mode");
        }
        String cur = binding.proWebView.getUrl();
        if (cur != null && !cur.startsWith("data:") && !cur.equals("about:home")) {
            binding.proWebView.reload();
        }
    }

    private String resolveAddress(String input) {
        String lower = input.toLowerCase(Locale.US);
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || lower.startsWith("file://") || lower.startsWith("about:")) {
            return input;
        }
        if (lower.equals("home") || lower.equals("about:home")) {
            return "about:home";
        }
        if (!input.contains(" ")) {
            if (lower.startsWith("localhost") || lower.startsWith("127.0.0.1")
                    || lower.startsWith("192.168.") || lower.startsWith("10.")) {
                return "http://" + input;
            }
            if (input.contains(".") && !input.startsWith(".") && !input.endsWith(".")) {
                return "https://" + input;
            }
        }
        try {
            return "https://www.google.com/search?q=" + URLEncoder.encode(input, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return "https://www.google.com/search?q=" + input.replace(" ", "+");
        }
    }

    private void updateNavButtons() {
        boolean canBack = binding.proWebView.canGoBack();
        boolean canFwd = binding.proWebView.canGoForward();
        binding.btnBrowserBack.setColorFilter(Color.parseColor(canBack ? "#E4E4E7" : "#55555D"));
        binding.btnBrowserForward.setColorFilter(Color.parseColor(canFwd ? "#E4E4E7" : "#55555D"));
    }

    private void appendConsole(String msg) {
        mainHandler.post(() -> {
            if (consoleBuffer.length() > 14000) {
                consoleBuffer.delete(0, 7000);
            }
            consoleCount++;
            String ts = timeFmt.format(new Date());
            consoleBuffer.append("[").append(ts).append("] ").append(msg).append("\n");
            binding.tvBrowserConsoleTitle.setText("DevTools Console (" + consoleCount + ")");
            binding.tvBrowserConsoleLogs.setText(consoleBuffer.toString());
            if (consoleExpanded) {
                binding.svBrowserConsole.post(() -> binding.svBrowserConsole.fullScroll(View.FOCUS_DOWN));
            }
        });
    }

    private void hideKeyboard(View view) {
        try {
            InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        } catch (Exception ignored) {}
    }

    public void loadHomePage() {
        binding.etBrowserUrl.setText("http://localhost:8080");
        String html = "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:0;padding:24px 18px;background:#181818;color:#E4E4E7;font-family:sans-serif;}"
                + "h2{margin:0 0 6px;font-size:20px;color:#fff;}p{margin:0 0 18px;font-size:13px;color:#9CA3AF;}"
                + ".card{background:#212124;border:1px solid #2E2E35;border-radius:10px;padding:14px;margin-bottom:12px;}"
                + ".lbl{font-size:11px;text-transform:uppercase;letter-spacing:.7px;color:#3E82F7;margin-bottom:10px;font-weight:700;}"
                + "a{display:block;padding:10px 12px;margin:6px 0;background:#161619;border:1px solid #2B2B32;border-radius:7px;"
                + "color:#80D8FF;text-decoration:none;font-size:13px;font-family:monospace;}"
                + "a span{color:#9CA3AF;font-family:sans-serif;font-size:11px;display:block;margin-top:2px;}</style></head>"
                + "<body><h2>CodeEditor Chromium Browser</h2>"
                + "<p>Preview localhost full-stack apps or browse Google, GitHub, and docs right inside the IDE.</p>"
                + "<div class='card'><div class='lbl'>Local Dev Servers</div>"
                + "<a href='http://localhost:8080'>http://localhost:8080<span>Default HTML / Python Preview Server</span></a>"
                + "<a href='http://localhost:3000'>http://localhost:3000<span>Node.js / Express / React / Deno App</span></a>"
                + "<a href='http://localhost:5000'>http://localhost:5000<span>Flask / FastAPI / PHP Local Server</span></a></div>"
                + "<div class='card'><div class='lbl'>Web &amp; Developer Portals</div>"
                + "<a href='https://www.google.com'>https://www.google.com<span>Google Search</span></a>"
                + "<a href='https://github.com/settings/tokens'>https://github.com/settings/tokens<span>Generate GitHub PAT Token</span></a>"
                + "<a href='https://developer.mozilla.org'>https://developer.mozilla.org<span>MDN Web Docs</span></a></div>"
                + "</body></html>";
        binding.proWebView.loadDataWithBaseURL("about:home", html, "text/html", "UTF-8", null);
    }
}
