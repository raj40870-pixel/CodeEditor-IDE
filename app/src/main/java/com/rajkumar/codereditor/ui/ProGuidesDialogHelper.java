package com.rajkumar.codereditor.ui;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.rajkumar.codereditor.R;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Displays the Verified 43-Language 2-Column Grid with real language logos & starter filenames.
 */
public class ProGuidesDialogHelper {

    public interface OnLanguageSelectedListener {
        void onLanguageSelected(String langName, String fileName);
    }

    private static final ExecutorService ICON_EXEC = Executors.newFixedThreadPool(4);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> ICON_CACHE = new LruCache<>(64);

    // {Name, StarterFile, ColorHex, Badge, DeviconSlug, LocalDrawableResId (0 if remote)}
    private static final Object[][] LANGUAGE_ENTRIES = {
            {"C (Clang)", "main.c", "#5C9CF5", "C", "c/c-original", R.drawable.ic_logo_c},
            {"C++ (17/20)", "main.cpp", "#5C9CF5", "C++", "cplusplus/cplusplus-original", R.drawable.ic_logo_cpp},
            {"Python (3.14)", "main.py", "#F5B942", "PY", "python/python-original", R.drawable.ic_logo_python},
            {"Java (OpenJDK 21)", "Main.java", "#E06C75", "JV", "java/java-original", R.drawable.ic_logo_java},
            {"JavaScript", "main.js", "#E5C07B", "JS", "javascript/javascript-original", R.drawable.ic_logo_javascript},
            {"TypeScript", "main.ts", "#61AFEF", "TS", "typescript", R.drawable.ic_logo_ts},
            {"Bun (JS/TS)", "index.bun", "#FBF0DF", "BN", "bun", R.drawable.ic_logo_bun},
            {"HTML / CSS / JS", "index.html", "#E06C75", "</>", "html5", R.drawable.ic_logo_html5},
            {"Go (Golang)", "main.go", "#56B6C2", "GO", "go", R.drawable.ic_logo_go},
            {"Rust", "main.rs", "#D19A66", "RS", "rust", R.drawable.ic_logo_rust},
            {"Kotlin", "Main.kt", "#C678DD", "KT", "kotlin", R.drawable.ic_logo_kotlin},
            {"C# (Mono)", "Program.cs", "#98C379", "C#", "csharp", R.drawable.ic_logo_csharp},
            {"PHP", "index.php", "#7AA2F7", "PHP", "php", R.drawable.ic_logo_php},
            {"Ruby", "main.rb", "#E06C75", "RB", "ruby", R.drawable.ic_logo_ruby},
            {"Lua", "main.lua", "#61AFEF", "LUA", "lua", R.drawable.ic_logo_lua},
            {"Shell / Bash", "script.sh", "#98C379", "SH", "bash", R.drawable.ic_logo_shell},
            {"Dart", "main.dart", "#56B6C2", "DT", "dart", R.drawable.ic_logo_dart},
            {"Zig", "main.zig", "#E5C07B", "ZIG", "zig", R.drawable.ic_logo_zig},
            {"Nim", "main.nim", "#F5B942", "NIM", "nim", R.drawable.ic_logo_nim},
            {"Crystal", "app.cr", "#ABB2BF", "CR", "crystal", R.drawable.ic_logo_crystal},
            {"Perl", "main.pl", "#61AFEF", "PL", "perl", R.drawable.ic_logo_perl},
            {"SWI-Prolog", "logic.pro", "#E06C75", "PRO", "prolog", R.drawable.ic_logo_prolog},
            {"NASM Assembly", "hello.asm", "#D19A66", "ASM", "", R.drawable.ic_logo_asm},
            {"Tcl", "script.tcl", "#56B6C2", "TCL", "", R.drawable.ic_logo_shell},
            {"Elixir", "app.ex", "#C678DD", "EX", "elixir", R.drawable.ic_logo_elixir},
            {"Erlang", "main.erl", "#E06C75", "ERL", "erlang", R.drawable.ic_logo_erlang},
            {"Apache Groovy", "Main.groovy", "#61AFEF", "GVY", "groovy", R.drawable.ic_logo_groovy},
            {"Racket", "main.rkt", "#E06C75", "RKT", "", R.drawable.ic_logo_prolog},
            {"Fortran", "main.f90", "#C678DD", "F90", "fortran", R.drawable.ic_logo_fortran},
            {"GNU AWK", "script.awk", "#98C379", "AWK", "", R.drawable.ic_logo_shell},
            {"Swift", "main.swift", "#F07178", "SW", "swift", R.drawable.ic_logo_swift},
            {"D (LDC)", "main.d", "#E06C75", "D", "", R.drawable.ic_logo_c},
            {"Scala", "Main.scala", "#E06C75", "SC", "scala", R.drawable.ic_logo_scala},
            {"Gleam", "main.gleam", "#FDA4AF", "GL", "", R.drawable.ic_logo_groovy},
            {"Vala", "main.vala", "#C4B5FD", "VA", "vala", R.drawable.ic_logo_kotlin},
            {"COBOL", "main.cob", "#61AFEF", "COB", "", R.drawable.ic_logo_asm},
            {"Scheme (Guile)", "main.scm", "#98C379", "SCM", "", R.drawable.ic_logo_prolog},
            {"Common Lisp", "main.lisp", "#D19A66", "LSP", "", R.drawable.ic_logo_prolog},
            {"Forth (Gforth)", "main.fs", "#7DD3FC", "FS", "", R.drawable.ic_logo_asm},
            {"PowerShell", "script.ps1", "#569CD6", "PS1", "powershell", R.drawable.ic_logo_powershell},
            {"Zsh", "script.zsh", "#6EE7B7", "ZSH", "bash/bash-original", R.drawable.ic_logo_shell},
            {"Fish", "script.fish", "#98C379", "FSH", "bash/bash-original", R.drawable.ic_logo_shell},
            {"GNU Octave", "main.m", "#E5C07B", "OCT", "", R.drawable.ic_logo_octave},
            {"React (JSX)", "App.jsx", "#61DAFB", "JSX", "react", R.drawable.ic_logo_react},
            {"Full-Stack (React + Express)", "package.json", "#38BDF8", "FS", "react", R.drawable.ic_logo_react}
    };

