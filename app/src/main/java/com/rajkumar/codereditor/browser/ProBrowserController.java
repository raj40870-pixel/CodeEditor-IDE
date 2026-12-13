package com.rajkumar.codereditor.browser;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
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
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.rajkumar.codereditor.databinding.LayoutTabBrowserBinding;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * In-App Chromium Multi-Tab Browser Controller supporting full-stack localhost debugging,
 * live Google/web browsing, Mobile/Desktop UA toggle, and Chrome-style Developer Console (JS + Source).
 */
public class ProBrowserController {

    private static final String DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36";

    private static class BrowserTab {
        final WebView webView;
        String title = "New Tab";
        String url = "about:home";

        BrowserTab(WebView webView) {
            this.webView = webView;
        }
    }

    private final Context context;
    private final LayoutTabBrowserBinding binding;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final StringBuilder consoleBuffer = new StringBuilder();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss", Locale.US);
    private final List<BrowserTab> tabs = new ArrayList<>();

    private int activeTabIndex = 0;
    private String mobileUserAgent;
    private boolean desktopMode = false;
    private boolean consoleExpanded = false;
    private boolean sourceMode = false;
    private int consoleCount = 0;

    public ProBrowserController(Context context, LayoutTabBrowserBinding binding) {
        this.context = context;
        this.binding = binding;
    }

