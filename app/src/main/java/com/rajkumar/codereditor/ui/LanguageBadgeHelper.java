package com.rajkumar.codereditor.ui;

import android.graphics.Color;
import com.rajkumar.codereditor.R;

public class LanguageBadgeHelper {

    public static class BadgeInfo {
        public final String label;
        public final int badgeColor;
        public final int textColor;

        public BadgeInfo(String label, int badgeColor, int textColor) {
            this.label = label;
            this.badgeColor = badgeColor;
            this.textColor = textColor;
        }
    }

    public static int getLogoDrawable(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return R.drawable.ic_file;
        }

        // Clean out any spaces (e.g. "class. java" -> "class.java", "index. html" -> "index.html")
        String lower = fileName.replaceAll("\\s+", "").toLowerCase();

        // 1. HTML5 (Official Orange Shield with 5)
        if (lower.endsWith(".html") || lower.endsWith(".htm")) {
            return R.drawable.ic_logo_html5;
        }

        // 2. JavaScript / React JSX
        if (lower.endsWith(".jsx") || lower.endsWith(".tsx")) {
            return R.drawable.ic_logo_react;
        }
        if (lower.endsWith(".js") || lower.endsWith(".mjs") || lower.endsWith(".cjs")) {
            return R.drawable.ic_logo_javascript;
        }

        // 3. CSS3 (Official Blue Shield with 3)
        if (lower.endsWith(".css") || lower.endsWith(".scss") || lower.endsWith(".sass")) {
            return R.drawable.ic_logo_css3;
        }

        // 4. Python (Official Blue & Yellow snakes)
        if (lower.endsWith(".py") || lower.endsWith(".pyw")) {
            return R.drawable.ic_logo_python;
        }

        // 5. Java (Official Coffee cup with steam)
        if (lower.endsWith(".java") || lower.endsWith(".jar")) {
            return R.drawable.ic_logo_java;
        }