    public static void showLanguageAndSqlGuide(Context context) {
        showLanguageAndSqlGuide(context, null);
    }

    public static void showLanguageAndSqlGuide(Context context, OnLanguageSelectedListener listener) {
        Dialog d = new Dialog(context);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#21252B"));
        bg.setCornerRadius(dp(context, 12));
        bg.setStroke(dp(context, 1), Color.parseColor("#2A2E39"));
        root.setBackground(bg);

        LinearLayout head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText("Verified Languages (" + LANGUAGE_ENTRIES.length + ")");
        title.setTextColor(Color.parseColor("#E6EDF3"));
        title.setTextSize(14.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView close = new TextView(context);
        close.setText("✕");
        close.setTextColor(Color.parseColor("#ABB2BF"));
        close.setTextSize(15f);
        close.setPadding(dp(context, 8), dp(context, 4), dp(context, 4), dp(context, 4));
        close.setOnClickListener(v -> d.dismiss());
        head.addView(close);
        root.addView(head);

        EditText search = new EditText(context);
        search.setHint("Search languages (Python, C++, Rust, Go...)");
        search.setHintTextColor(Color.parseColor("#6E7681"));
        search.setTextColor(Color.parseColor("#E6EDF3"));
        search.setTextSize(12f);
        search.setSingleLine(true);
        search.setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8));
        GradientDrawable sBg = new GradientDrawable();
        sBg.setColor(Color.parseColor("#16181E"));
        sBg.setCornerRadius(dp(context, 8));
        sBg.setStroke(dp(context, 1), Color.parseColor("#3B82F6"));
        search.setBackground(sBg);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(context, 10);
        root.addView(search, sLp);

