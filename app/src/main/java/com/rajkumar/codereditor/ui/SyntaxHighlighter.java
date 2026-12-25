package com.rajkumar.codereditor.ui;

import android.graphics.Color;
import android.text.Editable;
import android.text.Spannable;
import android.text.style.ForegroundColorSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SyntaxHighlighter {

    private static final Pattern STRINGS = Pattern.compile(
            "\"[^\"\\n\\\\]*(?:\\\\.[^\"\\n\\\\]*)*\"|'[^'\\n\\\\]*(?:\\\\.[^'\\n\\\\]*)*'|`[^`\\\\]*(?:\\\\.[^`\\\\]*)*`");
    private static final Pattern NUMBERS = Pattern.compile("\\b(\\d+(?:\\.\\d+)?(?:px|em|rem|vh|vw|%|s|ms|deg|fr|f)?|0x[0-9a-fA-F]+)\\b");
    private static final Pattern FN_CALLS = Pattern.compile("\\b([a-zA-Z_$][a-zA-Z0-9_$]*)\\s*(?=\\()");

    // C / C++ / Java / Go / Rust / General patterns
    private static final Pattern CPP_KEYWORDS = Pattern.compile(
            "\\b(asm|auto|class|const|const_cast|delete|dynamic_cast|enum|explicit|extern|false|friend|inline|mutable|new|noexcept|nullptr|operator|private|protected|public|register|reinterpret_cast|sizeof|static|static_assert|static_cast|struct|template|this|thread_local|true|typedef|typeid|typename|union|virtual|volatile|extends|implements|interface|final|abstract|synchronized|fn|func|fun|pub|let|var|def|nil|None|self|end|program|module|object|BEGIN)\\b");
    private static final Pattern CPP_CONTROL = Pattern.compile(
            "\\b(break|case|catch|continue|default|do|else|elif|for|goto|if|return|switch|throw|try|while|import|package|throws|export|from|async|await|using|namespace)\\b");
    private static final Pattern CPP_TYPES = Pattern.compile(
            "\\b(int|double|float|long|boolean|bool|char|wchar_t|short|unsigned|signed|void|size_t|int8_t|int16_t|int32_t|int64_t|uint8_t|uint16_t|uint32_t|uint64_t|string|String|System|out|println|vector|map|unordered_map|set|unordered_set|pair|queue|stack|deque|list|array|cout|cin|endl|cerr|printf|scanf|malloc|free|memcpy|memset|fmt|Println|IO)\\b");
    private static final Pattern CPP_PREPROCESSOR = Pattern.compile("^\\s*#\\s*(?:include\\s*<[^>]+>|include|define|undef|ifdef|ifndef|if|elif|else|endif|pragma|error|warning)|@[a-zA-Z_]\\w*", Pattern.MULTILINE);
    private static final Pattern CPP_STRUCT_NAME = Pattern.compile("\\b(?:struct|class|new)\\s+([A-Z][a-zA-Z0-9_]*)");
    private static final Pattern CPP_COMMENTS = Pattern.compile("//[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);

    // JavaScript / TypeScript patterns
    private static final Pattern JS_KEYWORDS = Pattern.compile(
            "\\b(class|const|debugger|delete|false|function|in|instanceof|let|new|null|static|super|this|true|typeof|undefined|var|void|interface|type|enum|implements)\\b");
    private static final Pattern JS_CONTROL = Pattern.compile(
            "\\b(async|await|break|case|catch|continue|default|do|else|export|finally|for|from|if|import|of|return|switch|throw|try|while|with|yield)\\b");
    private static final Pattern JS_BUILTINS = Pattern.compile(
            "\\b(console|document|window|navigator|localStorage|sessionStorage|Math|JSON|Object|Array|String|Number|Boolean|Promise|Date|RegExp|Error|Map|Set|fetch|setTimeout|setInterval|clearTimeout|clearInterval|parseInt|parseFloat|require|module|exports|process|express|app|res|req|React|ReactDOM|useState|useEffect|useRef|useMemo|useCallback|useContext|defineConfig)\\b");
    private static final Pattern JS_PROPS = Pattern.compile("\\.([a-zA-Z_$][a-zA-Z0-9_$]*)");

    // HTML / XML patterns (matches prototype highlightLine + embedded <style>/<script>)
    private static final Pattern HTML_DOCTYPE = Pattern.compile("<!DOCTYPE[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_TAGS = Pattern.compile("</?\\s*[a-zA-Z][a-zA-Z0-9-]*|/?>");
    private static final Pattern HTML_ATTRS = Pattern.compile("\\b([a-zA-Z_:][a-zA-Z0-9_.:-]*)\\s*(?==)");
    private static final Pattern HTML_COMMENTS = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
    private static final Pattern HTML_STYLE_BLOCK = Pattern.compile("<style[^>]*>(.*?)</style>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_SCRIPT_BLOCK = Pattern.compile("<script[^>]*>(.*?)</script>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    // CSS / SCSS patterns (matches prototype highlightLine: selectors, props, custom vars, values, hex, units)
    private static final Pattern CSS_SELECTORS = Pattern.compile("(@[a-zA-Z-]+|[.#:]?[a-zA-Z_-][a-zA-Z0-9_-]*|\\*)(?=[^{};]*\\{)");
    private static final Pattern CSS_PROPS = Pattern.compile("(--[a-zA-Z0-9-]+|[a-zA-Z-]+)\\s*(?=:)");
    private static final Pattern CSS_VALUES = Pattern.compile("\\b(border-box|none|hidden|auto|flex|grid|block|inline-block|inline-flex|center|space-between|transparent|solid|dashed|pointer|relative|absolute|fixed|sticky|bold|normal|wrap|nowrap|column|row|inherit|initial|unset|ease|linear|all)\\b");
    private static final Pattern CSS_FNS = Pattern.compile("\\b(var|rgb|rgba|hsl|hsla|linear-gradient|radial-gradient|blur|calc|clamp|min|max|repeat|minmax|url|translateY|scale)\\b");
    private static final Pattern CSS_HEX = Pattern.compile("#[0-9a-fA-F]{3,8}\\b");

    // JSON patterns
    private static final Pattern JSON_KEYS = Pattern.compile("\"[^\"\\n\\\\]*(?:\\\\.[^\"\\n\\\\]*)*\"\\s*(?=:)");
    private static final Pattern JSON_LITERALS = Pattern.compile("\\b(true|false|null)\\b");

    // Python patterns
    private static final Pattern PY_KEYWORDS = Pattern.compile(
            "\\b(and|as|assert|async|await|break|class|continue|def|del|elif|else|except|finally|for|from|global|if|import|in|is|lambda|nonlocal|not|or|pass|raise|return|try|while|with|yield|True|False|None)\\b");
    private static final Pattern PY_BUILTINS = Pattern.compile(
            "\\b(print|input|len|range|enumerate|zip|map|filter|int|str|float|list|dict|set|tuple|bool|open|super|self|type|isinstance|sum|min|max|abs)\\b");
    private static final Pattern PY_COMMENTS = Pattern.compile("#[^\\n]*");

    // SQL patterns
    private static final Pattern SQL_KEYWORDS = Pattern.compile(
            "\\b(SELECT|FROM|WHERE|INSERT|INTO|VALUES|UPDATE|SET|DELETE|CREATE|TABLE|ALTER|DROP|JOIN|INNER|LEFT|RIGHT|OUTER|ON|GROUP|BY|HAVING|ORDER|ASC|DESC|LIMIT|DISTINCT|AS|AND|OR|NOT|NULL|PRIMARY|KEY|FOREIGN|REFERENCES|COUNT|SUM|AVG|MIN|MAX|PRAGMA|IF|EXISTS)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SQL_COMMENTS = Pattern.compile("--[^\\n]*");

    public static class Theme {
        public final String name;
        public final int bgColor;
        public final int textColor;
        public final int gutterColor;
        public final int dividerColor;
        public final int lineNumberColor;
        public final int keywordColor;
        public final int typeColor;
        public final int stringColor;
        public final int commentColor;
        public final int numberColor;
        public final int preprocessorColor;
        public final int fnColor;

        public Theme(String name, String bg, String text, String gutter, String div, String lineNum,
                     String kw, String type, String str, String comment, String num, String prep, String fn) {
            this.name = name;
            this.bgColor = Color.parseColor(bg);
            this.textColor = Color.parseColor(text);
            this.gutterColor = Color.parseColor(gutter);
            this.dividerColor = Color.parseColor(div);
            this.lineNumberColor = Color.parseColor(lineNum);
            this.keywordColor = Color.parseColor(kw);
            this.typeColor = Color.parseColor(type);
            this.stringColor = Color.parseColor(str);
            this.commentColor = Color.parseColor(comment);
            this.numberColor = Color.parseColor(num);
            this.preprocessorColor = Color.parseColor(prep);
            this.fnColor = Color.parseColor(fn);
        }
    }

    public static final Theme THEME_VS_CODE = new Theme(
            "VS Code Dark", "#1E1E1E", "#D4D4D4", "#1E1E1E", "#2D2D2D", "#858585",
            "#569CD6", "#4EC9B0", "#CE9178", "#6A9955", "#B5CEA8", "#C586C0", "#DCDCAA"
    );

    public static final Theme THEME_DRACULA = new Theme(
            "Dracula", "#282A36", "#F8F8F2", "#21222C", "#44475A", "#6272A4",
            "#FF79C6", "#8BE9FD", "#F1FA8C", "#6272A4", "#BD93F9", "#FF79C6", "#50FA7B"
    );

    public static final Theme THEME_MONOKAI = new Theme(
            "Monokai Pro", "#272822", "#F8F8F2", "#1E1F1C", "#3E3D32", "#75715E",
            "#F92672", "#66D9EF", "#E6DB74", "#75715E", "#AE81FF", "#FD971F", "#A6E22E"
    );

    public static final Theme THEME_ONE_DARK = new Theme(
            "One Dark Pro", "#282C34", "#ABB2BF", "#21252B", "#3E4451", "#5C6370",
            "#C678DD", "#E5C07B", "#98C379", "#5C6370", "#D19A66", "#C678DD", "#61AFEF"
    );

    public static final Theme THEME_MATRIX = new Theme(
            "Matrix Neon", "#0D1117", "#00FF66", "#070A0E", "#1F3826", "#008833",
            "#00FFCC", "#33FF33", "#66FF66", "#008833", "#00E5FF", "#39FF14", "#7FFFD4"
    );

    private static Theme activeTheme = THEME_VS_CODE;

    public static void setActiveTheme(Theme theme) {
        if (theme != null) activeTheme = theme;
    }

    public static Theme getActiveTheme() {
        return activeTheme;
    }

    public static Theme getThemeByName(String name) {
        if (name == null) return THEME_VS_CODE;
        if (name.contains("Dracula")) return THEME_DRACULA;
        if (name.contains("Monokai")) return THEME_MONOKAI;
        if (name.contains("One Dark")) return THEME_ONE_DARK;
        if (name.contains("Matrix")) return THEME_MATRIX;
        return THEME_VS_CODE;
    }

    public static void highlight(Editable s) {
        highlight(s, "C++");
    }

    public static void highlight(Editable s, String language) {
        if (s == null || s.length() == 0) return;

        ForegroundColorSpan[] spans = s.getSpans(0, s.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan span : spans) {
            s.removeSpan(span);
        }

        if (language == null) language = "C++";
        String langClean = language.replaceAll("\\s+", "").toLowerCase();

        if (langClean.equals("html") || langClean.endsWith(".html") || langClean.endsWith(".htm") || langClean.endsWith(".xml")) {
            // 1. Highlight inline <style>...</style> as CSS
            Matcher styleM = HTML_STYLE_BLOCK.matcher(s);
            while (styleM.find()) {
                int start = styleM.start(1);
                int end = styleM.end(1);
                if (start >= 0 && end > start) {
                    highlightCssRange(s, start, end);
                }
            }
            // 2. Highlight inline <script>...</script> as JS
            Matcher scriptM = HTML_SCRIPT_BLOCK.matcher(s);
            while (scriptM.find()) {
                int start = scriptM.start(1);
                int end = scriptM.end(1);
                if (start >= 0 && end > start) {
                    highlightJsRange(s, start, end);
                }
            }
            // 3. Highlight HTML tags, attributes, strings, and comments
            applySpan(s, HTML_DOCTYPE, activeTheme.commentColor);
            applySpan(s, HTML_TAGS, activeTheme.keywordColor);
            applyGroupSpan(s, HTML_ATTRS, 1, Color.parseColor("#9CDCFE"));
            applySpan(s, STRINGS, activeTheme.stringColor);
            applySpan(s, HTML_COMMENTS, activeTheme.commentColor);
        } else if (langClean.equals("css") || langClean.endsWith(".css") || langClean.endsWith(".scss")) {
            highlightCssRange(s, 0, s.length());
        } else if (langClean.equals("javascript") || langClean.equals("typescript")
                || langClean.endsWith(".js") || langClean.endsWith(".mjs")
                || langClean.endsWith(".ts")) {
            highlightJsRange(s, 0, s.length());
        } else if (langClean.endsWith(".jsx") || langClean.endsWith(".tsx")) {
            applySpanRange(s, HTML_TAGS, activeTheme.keywordColor, 0, s.length());
            applyGroupSpanRange(s, HTML_ATTRS, 1, Color.parseColor("#9CDCFE"), 0, s.length());
            highlightJsRange(s, 0, s.length());
        } else if (langClean.equals("json") || langClean.endsWith(".json")) {
            applySpan(s, STRINGS, activeTheme.stringColor);
            applySpan(s, JSON_KEYS, Color.parseColor("#9CDCFE"));
            applySpan(s, NUMBERS, activeTheme.numberColor);
            applySpan(s, JSON_LITERALS, activeTheme.keywordColor);
        } else if (langClean.equals("python") || langClean.endsWith(".py")) {
            applyGroupSpan(s, FN_CALLS, 1, activeTheme.fnColor);
            applySpan(s, PY_KEYWORDS, activeTheme.keywordColor);
            applySpan(s, PY_BUILTINS, activeTheme.typeColor);
            applySpan(s, NUMBERS, activeTheme.numberColor);
            applySpan(s, STRINGS, activeTheme.stringColor);
            applySpan(s, PY_COMMENTS, activeTheme.commentColor);
        } else if (langClean.equals("sql") || langClean.endsWith(".sql") || langClean.equals("sqlite") || langClean.equals("postgresql")) {
            applySpan(s, SQL_KEYWORDS, activeTheme.keywordColor);
            applySpan(s, NUMBERS, activeTheme.numberColor);
            applySpan(s, STRINGS, activeTheme.stringColor);
            applySpan(s, SQL_COMMENTS, activeTheme.commentColor);
        } else {
            applyGroupSpan(s, FN_CALLS, 1, activeTheme.typeColor);
            applyGroupSpan(s, CPP_STRUCT_NAME, 1, activeTheme.typeColor);
            applySpan(s, CPP_KEYWORDS, activeTheme.keywordColor);
            applySpan(s, CPP_TYPES, activeTheme.keywordColor);
            applySpan(s, CPP_CONTROL, activeTheme.preprocessorColor);
            applySpan(s, CPP_PREPROCESSOR, activeTheme.preprocessorColor);
            applySpan(s, NUMBERS, activeTheme.numberColor);
            applySpan(s, STRINGS, activeTheme.stringColor);
            applySpan(s, CPP_COMMENTS, activeTheme.commentColor);
        }
    }

    private static void highlightCssRange(Editable s, int start, int end) {
        applyGroupSpanRange(s, CSS_SELECTORS, 1, activeTheme.fnColor, start, end);
        applyGroupSpanRange(s, CSS_PROPS, 1, Color.parseColor("#9CDCFE"), start, end);
        applySpanRange(s, CSS_FNS, activeTheme.fnColor, start, end);
        applySpanRange(s, CSS_VALUES, activeTheme.stringColor, start, end);
        applySpanRange(s, CSS_HEX, activeTheme.stringColor, start, end);
        applySpanRange(s, NUMBERS, activeTheme.numberColor, start, end);
        applySpanRange(s, STRINGS, activeTheme.stringColor, start, end);
        applySpanRange(s, CPP_COMMENTS, activeTheme.commentColor, start, end);
    }

    private static void highlightJsRange(Editable s, int start, int end) {
        applyGroupSpanRange(s, JS_PROPS, 1, Color.parseColor("#9CDCFE"), start, end);
        applyGroupSpanRange(s, FN_CALLS, 1, activeTheme.fnColor, start, end);
        applySpanRange(s, JS_BUILTINS, activeTheme.typeColor, start, end);
        applySpanRange(s, JS_KEYWORDS, activeTheme.keywordColor, start, end);
        applySpanRange(s, JS_CONTROL, activeTheme.preprocessorColor, start, end);
        applySpanRange(s, NUMBERS, activeTheme.numberColor, start, end);
        applySpanRange(s, STRINGS, activeTheme.stringColor, start, end);
        applySpanRange(s, CPP_COMMENTS, activeTheme.commentColor, start, end);
    }

    private static void applySpan(Editable s, Pattern pattern, int color) {
        applySpanRange(s, pattern, color, 0, s.length());
    }

    private static void applySpanRange(Editable s, Pattern pattern, int color, int rangeStart, int rangeEnd) {
        Matcher matcher = pattern.matcher(s).region(rangeStart, rangeEnd);
        while (matcher.find()) {
            s.setSpan(new ForegroundColorSpan(color), matcher.start(), matcher.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static void applyGroupSpan(Editable s, Pattern pattern, int group, int color) {
        applyGroupSpanRange(s, pattern, group, color, 0, s.length());
    }

    private static void applyGroupSpanRange(Editable s, Pattern pattern, int group, int color, int rangeStart, int rangeEnd) {
        Matcher matcher = pattern.matcher(s).region(rangeStart, rangeEnd);
        while (matcher.find()) {
            int start = matcher.start(group);
            int end = matcher.end(group);
            if (start >= rangeStart && end <= rangeEnd && end > start) {
                s.setSpan(new ForegroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }
}