    public void init() {
        binding.btnBrowserBack.setOnClickListener(v -> {
            WebView wv = getActiveWebView();
            if (wv != null && wv.canGoBack()) {
                wv.goBack();
            }
        });

        binding.btnBrowserForward.setOnClickListener(v -> {
            WebView wv = getActiveWebView();
            if (wv != null && wv.canGoForward()) {
                wv.goForward();
            }
        });

        binding.btnBrowserRefresh.setOnClickListener(v -> {
            WebView wv = getActiveWebView();
            if (wv == null) return;
            String current = wv.getUrl();
            if (current == null || current.isEmpty() || current.startsWith("data:") || current.equals("about:home")) {
                loadHomePage();
            } else {
                wv.reload();
            }
        });

        binding.btnBrowserUrlClear.setOnClickListener(v -> {
            binding.etBrowserUrl.setText("");
            binding.etBrowserUrl.requestFocus();
            showKeyboard(binding.etBrowserUrl);
        });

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

        binding.btnBrowserTabs.setOnClickListener(v -> showTabSwitcherDialog());
        binding.btnBrowserViewport.setOnClickListener(v -> toggleViewportMode());
        binding.btnBrowserDevtoolsTop.setOnClickListener(v -> setDevToolsExpanded(!consoleExpanded));
        binding.btnBrowserMore.setOnClickListener(this::showOverflowMenu);

        binding.btnBrowserDevtoolsToggle.setOnClickListener(v -> setDevToolsExpanded(!consoleExpanded));
        binding.btnBrowserConsoleClose.setOnClickListener(v -> setDevToolsExpanded(false));

        binding.btnDevtoolsTabConsole.setOnClickListener(v -> switchDevToolsMode(false));
        binding.btnDevtoolsTabSource.setOnClickListener(v -> switchDevToolsMode(true));

        binding.btnBrowserConsoleClear.setOnClickListener(v -> {
            consoleBuffer.setLength(0);
            consoleCount = 0;
            binding.tvBrowserConsoleTitle.setText("Developer Console (0)");
            if (!sourceMode) {
                binding.tvBrowserConsoleLogs.setText("[Console] Cleared.");
            }
        });

        binding.btnBrowserJsRun.setOnClickListener(v -> executeJsCommand());
        binding.etBrowserJsCmd.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                executeJsCommand();
                return true;
            }
            return false;
        });

        openNewTab(true);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private WebView createConfiguredWebView(BrowserTab tab) {
        WebView webView = new WebView(context);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        webView.setBackgroundColor(Color.WHITE);

        WebSettings settings = webView.getSettings();
        if (mobileUserAgent == null) {
            mobileUserAgent = settings.getUserAgentString();
        }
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
        if (desktopMode) {
            settings.setUserAgentString(DESKTOP_USER_AGENT);
        }

        try {
            CookieManager.getInstance().setAcceptCookie(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        } catch (Exception ignored) {}

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (view != getActiveWebView()) return;
                if (newProgress < 100) {
                    binding.pbBrowserLoading.setVisibility(View.VISIBLE);
                    binding.pbBrowserLoading.setProgress(newProgress);
                } else {
                    binding.pbBrowserLoading.setVisibility(View.GONE);
                }
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.trim().isEmpty()) {
                    tab.title = title.trim();
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                if (consoleMessage != null) {
                    String level = consoleMessage.messageLevel() != null
                            ? consoleMessage.messageLevel().name()
                            : "LOG";
                    String src = consoleMessage.sourceId();
                    if (src != null && src.length() > 32) {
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
                if (lower.equals("http") || lower.equals("https") || lower.equals("file")
                        || lower.equals("about") || lower.equals("data")) {
                    return false;
                }
                appendConsole("[BLOCKED] External scheme ignored: " + request.getUrl());
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (url != null && (url.equals("about:home") || url.startsWith("data:"))) {
                    view.setBackgroundColor(Color.parseColor("#0D1117"));
                } else {
                    view.setBackgroundColor(Color.WHITE);
                }
                if (url != null) {
                    tab.url = url;
                    if (view == getActiveWebView() && !url.startsWith("data:") && !url.equals("about:home")) {
                        binding.etBrowserUrl.setText(url);
                    }
                }
                updateNavButtons();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url != null) {
                    tab.url = url;
                }
                if (view == getActiveWebView()) {
                    updateNavButtons();
                }
                if (desktopMode && url != null && !url.startsWith("about:")) {
                    view.evaluateJavascript(
                            "(function(){var m=document.querySelector('meta[name=viewport]');if(!m){m=document.createElement('meta');m.name='viewport';document.head&&document.head.appendChild(m);}m.content='width=1280,initial-scale=0.6';})();",
                            null
                    );
                }
                if (url != null && !url.startsWith("data:") && !url.equals("about:home")) {
                    appendConsole("[NET] 200 OK -> " + url);
                }
                if (consoleExpanded && sourceMode && view == getActiveWebView()) {
                    refreshPageSource();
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
                        appendConsole("[HINT] Start your local web server in Terminal or tap RUN on an HTML/Node/Python file.");
                    }
                }
            }
        });

        return webView;
    }

    private WebView getActiveWebView() {
        if (tabs.isEmpty() || activeTabIndex < 0 || activeTabIndex >= tabs.size()) {
            return null;
        }
        return tabs.get(activeTabIndex).webView;
    }

    private void openNewTab(boolean loadHome) {
        BrowserTab newTab = new BrowserTab(null);
        WebView wv = createConfiguredWebView(newTab);
        BrowserTab finalTab = new BrowserTab(wv);
        // Rebind title/url tracking on finalTab via tag
        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (view != getActiveWebView()) return;
                if (newProgress < 100) {
                    binding.pbBrowserLoading.setVisibility(View.VISIBLE);
                    binding.pbBrowserLoading.setProgress(newProgress);
                } else {
                    binding.pbBrowserLoading.setVisibility(View.GONE);
                }
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.trim().isEmpty()) {
                    finalTab.title = title.trim();
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                if (consoleMessage != null) {
                    String level = consoleMessage.messageLevel() != null
                            ? consoleMessage.messageLevel().name()
                            : "LOG";
                    String src = consoleMessage.sourceId();
                    if (src != null && src.length() > 32) {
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

        tabs.add(finalTab);
        binding.flBrowserWebviews.addView(wv);
        switchToTab(tabs.size() - 1);
        if (loadHome) {
            loadHomePage();
        }
    }

    private void switchToTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        activeTabIndex = index;
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).webView.setVisibility(i == activeTabIndex ? View.VISIBLE : View.GONE);
        }
        BrowserTab active = tabs.get(activeTabIndex);
        String displayUrl = active.url;
        if (displayUrl == null || displayUrl.isEmpty() || displayUrl.equals("about:home") || displayUrl.startsWith("data:")) {
            displayUrl = "http://localhost:8080";
        }
        binding.etBrowserUrl.setText(displayUrl);
        binding.btnBrowserTabs.setText(String.valueOf(tabs.size()));
        updateNavButtons();
        if (consoleExpanded && sourceMode) {
            refreshPageSource();
        }
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        BrowserTab removed = tabs.remove(index);
        binding.flBrowserWebviews.removeView(removed.webView);
        try {
            removed.webView.destroy();
        } catch (Exception ignored) {}

        if (tabs.isEmpty()) {
            openNewTab(true);
            return;
        }
        int nextIndex = Math.min(index, tabs.size() - 1);
        switchToTab(nextIndex);
    }

    private void showTabSwitcherDialog() {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#161B22"));
        container.setPadding(dp(16), dp(14), dp(16), dp(10));

        TextView header = new TextView(context);
        header.setText("Browser Tabs (" + tabs.size() + ")");
        header.setTextColor(Color.WHITE);
        header.setTextSize(16f);
        header.setTypeface(null, Typeface.BOLD);
        header.setPadding(0, 0, 0, dp(10));
        container.addView(header);

        ScrollView scroll = new ScrollView(context);
        LinearLayout listLayout = new LinearLayout(context);
        listLayout.setOrientation(LinearLayout.VERTICAL);

        final AlertDialog[] dialogHolder = new AlertDialog[1];

        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            BrowserTab t = tabs.get(i);
            boolean isActive = (i == activeTabIndex);

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            row.setLayoutParams(lp);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor(isActive ? "#1F2937" : "#0D1117"));
            bg.setStroke(dp(1), Color.parseColor(isActive ? "#3B82F6" : "#2A2F38"));
            bg.setCornerRadius(dp(10));
            row.setBackground(bg);

            LinearLayout info = new LinearLayout(context);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvTitle = new TextView(context);
            String label = (t.title != null && !t.title.isEmpty()) ? t.title : "Start Page";
            if (t.url.equals("about:home")) label = "Developer Start Page";
            tvTitle.setText((isActive ? "● " : "") + label);
            tvTitle.setTextColor(Color.parseColor(isActive ? "#58A6FF" : "#E4E4E7"));
            tvTitle.setTextSize(13.5f);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setSingleLine(true);

            TextView tvSub = new TextView(context);
            tvSub.setText(t.url.equals("about:home") ? "http://localhost:8080" : t.url);
            tvSub.setTextColor(Color.parseColor("#8B949E"));
            tvSub.setTextSize(11f);
            tvSub.setSingleLine(true);

            info.addView(tvTitle);
            info.addView(tvSub);
            row.addView(info);

            TextView btnClose = new TextView(context);
            btnClose.setText("✕");
            btnClose.setTextColor(Color.parseColor("#A1A1AA"));
            btnClose.setTextSize(14f);
            btnClose.setPadding(dp(10), dp(4), dp(6), dp(4));
            btnClose.setOnClickListener(v -> {
                if (dialogHolder[0] != null) dialogHolder[0].dismiss();
                closeTab(idx);
            });
            row.addView(btnClose);

            row.setOnClickListener(v -> {
                switchToTab(idx);
                if (dialogHolder[0] != null) dialogHolder[0].dismiss();
            });

            listLayout.addView(row);
        }

        scroll.addView(listLayout);
        container.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(container)
                .setPositiveButton("+ New Tab", (d, w) -> openNewTab(true))
                .setNeutralButton("Close Others", (d, w) -> {
                    BrowserTab keep = tabs.get(activeTabIndex);
                    for (int i = tabs.size() - 1; i >= 0; i--) {
                        if (i != activeTabIndex) {
                            BrowserTab rm = tabs.remove(i);
                            binding.flBrowserWebviews.removeView(rm.webView);
                            try { rm.webView.destroy(); } catch (Exception ignored) {}
                        }
                    }
                    activeTabIndex = tabs.indexOf(keep);
                    if (activeTabIndex < 0) activeTabIndex = 0;
                    switchToTab(activeTabIndex);
                })
                .setNegativeButton("Done", null)
                .create();
        dialogHolder[0] = dialog;
        dialog.show();
    }

    private void showOverflowMenu(View anchor) {
        PopupMenu menu = new PopupMenu(context, anchor);
        menu.getMenu().add(0, 1, 1, "➕ New Tab");
        menu.getMenu().add(0, 2, 2, "🏠 Start Page");
        menu.getMenu().add(0, 3, 3, "🌐 Open in Chrome");
        menu.getMenu().add(0, 4, 4, "🧹 Clear Browser Cache");
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    openNewTab(true);
                    return true;
                case 2:
                    loadHomePage();
                    return true;
                case 3:
                    openInExternalBrowser();
                    return true;
                case 4:
                    WebView wv = getActiveWebView();
                    if (wv != null) {
                        wv.clearCache(true);
                        appendConsole("[CACHE] Browser cache cleared.");
                        Toast.makeText(context, "Browser cache cleared", Toast.LENGTH_SHORT).show();
                    }
                    return true;
            }
            return false;
        });
        menu.show();
    }

    public void loadUrl(String rawInput) {
        WebView wv = getActiveWebView();
        if (wv == null) return;
        if (rawInput == null || rawInput.trim().isEmpty()) {
            loadHomePage();
            return;
        }
        String url = resolveAddress(rawInput.trim());
        binding.etBrowserUrl.setText(url);
        binding.etBrowserUrl.clearFocus();
        tabs.get(activeTabIndex).url = url;
        appendConsole("[NAV] Loading " + url);
        wv.loadUrl(url);
    }

    public void loadLocalPreview(String url) {
        appendConsole("[PREVIEW] Opening " + url);
        loadUrl(url);
    }

    public void openInExternalBrowser() {
        try {
            WebView wv = getActiveWebView();
            String current = wv != null ? wv.getUrl() : null;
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
        WebView wv = getActiveWebView();
        if (wv != null && wv.canGoBack()) {
            wv.goBack();
            return true;
        }
        return false;
    }

    private void toggleViewportMode() {
        desktopMode = !desktopMode;
        for (BrowserTab tab : tabs) {
            WebSettings settings = tab.webView.getSettings();
            settings.setUserAgentString(desktopMode ? DESKTOP_USER_AGENT : mobileUserAgent);
        }
        if (desktopMode) {
            binding.btnBrowserViewport.setText("DSK");
            binding.btnBrowserViewport.setTextColor(Color.parseColor("#F59E0B"));
            appendConsole("[VIEWPORT] Switched to Desktop mode (1280px UA)");
        } else {
            binding.btnBrowserViewport.setText("MOB");
            binding.btnBrowserViewport.setTextColor(Color.parseColor("#D4D4D8"));
            appendConsole("[VIEWPORT] Switched to Mobile mode");
        }
        WebView wv = getActiveWebView();
        if (wv != null) {
            String cur = wv.getUrl();
            if (cur != null && !cur.startsWith("data:") && !cur.equals("about:home")) {
                wv.reload();
            }
        }
    }

    private void setDevToolsExpanded(boolean expanded) {
        consoleExpanded = expanded;
        binding.llBrowserDevtoolsBody.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (expanded && sourceMode) {
            refreshPageSource();
        }
    }

    private void switchDevToolsMode(boolean showSource) {
        sourceMode = showSource;
        binding.btnDevtoolsTabConsole.setTextColor(Color.parseColor(showSource ? "#8B949E" : "#58A6FF"));
        binding.btnDevtoolsTabConsole.setTypeface(null, showSource ? Typeface.NORMAL : Typeface.BOLD);
        binding.btnDevtoolsTabSource.setTextColor(Color.parseColor(showSource ? "#58A6FF" : "#8B949E"));
        binding.btnDevtoolsTabSource.setTypeface(null, showSource ? Typeface.BOLD : Typeface.NORMAL);
        binding.llBrowserJsInput.setVisibility(showSource ? View.GONE : View.VISIBLE);

        if (!consoleExpanded) {
            setDevToolsExpanded(true);
            return;
        }
        if (showSource) {
            refreshPageSource();
        } else {
            binding.tvBrowserConsoleLogs.setText(consoleBuffer.length() > 0
                    ? consoleBuffer.toString()
                    : "[Console] Ready. Run JS below or inspect page Source.");
        }
    }

    private void refreshPageSource() {
        WebView wv = getActiveWebView();
        if (wv == null) return;
        binding.tvBrowserConsoleLogs.setText("Loading live DOM source...");
        wv.evaluateJavascript("(function(){return document.documentElement?document.documentElement.outerHTML:'';})();", value -> {
            if (!sourceMode) return;
            String unescaped = unescapeJsString(value);
            if (unescaped.length() > 18000) {
                unescaped = unescaped.substring(0, 18000) + "\n\n... [truncated for preview]";
            }
            binding.tvBrowserConsoleLogs.setText(unescaped.isEmpty() ? "<!-- Empty document -->" : unescaped);
        });
    }

    private void executeJsCommand() {
        String cmd = binding.etBrowserJsCmd.getText().toString().trim();
        if (cmd.isEmpty()) return;
        WebView wv = getActiveWebView();
        if (wv == null) return;

        binding.etBrowserJsCmd.setText("");
        appendConsole("> " + cmd);
        wv.evaluateJavascript(cmd, result -> {
            String out = unescapeJsString(result);
            appendConsole("< " + (out.isEmpty() ? "undefined" : out));
        });
    }

    private String unescapeJsString(String raw) {
        if (raw == null || raw.equals("null")) return "";
        if (raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            raw = raw.substring(1, raw.length() - 1);
        }
        return raw.replace("\\u003C", "<")
                .replace("\\u003E", ">")
                .replace("\\n", "\n")
                .replace("\\t", "\t")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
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
        WebView wv = getActiveWebView();
        boolean canBack = wv != null && wv.canGoBack();
        boolean canFwd = wv != null && wv.canGoForward();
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
            binding.tvBrowserConsoleTitle.setText("Developer Console (" + consoleCount + ")");
            if (!sourceMode) {
                binding.tvBrowserConsoleLogs.setText(consoleBuffer.toString());
                if (consoleExpanded) {
                    binding.svBrowserConsole.post(() -> binding.svBrowserConsole.fullScroll(View.FOCUS_DOWN));
                }
            }
        });
    }

    private void showKeyboard(View view) {
        try {
            InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
            }
        } catch (Exception ignored) {}
    }

    private void hideKeyboard(View view) {
        try {
            InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        } catch (Exception ignored) {}
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public void loadHomePage() {
        WebView wv = getActiveWebView();
        if (wv == null) return;
        tabs.get(activeTabIndex).url = "about:home";
        tabs.get(activeTabIndex).title = "Developer Start Page";
        binding.etBrowserUrl.setText("http://localhost:8080");

        String html = "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>*{box-sizing:border-box;}body{margin:0;padding:18px 14px 36px;background:#0D1117;color:#E6EDF3;"
                + "font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;}"
                + ".search-box{display:flex;align-items:center;background:#161B22;border:1px solid #30363D;border-radius:12px;"
                + "padding:5px 6px 5px 12px;margin-bottom:20px;}"
                + ".search-box svg{flex-shrink:0;opacity:.6;}"
                + ".search-box input{flex:1;background:transparent;border:none;outline:none;color:#fff;font-size:13px;padding:8px 10px;}"
                + ".search-box input::placeholder{color:#8B949E;}"
                + ".go-btn{background:#2563EB;color:#fff;border:none;border-radius:8px;padding:8px 14px;font-size:12.5px;font-weight:700;}"
                + ".sec-title{display:flex;align-items:center;gap:6px;font-size:14.5px;font-weight:700;color:#fff;margin:0 0 10px;}"
                + ".card{background:#161B22;border:1px solid #2A2F38;border-radius:14px;padding:12px;margin-bottom:20px;}"
                + ".grid{display:grid;grid-template-columns:1fr 1fr;gap:10px;}"
                + ".srv{display:block;text-decoration:none;background:#0D1117;border:1px solid #2A2F38;border-radius:10px;padding:12px;}"
                + ".srv-top{display:flex;align-items:center;justify-content:space-between;margin-bottom:4px;}"
                + ".port{font-size:15px;font-weight:700;color:#fff;font-family:monospace;}"
                + ".ready{font-size:11px;color:#4ADE80;font-weight:600;}"
                + ".sub{font-size:11px;color:#8B949E;display:block;}"
                + ".portals{display:grid;grid-template-columns:1fr 1fr;gap:10px;}"
                + ".portal{display:flex;align-items:center;gap:10px;text-decoration:none;background:#161B22;border:1px solid #2A2F38;"
                + "border-radius:12px;padding:13px 12px;color:#E6EDF3;font-size:13px;font-weight:600;}"
                + ".g-badge{width:24px;height:24px;border-radius:50%;background:#26282E;display:flex;align-items:center;"
                + "justify-content:center;font-weight:800;font-size:14px;color:#60A5FA;}"
                + ".yt-badge{width:24px;height:18px;border-radius:5px;background:#DC2626;display:flex;align-items:center;"
                + "justify-content:center;font-size:10px;color:#fff;}"
                + "</style></head><body>"
                + "<form class='search-box' onsubmit='return goNav()'>"
                + "<svg width='16' height='16' viewBox='0 0 24 24' fill='none' stroke='#E6EDF3' stroke-width='2'>"
                + "<circle cx='11' cy='11' r='7'/><line x1='21' y1='21' x2='16.65' y2='16.65'/></svg>"
                + "<input id='q' type='text' placeholder='Search Google or enter http://localhost:port...' autocomplete='off'/>"
                + "<button class='go-btn' type='submit'>Go</button></form>"
                + "<div class='sec-title'>⚡ Live Dev Servers</div>"
                + "<div class='card'><div class='grid'>"
                + "<a class='srv' href='http://localhost:8080'><div class='srv-top'><span class='port'>:8080</span>"
                + "<span class='ready'>● Ready</span></div><span class='sub'>HTML / Python Preview</span></a>"
                + "<a class='srv' href='http://localhost:3000'><div class='srv-top'><span class='port'>:3000</span>"
                + "</div><span class='sub'>Node.js / React / Express</span></a>"
                + "<a class='srv' href='http://localhost:5000'><div class='srv-top'><span class='port'>:5000</span>"
                + "</div><span class='sub'>Flask / FastAPI / PHP</span></a>"
                + "<a class='srv' href='http://localhost:5173'><div class='srv-top'><span class='port'>:5173</span>"
                + "</div><span class='sub'>Vite / Modern Web</span></a>"
                + "</div></div>"
                + "<div class='sec-title'>Quick Portals</div>"
                + "<div class='portals'>"
                + "<a class='portal' href='https://www.google.com'><span class='g-badge'>G</span><span>Google Search</span></a>"
                + "<a class='portal' href='https://www.youtube.com'><span class='yt-badge'>▶</span><span>YouTube</span></a>"
                + "</div>"
                + "<script>function goNav(){var v=document.getElementById('q').value.trim();if(!v)return false;"
                + "if(v.indexOf('http://')===0||v.indexOf('https://')===0){location.href=v;}"
                + "else if(v.indexOf('localhost')===0||v.indexOf('127.0.0.1')===0){location.href='http://'+v;}"
                + "else if(v.indexOf(' ')===-1&&v.indexOf('.')>0){location.href='https://'+v;}"
                + "else{location.href='https://www.google.com/search?q='+encodeURIComponent(v);}return false;}</script>"
                + "</body></html>";

        wv.setBackgroundColor(Color.parseColor("#0D1117"));
        wv.loadDataWithBaseURL("about:home", html, "text/html", "UTF-8", null);
    }
}