        ScrollView sv = new ScrollView(context);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 380));
        svLp.topMargin = dp(context, 10);
        sv.setLayoutParams(svLp);

        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(2);
        sv.addView(grid);
        root.addView(sv);

        Runnable[] renderGrid = new Runnable[1];
        renderGrid[0] = () -> {
            String q = search.getText().toString().trim().toLowerCase();
            grid.removeAllViews();
            for (Object[] entry : LANGUAGE_ENTRIES) {
                String name = (String) entry[0];
                String file = (String) entry[1];
                String color = (String) entry[2];
                String badge = (String) entry[3];
                String slug = (String) entry[4];
                int localRes = (Integer) entry[5];
                if (!q.isEmpty() && !name.toLowerCase().contains(q) && !file.toLowerCase().contains(q)) continue;

                LinearLayout card = new LinearLayout(context);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8));
                GradientDrawable cBg = new GradientDrawable();
                cBg.setColor(Color.parseColor("#181A20"));
                cBg.setCornerRadius(dp(context, 8));
                cBg.setStroke(dp(context, 1), Color.parseColor("#2A2E39"));
                card.setBackground(cBg);

                GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
                glp.width = 0;
                glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                glp.setMargins(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 4));
                card.setLayoutParams(glp);

                FrameLayout iconWrap = new FrameLayout(context);
                LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(dp(context, 28), dp(context, 28));
                wrapLp.rightMargin = dp(context, 8);

                TextView fallback = new TextView(context);
                fallback.setText(badge);
                fallback.setTextColor(Color.parseColor("#16181E"));
                fallback.setTextSize(9.5f);
                fallback.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                fallback.setGravity(Gravity.CENTER);
                GradientDrawable icBg = new GradientDrawable();
                icBg.setColor(Color.parseColor(color));
                icBg.setCornerRadius(dp(context, 6));
                fallback.setBackground(icBg);
                iconWrap.addView(fallback, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                ImageView img = new ImageView(context);
                img.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconWrap.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                if (localRes != 0) {
                    img.setImageResource(localRes);
                    fallback.setVisibility(View.GONE);
                } else if (!slug.isEmpty()) {
                    img.setVisibility(View.GONE);
                    loadDeviconAsync(slug, img, fallback);
                } else {
                    img.setVisibility(View.GONE);
                }

                card.addView(iconWrap, wrapLp);

                LinearLayout meta = new LinearLayout(context);
                meta.setOrientation(LinearLayout.VERTICAL);
                TextView tvName = new TextView(context);
                tvName.setText(name);
                tvName.setTextColor(Color.parseColor("#E6EDF3"));
                tvName.setTextSize(11.5f);
                tvName.setTypeface(Typeface.DEFAULT_BOLD);
                tvName.setSingleLine(true);

                TextView tvFile = new TextView(context);
                tvFile.setText(file);
                tvFile.setTextColor(Color.parseColor("#6E7681"));
                tvFile.setTextSize(10f);
                tvFile.setTypeface(Typeface.MONOSPACE);
                tvFile.setSingleLine(true);

                meta.addView(tvName);
                meta.addView(tvFile);
                card.addView(meta);

                card.setOnClickListener(v -> {
                    ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("filename", file));
                    d.dismiss();
                    if (listener != null) {
                        listener.onLanguageSelected(name, file);
                    } else {
                        Toast.makeText(context, "Copied filename: " + file, Toast.LENGTH_SHORT).show();
                    }
                });
                grid.addView(card);
            }
        };

        renderGrid[0].run();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { renderGrid[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private static void loadDeviconAsync(String slug, ImageView img, View fallback) {
        Bitmap cached = ICON_CACHE.get(slug);
        if (cached != null) {
            img.setImageBitmap(cached);
            img.setVisibility(View.VISIBLE);
            fallback.setVisibility(View.GONE);
            return;
        }
        ICON_EXEC.execute(() -> {
            try {
                URL url = new URL("https://api.iconify.design/devicon/" + slug + ".png?width=64&height=64");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(2500);
                conn.setReadTimeout(2500);
                try (InputStream is = conn.getInputStream()) {
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    if (bmp != null) {
                        ICON_CACHE.put(slug, bmp);
                        MAIN_HANDLER.post(() -> {
                            img.setImageBitmap(bmp);
                            img.setVisibility(View.VISIBLE);
                            fallback.setVisibility(View.GONE);
                        });
                    }
                }
            } catch (Exception ignored) {}
        });
    }

    private static int dp(Context ctx, int val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
