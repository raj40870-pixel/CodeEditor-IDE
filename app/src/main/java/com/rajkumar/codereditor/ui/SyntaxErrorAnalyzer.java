package com.rajkumar.codereditor.ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight, real-time on-device syntax & error analyzer for instant red-line prediction
 * as the user types, pastes, or opens code across HTML, CSS, JS, Python, JSON, and C-family languages.
 */
public final class SyntaxErrorAnalyzer {

    private static final Pattern JSON_LINE_COL = Pattern.compile("line\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern JSON_CHAR_POS = Pattern.compile("character\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<(/?)([a-zA-Z][a-zA-Z0-9:-]*)([^>]*)>");
    private static final Pattern PY_COLON_HEADER = Pattern.compile(
            "^(?:async\\s+def|def|class|if|elif|else|for|while|try|except|finally|with|match|case)\\b.*");
    private static final Pattern SIMPLE_VAR_DECL = Pattern.compile(
            "^(?:(?:final|const|let|var|int|long|double|float|boolean|bool|char|byte|short|String|auto)\\s+)+[A-Za-z_][A-Za-z0-9_]*$");
    private static final Pattern CALL_MISSING_COMMA = Pattern.compile(
            "\\b[A-Za-z_][A-Za-z0-9_]*\\s*\\(([^()]*?)\\)");

    private static final Set<String> HTML_VOID_TAGS = new HashSet<>(Arrays.asList(
            "area", "base", "br", "col", "embed", "hr", "img", "input",
            "link", "meta", "param", "source", "track", "wbr", "command", "keygen", "menuitem"
    ));

    private static final class Bracket {
        final char ch;
        final int line;

        Bracket(char ch, int line) {
            this.ch = ch;
            this.line = line;
        }
    }

    private static final class HtmlTag {
        final String name;
        final int line;

        HtmlTag(String name, int line) {
            this.name = name;
            this.line = line;
        }
    }

    private SyntaxErrorAnalyzer() {}

    public static Set<Integer> analyze(String code, String languageOrFile) {
        Set<Integer> errorLines = new HashSet<>();
        if (code == null || code.trim().isEmpty()) {
            return errorLines;
        }

        String lang = languageOrFile == null ? "" : languageOrFile.toLowerCase(Locale.ROOT).trim();

        if (isJsonLang(lang)) {
            analyzeJson(code, errorLines);
            return errorLines;
        }

        if (isHtmlLang(lang)) {
            analyzeHtml(code, errorLines);
            return errorLines;
        }

        if (isCssLang(lang)) {
            analyzeBracketsAndStrings(code, false, errorLines);
            analyzeCss(code, errorLines);
            return errorLines;
        }

        boolean hashComments = isHashCommentLang(lang);
        boolean checkSemicolons = isSemicolonLang(lang);
        boolean isPython = isPythonLang(lang);
        boolean isJs = isJsLikeLang(lang);

        analyzeBracketsAndStrings(code, hashComments, errorLines);
        if (checkSemicolons) {
            analyzeMissingSemicolons(code, errorLines);
        }
        if (isPython) {
            analyzePython(code, errorLines);
        }
        if (isPython || isJs || checkSemicolons) {
            analyzeMissingCommas(code, hashComments, errorLines);
        }

        return errorLines;
    }

    private static boolean isJsonLang(String lang) {
        return lang.endsWith(".json") || lang.equals("json");
    }

    private static boolean isHtmlLang(String lang) {
        return lang.endsWith(".html") || lang.endsWith(".htm")
                || lang.endsWith(".xml") || lang.endsWith(".svg")
                || lang.equals("html") || lang.equals("xml");
    }

    private static boolean isCssLang(String lang) {
        return lang.endsWith(".css") || lang.endsWith(".scss") || lang.endsWith(".less")
                || lang.equals("css") || lang.equals("scss") || lang.equals("less");
    }

    private static boolean isPythonLang(String lang) {
        return lang.contains("python") || lang.endsWith(".py");
    }

    private static boolean isJsLikeLang(String lang) {
        return lang.contains("javascript") || lang.contains("typescript")
                || lang.equals("js") || lang.equals("ts")
                || lang.endsWith(".js") || lang.endsWith(".jsx")
                || lang.endsWith(".ts") || lang.endsWith(".tsx");
    }

    private static boolean isHashCommentLang(String lang) {
        return isPythonLang(lang)
                || lang.contains("ruby") || lang.endsWith(".rb")
                || lang.contains("bash") || lang.contains("shell") || lang.endsWith(".sh")
                || lang.contains("perl") || lang.endsWith(".pl")
                || lang.contains("yaml") || lang.endsWith(".yml")
                || lang.contains("r ") || lang.equals("r") || lang.endsWith(".r");
    }

    private static boolean isSemicolonLang(String lang) {
        return lang.equals("java") || lang.endsWith(".java")
                || lang.equals("c") || lang.endsWith(".c")
                || lang.contains("c++") || lang.contains("cpp") || lang.endsWith(".cpp") || lang.endsWith(".cc")
                || lang.contains("c#") || lang.endsWith(".cs")
                || lang.contains("rust") || lang.endsWith(".rs")
                || lang.contains("php") || lang.endsWith(".php")
                || lang.contains("dart") || lang.endsWith(".dart");
    }

    private static void analyzeJson(String code, Set<Integer> errorLines) {
        String trimmed = code.trim();
        int leadingNewlines = 0;
        int firstNonSpace = code.indexOf(trimmed.charAt(0));
        if (firstNonSpace > 0) {
            for (int i = 0; i < firstNonSpace; i++) {
                if (code.charAt(i) == '\n') leadingNewlines++;
            }
        }
        try {
            if (trimmed.startsWith("[")) {
                new JSONArray(trimmed);
            } else {
                new JSONObject(trimmed);
            }
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            Matcher lm = JSON_LINE_COL.matcher(msg);
            if (lm.find()) {
                try {
                    errorLines.add(Integer.parseInt(lm.group(1)) + leadingNewlines);
                    return;
                } catch (NumberFormatException ignored) {}
            }
            Matcher cm = JSON_CHAR_POS.matcher(msg);
            if (cm.find()) {
                try {
                    int charIdx = Integer.parseInt(cm.group(1));
                    errorLines.add(offsetToLine(trimmed, charIdx) + leadingNewlines);
                    return;
                } catch (NumberFormatException ignored) {}
            }
            errorLines.add(1 + leadingNewlines);
        }
    }

    private static void analyzeHtml(String code, Set<Integer> errorLines) {
        Deque<HtmlTag> tagStack = new ArrayDeque<>();
        int len = code.length();
        int line = 1;
        boolean inComment = false;
        String rawTextTag = null;
        int rawTextStartLine = -1;
        StringBuilder rawTextBuf = new StringBuilder();

        int i = 0;
        while (i < len) {
            char c = code.charAt(i);
            if (c == '\n') {
                if (rawTextTag != null) rawTextBuf.append('\n');
                line++;
                i++;
                continue;
            }

            if (inComment) {
                if (code.startsWith("-->", i)) {
                    inComment = false;
                    i += 3;
                } else {
                    i++;
                }
                continue;
            }

            if (rawTextTag != null) {
                String closeSeq = "</" + rawTextTag;
                if (i + closeSeq.length() < len
                        && code.regionMatches(true, i, closeSeq, 0, closeSeq.length())) {
                    char after = code.charAt(i + closeSeq.length());
                    if (after == '>' || Character.isWhitespace(after)) {
                        int gt = code.indexOf('>', i + closeSeq.length());
                        if (gt == -1) {
                            errorLines.add(line);
                            break;
                        }
                        String inner = rawTextBuf.toString();
                        if (!inner.trim().isEmpty()) {
                            Set<Integer> innerErrors = new HashSet<>();
                            if ("style".equals(rawTextTag)) {
                                analyzeBracketsAndStrings(inner, false, innerErrors);
                                analyzeCss(inner, innerErrors);
                            } else if ("script".equals(rawTextTag)) {
                                analyzeBracketsAndStrings(inner, false, innerErrors);
                                analyzeMissingCommas(inner, false, innerErrors);
                            }
                            for (int errLine : innerErrors) {
                                errorLines.add(rawTextStartLine + errLine - 1);
                            }
                        }
                        rawTextTag = null;
                        rawTextBuf.setLength(0);
                        for (int k = i; k <= gt; k++) {
                            if (code.charAt(k) == '\n') line++;
                        }
                        i = gt + 1;
                        continue;
                    }
                }
                rawTextBuf.append(c);
                i++;
                continue;
            }

            if (code.startsWith("<!--", i)) {
                inComment = true;
                i += 4;
                continue;
            }

            if (c == '<') {
                int tagStartLine = line;
                int j = i + 1;
                boolean inSingle = false;
                boolean inDouble = false;
                int closeIdx = -1;
                while (j < len) {
                    char tc = code.charAt(j);
                    if (tc == '\n') {
                        if (inSingle || inDouble) {
                            errorLines.add(line);
                            inSingle = false;
                            inDouble = false;
                        }
                        line++;
                    } else if (inSingle) {
                        if (tc == '\'') inSingle = false;
                    } else if (inDouble) {
                        if (tc == '"') inDouble = false;
                    } else {
                        if (tc == '\'') inSingle = true;
                        else if (tc == '"') inDouble = true;
                        else if (tc == '<') {
                            errorLines.add(tagStartLine);
                            break;
                        } else if (tc == '>') {
                            closeIdx = j;
                            break;
                        }
                    }
                    j++;
                }

                if (inSingle || inDouble || closeIdx == -1) {
                    errorLines.add(tagStartLine);
                    i = j;
                    continue;
                }

                String tagContent = code.substring(i, closeIdx + 1);
                if (!tagContent.startsWith("<!") && !tagContent.startsWith("<?")) {
                    Matcher m = HTML_TAG_PATTERN.matcher(tagContent);
                    if (m.matches()) {
                        boolean isClosing = "/".equals(m.group(1));
                        String tagName = m.group(2).toLowerCase(Locale.ROOT);
                        String attrs = m.group(3);
                        boolean selfClosing = attrs.trim().endsWith("/") || HTML_VOID_TAGS.contains(tagName);

                        if (isClosing) {
                            if (tagStack.isEmpty()) {
                                errorLines.add(tagStartLine);
                            } else if (tagStack.peek().name.equals(tagName)) {
                                tagStack.pop();
                            } else {
                                boolean found = false;
                                for (HtmlTag t : tagStack) {
                                    if (t.name.equals(tagName)) {
                                        found = true;
                                        break;
                                    }
                                }
                                if (found) {
                                    while (!tagStack.isEmpty() && !tagStack.peek().name.equals(tagName)) {
                                        errorLines.add(tagStack.pop().line);
                                    }
                                    if (!tagStack.isEmpty()) tagStack.pop();
                                } else {
                                    errorLines.add(tagStartLine);
                                }
                            }
                        } else if (!selfClosing) {
                            if ("script".equals(tagName) || "style".equals(tagName)) {
                                rawTextTag = tagName;
                                rawTextStartLine = line;
                                rawTextBuf.setLength(0);
                            } else {
                                tagStack.push(new HtmlTag(tagName, tagStartLine));
                            }
                        }
                    } else {
                        errorLines.add(tagStartLine);
                    }
                }
                i = closeIdx + 1;
                continue;
            }
            i++;
        }

        if (inComment || rawTextTag != null) {
            errorLines.add(rawTextTag != null ? rawTextStartLine : line);
        }
        while (!tagStack.isEmpty()) {
            errorLines.add(tagStack.pop().line);
        }
    }

    private static void analyzeCss(String code, Set<Integer> errorLines) {
        String[] lines = code.split("\n", -1);
        int braceDepth = 0;
        boolean inBlockComment = false;

        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i];
            StringBuilder clean = new StringBuilder();
            for (int k = 0; k < raw.length(); k++) {
                char c = raw.charAt(k);
                char next = (k + 1 < raw.length()) ? raw.charAt(k + 1) : '\0';
                if (inBlockComment) {
                    if (c == '*' && next == '/') {
                        inBlockComment = false;
                        k++;
                    }
                    continue;
                }
                if (c == '/' && next == '*') {
                    inBlockComment = true;
                    k++;
                    continue;
                }
                clean.append(c);
            }

            String trimmed = clean.toString().trim();
            if (trimmed.isEmpty() || trimmed.startsWith("@")) {
                braceDepth += countDelta(trimmed, '{', '}');
                if (braceDepth < 0) braceDepth = 0;
                continue;
            }

            boolean insideRule = braceDepth > 0 && !trimmed.contains("{");
            if (insideRule && !trimmed.equals("}")) {
                // Inside a CSS rule block: expect `property: value;` or closing `}`
                String body = trimmed.endsWith("}") ? trimmed.substring(0, trimmed.length() - 1).trim() : trimmed;
                if (!body.isEmpty() && !body.endsWith(",")) {
                    int colonIdx = body.indexOf(':');
                    if (colonIdx <= 0) {
                        errorLines.add(i + 1);
                    } else {
                        String afterColon = body.substring(colonIdx + 1).trim();
                        if (afterColon.isEmpty() || afterColon.equals(";")) {
                            errorLines.add(i + 1);
                        } else if (!body.endsWith(";") && !trimmed.endsWith("}")) {
                            // Missing semicolon: flag if next non-empty line is another declaration (not `}`)
                            String nextTrimmed = nextNonEmptyLine(lines, i + 1);
                            if (!nextTrimmed.isEmpty() && !nextTrimmed.startsWith("}")) {
                                errorLines.add(i + 1);
                            }
                        }
                    }
                }
            }

            braceDepth += countDelta(trimmed, '{', '}');
            if (braceDepth < 0) braceDepth = 0;
        }
    }

    private static void analyzePython(String code, Set<Integer> errorLines) {
        String[] lines = code.split("\n", -1);
        int parenDepth = 0;
        boolean inTripleSingle = false;
        boolean inTripleDouble = false;

        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i];
            if (raw.contains("'''")) inTripleSingle = !inTripleSingle;
            if (raw.contains("\"\"\"")) inTripleDouble = !inTripleDouble;
            if (inTripleSingle || inTripleDouble) continue;

            String trimmed = stripHashComment(raw).trim();
            if (trimmed.isEmpty()) continue;

            if (parenDepth == 0 && PY_COLON_HEADER.matcher(trimmed).matches()) {
                if (!trimmed.endsWith(":") && !trimmed.endsWith("\\")) {
                    // Check if multi-line header continues via open paren
                    int delta = countParenDeltaOutsideStrings(trimmed, true);
                    if (delta == 0) {
                        errorLines.add(i + 1);
                    }
                }
            }

            parenDepth += countParenDeltaOutsideStrings(trimmed, true);
            if (parenDepth < 0) parenDepth = 0;
        }
    }

    private static void analyzeMissingCommas(String code, boolean hashComments, Set<Integer> errorLines) {
        String[] lines = code.split("\n", -1);
        int bracketDepth = 0;
        int braceDepth = 0;

        for (int i = 0; i < lines.length; i++) {
            String trimmed = (hashComments ? stripHashComment(lines[i]) : stripTrailingLineComment(lines[i])).trim();
            if (trimmed.isEmpty()) continue;

            // Single-line function call or array with obvious adjacent arguments missing comma: e.g. foo(a b) or [1 2]
            if (!trimmed.startsWith("//") && !trimmed.startsWith("#")) {
                Matcher cm = CALL_MISSING_COMMA.matcher(trimmed);
                while (cm.find()) {
                    String args = cm.group(1).trim();
                    if (hasAdjacentValuesMissingComma(args)) {
                        errorLines.add(i + 1);
                        break;
                    }
                }
            }

            int prevBracket = bracketDepth;
            int prevBrace = braceDepth;
            bracketDepth += countDeltaOutsideStrings(trimmed, '[', ']');
            braceDepth += countDeltaOutsideStrings(trimmed, '{', '}');
            if (bracketDepth < 0) bracketDepth = 0;
            if (braceDepth < 0) braceDepth = 0;

            // Multi-line array `[ ... ]` or object/dict literal `{ key: val }` missing trailing comma
            boolean inArray = prevBracket > 0 && bracketDepth > 0;
            boolean inObjectEntry = prevBrace > 0 && braceDepth > 0 && isKeyValueEntry(trimmed);
            if ((inArray || inObjectEntry) && !trimmed.endsWith(",") && !trimmed.endsWith("[")
                    && !trimmed.endsWith("{") && !trimmed.endsWith("(") && !trimmed.endsWith(":")) {
                String nextTrimmed = nextNonEmptyLine(lines, i + 1);
                if (!nextTrimmed.isEmpty()
                        && !nextTrimmed.startsWith("]")
                        && !nextTrimmed.startsWith("}")
                        && !nextTrimmed.startsWith(")")
                        && !nextTrimmed.startsWith(".")
                        && !nextTrimmed.startsWith("+")
                        && !nextTrimmed.startsWith("-")
                        && !nextTrimmed.startsWith("*")
                        && !nextTrimmed.startsWith("/")
                        && !nextTrimmed.startsWith(",")
                        && !nextTrimmed.startsWith(";")) {
                    if (inArray || isKeyValueEntry(nextTrimmed)) {
                        errorLines.add(i + 1);
                    }
                }
            }
        }
    }

    private static boolean hasAdjacentValuesMissingComma(String args) {
        if (args.isEmpty() || args.contains("?") || args.contains(":")) return false;
        // Look for `"str" "str"`, `123 456`, `"str" ident`, `ident "str"` inside (...)
        return args.matches(".*(?:\"[^\"]*\"|'[^']*'|\\b\\d+\\b)\\s+(?:\"[^\"]*\"|'[^']*'|\\b\\d+\\b|[A-Za-z_][A-Za-z0-9_]*).*");
    }

    private static boolean isKeyValueEntry(String trimmed) {
        if (trimmed.startsWith("case ") || trimmed.startsWith("default:")) return false;
        return trimmed.matches("^(?:\"[^\"]+\"|'[^']+'|[A-Za-z_][A-Za-z0-9_]*)\\s*:.*");
    }

    private static int offsetToLine(String text, int offset) {
        int line = 1;
        int limit = Math.min(offset, text.length());
        for (int i = 0; i < limit; i++) {
            if (text.charAt(i) == '\n') line++;
        }
        return line;
    }

    private static void analyzeBracketsAndStrings(String code, boolean hashComments, Set<Integer> errorLines) {
        Deque<Bracket> stack = new ArrayDeque<>();
        int line = 1;
        boolean inSingle = false;
        boolean inDouble = false;
        boolean inLineComment = false;
        boolean inBlockComment = false;
        boolean escaped = false;

        int len = code.length();
        for (int i = 0; i < len; i++) {
            char c = code.charAt(i);
            char next = (i + 1 < len) ? code.charAt(i + 1) : '\0';

            if (c == '\n') {
                if (inSingle || inDouble) {
                    errorLines.add(line);
                    inSingle = false;
                    inDouble = false;
                }
                inLineComment = false;
                escaped = false;
                line++;
                continue;
            }

            if (inLineComment) {
                continue;
            }

            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false;
                    i++;
                }
                continue;
            }

            if (inSingle || inDouble) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (inSingle && c == '\'') {
                    inSingle = false;
                } else if (inDouble && c == '"') {
                    inDouble = false;
                }
                continue;
            }

            if (c == '/' && next == '/') {
                inLineComment = true;
                i++;
                continue;
            }
            if (c == '/' && next == '*') {
                inBlockComment = true;
                i++;
                continue;
            }
            if (hashComments && c == '#') {
                inLineComment = true;
                continue;
            }

            if (c == '"') {
                inDouble = true;
            } else if (c == '\'') {
                inSingle = true;
            } else if (c == '(' || c == '{' || c == '[') {
                stack.push(new Bracket(c, line));
            } else if (c == ')' || c == '}' || c == ']') {
                if (stack.isEmpty()) {
                    errorLines.add(line);
                } else {
                    Bracket top = stack.peek();
                    if (matches(top.ch, c)) {
                        stack.pop();
                    } else {
                        errorLines.add(line);
                    }
                }
            }
        }

        if (inSingle || inDouble) {
            errorLines.add(line);
        }
        while (!stack.isEmpty()) {
            errorLines.add(stack.pop().line);
        }
    }

    private static boolean matches(char open, char close) {
        return (open == '(' && close == ')')
                || (open == '{' && close == '}')
                || (open == '[' && close == ']');
    }

    private static void analyzeMissingSemicolons(String code, Set<Integer> errorLines) {
        String[] lines = code.split("\n", -1);
        boolean inBlockComment = false;

        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i];
            String trimmed = stripTrailingLineComment(raw).trim();

            if (trimmed.contains("/*")) inBlockComment = true;
            if (inBlockComment) {
                if (trimmed.contains("*/")) inBlockComment = false;
                continue;
            }
            if (trimmed.isEmpty()) continue;
            if (trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("@")
                    || trimmed.startsWith("<?") || trimmed.startsWith("?>")) {
                continue;
            }

            char last = trimmed.charAt(trimmed.length() - 1);
            if (last == ';' || last == '{' || last == '}' || last == ':' || last == ','
                    || last == '(' || last == '[' || last == '\\' || last == '>' || last == '|') {
                continue;
            }

            // Skip control/declaration headers that naturally open a block on the next line
            if (trimmed.matches("^(if|else|for|while|switch|try|catch|finally|do|class|interface|enum|struct|namespace|public|private|protected|static)\\b.*")
                    && !trimmed.startsWith("return ")
                    && !trimmed.contains("=")) {
                continue;
            }

            // Look ahead to next non-empty line; if it starts with '{' or '.', it's a multi-line header/chain
            String nextTrimmed = nextNonEmptyLine(lines, i + 1);
            if (nextTrimmed.startsWith("{") || nextTrimmed.startsWith(".") || nextTrimmed.startsWith(")")) {
                continue;
            }

            // Flag statements missing a semicolon (including package/import/using, cout/cin, bare return, simple var decls)
            if (trimmed.equals("return")
                    || trimmed.startsWith("return ")
                    || trimmed.equals("break")
                    || trimmed.startsWith("break ")
                    || trimmed.equals("continue")
                    || trimmed.startsWith("continue ")
                    || trimmed.startsWith("import ")
                    || trimmed.startsWith("package ")
                    || trimmed.startsWith("using ")
                    || trimmed.startsWith("throw ")
                    || trimmed.startsWith("cout")
                    || trimmed.startsWith("std::cout")
                    || trimmed.startsWith("cin")
                    || trimmed.startsWith("std::cin")
                    || trimmed.endsWith(")")
                    || trimmed.contains("=")
                    || trimmed.endsWith("++")
                    || trimmed.endsWith("--")
                    || SIMPLE_VAR_DECL.matcher(trimmed).matches()) {
                errorLines.add(i + 1);
            }
        }
    }

    private static String nextNonEmptyLine(String[] lines, int startIdx) {
        for (int j = startIdx; j < lines.length; j++) {
            String nt = lines[j].trim();
            if (!nt.isEmpty() && !nt.startsWith("//") && !nt.startsWith("#")) {
                return nt;
            }
        }
        return "";
    }

    private static int countDelta(String s, char open, char close) {
        int d = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == open) d++;
            else if (s.charAt(i) == close) d--;
        }
        return d;
    }

    private static int countDeltaOutsideStrings(String s, char open, char close) {
        int d = 0;
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((inSingle || inDouble) && c == '\\') {
                i++;
                continue;
            }
            if (!inDouble && c == '\'') inSingle = !inSingle;
            else if (!inSingle && c == '"') inDouble = !inDouble;
            else if (!inSingle && !inDouble) {
                if (c == open) d++;
                else if (c == close) d--;
            }
        }
        return d;
    }

    private static int countParenDeltaOutsideStrings(String s, boolean hashComments) {
        return countDeltaOutsideStrings(hashComments ? stripHashComment(s) : stripTrailingLineComment(s), '(', ')')
                + countDeltaOutsideStrings(hashComments ? stripHashComment(s) : stripTrailingLineComment(s), '[', ']')
                + countDeltaOutsideStrings(hashComments ? stripHashComment(s) : stripTrailingLineComment(s), '{', '}');
    }

    private static String stripHashComment(String line) {
        boolean inStr = false;
        char quote = '\0';
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inStr) {
                if (c == '\\') i++;
                else if (c == quote) inStr = false;
            } else {
                if (c == '"' || c == '\'') {
                    inStr = true;
                    quote = c;
                } else if (c == '#') {
                    return line.substring(0, i);
                }
            }
        }
        return line;
    }

    private static String stripTrailingLineComment(String line) {
        boolean inStr = false;
        char quote = '\0';
        for (int i = 0; i < line.length() - 1; i++) {
            char c = line.charAt(i);
            if (inStr) {
                if (c == '\\') {
                    i++;
                } else if (c == quote) {
                    inStr = false;
                }
            } else {
                if (c == '"' || c == '\'') {
                    inStr = true;
                    quote = c;
                } else if (c == '/' && line.charAt(i + 1) == '/') {
                    return line.substring(0, i);
                }
            }
        }
        return line;
    }
}