        // 6. C++ (Official Hexagon)
        if (lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".cxx") || lower.endsWith(".hpp")) {
            return R.drawable.ic_logo_cpp;
        }

        // 7. C (Official Hexagon)
        if (lower.endsWith(".c") || lower.endsWith(".h")) {
            return R.drawable.ic_logo_c;
        }

        // 8. Rust (Official Gear)
        if (lower.endsWith(".rs")) {
            return R.drawable.ic_logo_rust;
        }

        // 9. JSON (Official Gold {})
        if (lower.endsWith(".json")) {
            return R.drawable.ic_logo_json;
        }

        // 10. Shell / Scripting
        if (lower.endsWith(".sh") || lower.endsWith(".bash") || lower.endsWith(".zsh")
                || lower.endsWith(".fish") || lower.endsWith(".tcl") || lower.endsWith(".awk")) {
            return R.drawable.ic_logo_shell;
        }
        if (lower.endsWith(".ts") || lower.endsWith(".tsx") || lower.endsWith(".mts")) return R.drawable.ic_logo_ts;
        if (lower.endsWith(".bun")) return R.drawable.ic_logo_bun;
        if (lower.endsWith(".go")) return R.drawable.ic_logo_go;
        if (lower.endsWith(".kt") || lower.endsWith(".kts") || lower.endsWith(".vala")) return R.drawable.ic_logo_kotlin;
        if (lower.endsWith(".cs")) return R.drawable.ic_logo_csharp;
        if (lower.endsWith(".php")) return R.drawable.ic_logo_php;
        if (lower.endsWith(".rb")) return R.drawable.ic_logo_ruby;
        if (lower.endsWith(".lua")) return R.drawable.ic_logo_lua;
        if (lower.endsWith(".dart")) return R.drawable.ic_logo_dart;
        if (lower.endsWith(".zig")) return R.drawable.ic_logo_zig;
        if (lower.endsWith(".nim")) return R.drawable.ic_logo_nim;
        if (lower.endsWith(".cr")) return R.drawable.ic_logo_crystal;
        if (lower.endsWith(".pl") || lower.endsWith(".pm")) return R.drawable.ic_logo_perl;
        if (lower.endsWith(".pro") || lower.endsWith(".plg") || lower.endsWith(".rkt")
                || lower.endsWith(".scm") || lower.endsWith(".ss")
                || lower.endsWith(".lisp") || lower.endsWith(".lsp") || lower.endsWith(".cl")) {
            return R.drawable.ic_logo_prolog;
        }
        if (lower.endsWith(".asm") || lower.endsWith(".nasm") || lower.endsWith(".cob")
                || lower.endsWith(".cbl") || lower.endsWith(".fs")
                || lower.endsWith(".fth") || lower.endsWith(".4th")) {
            return R.drawable.ic_logo_asm;
        }
        if (lower.endsWith(".ex") || lower.endsWith(".exs")) return R.drawable.ic_logo_elixir;
        if (lower.endsWith(".erl")) return R.drawable.ic_logo_erlang;
        if (lower.endsWith(".groovy") || lower.endsWith(".gvy") || lower.endsWith(".gleam")) return R.drawable.ic_logo_groovy;
        if (lower.endsWith(".f90") || lower.endsWith(".f95") || lower.endsWith(".f03")) return R.drawable.ic_logo_fortran;
        if (lower.endsWith(".swift")) return R.drawable.ic_logo_swift;
        if (lower.endsWith(".d")) return R.drawable.ic_logo_c;
        if (lower.endsWith(".scala") || lower.endsWith(".sc")) return R.drawable.ic_logo_scala;
        if (lower.endsWith(".ps1")) return R.drawable.ic_logo_powershell;
        if (lower.endsWith(".m") || lower.endsWith(".oct")) return R.drawable.ic_logo_octave;

        return R.drawable.ic_file;
    }

    public static BadgeInfo getBadge(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return new BadgeInfo("📄", Color.parseColor("#90CAF9"), Color.WHITE);
        }

        String lower = fileName.replaceAll("\\s+", "").toLowerCase();

        if (lower.endsWith(".js") || lower.endsWith(".mjs") || lower.endsWith(".cjs")) {
            return new BadgeInfo("JS", Color.parseColor("#F7DF1E"), Color.BLACK);
        }
        if (lower.endsWith(".ts")) {
            return new BadgeInfo("TS", Color.parseColor("#3178C6"), Color.WHITE);
        }
        if (lower.endsWith(".html") || lower.endsWith(".htm")) {
            return new BadgeInfo("5", Color.parseColor("#E44D26"), Color.WHITE);
        }
        if (lower.endsWith(".css")) {
            return new BadgeInfo("3", Color.parseColor("#264DE4"), Color.WHITE);
        }
        if (lower.endsWith(".java") || lower.endsWith(".jar")) {
            return new BadgeInfo("JAVA", Color.parseColor("#EA2D2E"), Color.WHITE);
        }
        if (lower.endsWith(".py") || lower.endsWith(".pyw")) {
            return new BadgeInfo("PY", Color.parseColor("#3572A5"), Color.WHITE);
        }
        if (lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".cxx")) {
            return new BadgeInfo("C++", Color.parseColor("#00599C"), Color.WHITE);
        }
        if (lower.endsWith(".c") || lower.endsWith(".h")) {
            return new BadgeInfo("C", Color.parseColor("#004482"), Color.WHITE);
        }
        if (lower.endsWith(".rs")) {
            return new BadgeInfo("RS", Color.parseColor("#DEA584"), Color.BLACK);
        }
        if (lower.endsWith(".go")) {
            return new BadgeInfo("GO", Color.parseColor("#00ADD8"), Color.WHITE);
        }
        if (lower.endsWith(".json")) {
            return new BadgeInfo("{}", Color.parseColor("#CBCB41"), Color.BLACK);
        }
        if (lower.endsWith(".sh") || lower.endsWith(".bash")) {
            return new BadgeInfo(">_", Color.parseColor("#4CAF50"), Color.WHITE);
        }

        return new BadgeInfo("📄", Color.parseColor("#546E7A"), Color.WHITE);
    }
}
