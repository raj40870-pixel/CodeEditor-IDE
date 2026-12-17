package com.rajkumar.codereditor.ui;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Displays the Supported Languages & Sample File Naming Reference
 * in the 3-dot Overflow Menu.
 */
public class ProGuidesDialogHelper {

    private static final String[][] LANGUAGE_ENTRIES = {
            {"C", "main.c", "Systems programming compiled with Clang (clang -Wall -O2)."},
            {"C++", "main.cpp", "Modern C++17/20 compiled with Clang++ and interactive I/O."},
            {"Python", "main.py", "Python 3.14 scripting, automation, and data tasks."},
            {"Java", "Main.java", "OpenJDK 21; class name should match file name (Main)."},
            {"JavaScript (Node.js)", "main.js", "Node.js scripts and local JavaScript utilities."},
            {"TypeScript (Deno)", "main.ts", "TypeScript / TSX (.ts, .tsx, .mts) executed via Deno."},
            {"Bun (JS/TS)", "index.bun", "Fast JS/TS runtime (.bun files or Terminal: bun run index.ts)."},
            {"HTML / CSS / JS", "index.html", "Runs local HTTP server for In-App Browser and External Chrome."},
            {"Go (Golang)", "main.go", "Compiled Go programs and backend HTTP services."},
            {"Rust", "main.rs", "Safe systems programming compiled via rustc / cargo."},
            {"Kotlin", "Main.kt", "JVM Kotlin programs compiled with kotlinc."},
            {"C# (Mono)", "Program.cs", "C# compiled and executed via Mono (mcs / mono)."},
            {"PHP", "index.php", "PHP 8+ server scripts and web APIs."},
            {"Ruby", "main.rb", "Ruby 3+ scripting and automation."},
            {"Lua", "main.lua", "Lightweight fast Lua 5.4 scripting."},
            {"Shell / Bash", "script.sh", "Linux shell scripting (.sh, .bash)."},
            {"Dart", "main.dart", "Google Dart SDK programs via dart run."},
            {"Zig", "main.zig", "Modern systems language via zig run."},
            {"Nim", "main.nim", "Compiled Python-like systems language via nim c -r."},
            {"Crystal", "app.cr", "Ruby-inspired compiled language via crystal run."},
            {"Perl", "main.pl", "Perl 5 text processing and system scripting."},
            {"SWI-Prolog", "logic.pro", "Logic programming (.pro, .plg) executed via swipl."},
            {"NASM Assembly", "hello.asm", "x86_64 ELF64 assembly (.asm, .nasm) assembled via nasm."},
            {"Tcl", "script.tcl", "Tcl 9.1 scripting executed with tclsh."},
            {"Elixir", "app.ex", "Concurrent functional programming (.ex, .exs) via elixir."},
            {"Erlang", "main.erl", "Erlang/OTP actor programs compiled with erlc."},
            {"Apache Groovy", "Main.groovy", "Dynamic JVM scripting (.groovy, .gvy) via groovy."},
            {"Racket", "main.rkt", "Lisp/Scheme programming (.rkt, .scm) via racket."},
            {"Fortran", "main.f90", "Scientific computing (.f90, .f95, .f03) via lfortran."},
            {"GNU AWK", "script.awk", "Pattern scanning & text processing (.awk, .gawk) via gawk."},
            {"Swift", "main.swift", "Modern compiled systems & app language (.swift) via swiftc."},
            {"D (LDC)", "main.d", "Fast native systems language (.d) compiled with ldc2."},
            {"Scala", "Main.scala", "JVM functional & OOP language (.scala, .sc) via scala."},
            {"Gleam", "main.gleam", "Type-safe functional language (.gleam) via gleam run."},
            {"Vala", "main.vala", "Object-oriented GObject language (.vala) compiled via valac."},
            {"COBOL (GnuCOBOL)", "main.cob", "Classic business language (.cob, .cbl) compiled via cobc."},
            {"Scheme (Guile)", "main.guile", "GNU Guile Scheme interpreter (.guile, .ss)."},
            {"Common Lisp (SBCL)", "main.lisp", "Steel Bank Common Lisp (.lisp, .lsp, .cl) via sbcl."},
            {"Forth (Gforth)", "main.fs", "Stack-based Forth language (.fs, .fth, .4th) via gforth."},
            {"PowerShell", "script.ps1", "Cross-platform PowerShell scripting (.ps1) via pwsh."},
            {"Zsh", "script.zsh", "Z Shell scripting (.zsh) via zsh."},
            {"Fish", "script.fish", "Friendly Interactive Shell scripting (.fish) via fish."},
            {"GNU Octave", "main.m", "Scientific computing & MATLAB-compatible scripts (.m, .oct) via octave-cli."}
    };

    public static void showLanguageAndSqlGuide(Context context) {
        ScrollView sv = new ScrollView(context);
        sv.setBackgroundColor(Color.parseColor("#18181B"));

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 30, 36, 30);
        sv.addView(root);

        TextView title = new TextView(context);
        title.setText("Supported Languages & File Names");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Create a file using the sample file name shown below, write code, and tap RUN.");
        subtitle.setTextColor(Color.parseColor("#A1A1AA"));
        subtitle.setTextSize(12f);
        subtitle.setPadding(0, 8, 0, 14);
        root.addView(subtitle);

        for (String[] entry : LANGUAGE_ENTRIES) {
            LinearLayout card = createCard(context, "#212126", "#2E2E36");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = 10;
            card.setLayoutParams(lp);

            LinearLayout topRow = new LinearLayout(context);
            topRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView tvLang = new TextView(context);
            tvLang.setText(entry[0]);
            tvLang.setTextColor(Color.WHITE);
            tvLang.setTextSize(13f);
            tvLang.setTypeface(Typeface.DEFAULT_BOLD);
            tvLang.setTextIsSelectable(true);
            tvLang.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            topRow.addView(tvLang);

            TextView tvFile = new TextView(context);
            tvFile.setText(entry[1]);
            tvFile.setTextColor(Color.parseColor("#5B9DF5"));
            tvFile.setTextSize(11.5f);
            tvFile.setTypeface(Typeface.MONOSPACE);
            tvFile.setTextIsSelectable(true);
            tvFile.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("filename", entry[1]));
                    Toast.makeText(context, "Copied: " + entry[1], Toast.LENGTH_SHORT).show();
                }
            });
            topRow.addView(tvFile);

            card.addView(topRow);

            TextView tvDesc = new TextView(context);
            tvDesc.setText(entry[2]);
            tvDesc.setTextColor(Color.parseColor("#A1A1AA"));
            tvDesc.setTextSize(11.5f);
            tvDesc.setPadding(0, 6, 0, 0);
            tvDesc.setTextIsSelectable(true);
            card.addView(tvDesc);

            root.addView(card);
        }

        new AlertDialog.Builder(context)
                .setView(sv)
                .setPositiveButton("Close", null)
                .show();
    }

    private static LinearLayout createCard(Context context, String bgHex, String borderHex) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(24, 18, 24, 18);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(14f);
        bg.setColor(Color.parseColor(bgHex));
        bg.setStroke(2, Color.parseColor(borderHex));
        card.setBackground(bg);
        return card;
    }
}
