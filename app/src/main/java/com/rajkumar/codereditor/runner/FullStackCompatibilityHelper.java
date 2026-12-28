package com.rajkumar.codereditor.runner;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deeply scans an entire Full-Stack Node.js project (manifests + source files)
 * before execution to detect desktop-only C++ native addons, browser binaries,
 * or OS-specific commands that cannot run on Android (aarch64), reporting the
 * exact file, line number, matched code/keyword snippet, and technical reason.
 */
public final class FullStackCompatibilityHelper {

    public static final class Issue {
        public final String filePath;
        public final int lineNumber;
        public final String matchedSnippet;
        public final String item;
        public final String category;
        public final String reason;

        public Issue(String filePath, int lineNumber, String matchedSnippet, String item, String category, String reason) {
            this.filePath = filePath;
            this.lineNumber = lineNumber;
            this.matchedSnippet = matchedSnippet;
            this.item = item;
            this.category = category;
            this.reason = reason;
        }
    }

    public static final class ScanReport {
        public final int filesScanned;
        public final String detectedStack;
        public final List<Issue> issues;

        public ScanReport(int filesScanned, String detectedStack, List<Issue> issues) {
            this.filesScanned = filesScanned;
            this.detectedStack = detectedStack;
            this.issues = issues;
        }

        public boolean isCompatible() {
            return issues.isEmpty();
        }
    }

    private static final Set<String> IGNORED_DIRS = new HashSet<>(Arrays.asList(
            "node_modules", ".git", "dist", "build", ".next", ".vite", "coverage"
    ));

    private static final Set<String> SOURCE_EXTS = new HashSet<>(Arrays.asList(
            ".js", ".jsx", ".ts", ".tsx", ".mjs", ".cjs"
    ));

    private static final Map<String, String> NATIVE_ADDONS = new LinkedHashMap<>();
    static {
        NATIVE_ADDONS.put("canvas", "Requires desktop C++ Cairo/Pango libraries via node-gyp (not available on Android)");
        NATIVE_ADDONS.put("sharp", "Requires desktop C++ libvips native binary");
        NATIVE_ADDONS.put("bcrypt", "Requires C++ node-gyp compilation (use pure-JS 'bcryptjs' for mobile)");
        NATIVE_ADDONS.put("better-sqlite3", "Requires C++ SQLite native addon via node-gyp");
        NATIVE_ADDONS.put("sqlite3", "Requires C++ SQLite native addon via node-gyp");
        NATIVE_ADDONS.put("node-sass", "Requires deprecated C++ LibSass native binary");
        NATIVE_ADDONS.put("@tensorflow/tfjs-node", "Requires desktop TensorFlow C++ shared library");
        NATIVE_ADDONS.put("ffi-napi", "Requires desktop C/C++ FFI native bindings");
        NATIVE_ADDONS.put("robotjs", "Requires desktop X11/Win32 GUI automation APIs");
        NATIVE_ADDONS.put("serialport", "Requires desktop hardware serial port native bindings");
        NATIVE_ADDONS.put("usb", "Requires desktop libusb native C bindings");
        NATIVE_ADDONS.put("node-pty", "Requires desktop PTY native C++ addon");
    }

    private static final Map<String, String> DESKTOP_RUNTIMES = new LinkedHashMap<>();
    static {
        DESKTOP_RUNTIMES.put("puppeteer", "Requires desktop Chromium browser binary");
        DESKTOP_RUNTIMES.put("playwright", "Requires desktop Chromium/Firefox/WebKit browser binaries");
        DESKTOP_RUNTIMES.put("electron", "Desktop Electron GUI runtime cannot run on Android");
        DESKTOP_RUNTIMES.put("selenium-webdriver", "Requires desktop WebDriver & browser binaries");
    }

    private static final Pattern WIN_START_PATTERN = Pattern.compile("\\bstart\\s+/B\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DESKTOP_BIN_PATTERN = Pattern.compile(
            "(?:exec|execSync|spawn|spawnSync)\\s*\\(\\s*['\"`](libreoffice|soffice|docker|powershell|cmd\\.exe|chromium)['\"`\\s]",
            Pattern.CASE_INSENSITIVE
    );

    private FullStackCompatibilityHelper() {}

    /**
     * Recursively scans all manifests and JS/TS source files under the given root directories.
     */
    public static ScanReport deepScanProject(File... roots) {
        List<Issue> issues = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        Set<String> stackTags = new LinkedHashSet<>();
        int[] fileCount = {0};

        if (roots != null) {
            Set<String> visitedDirs = new HashSet<>();
            for (File root : roots) {
                if (root == null || !root.exists()) continue;
                String canonical = root.getAbsolutePath();
                if (!visitedDirs.add(canonical)) continue;
                scanRecursive(root, root, issues, seenKeys, stackTags, fileCount, 0);
            }
        }

        String stack = stackTags.isEmpty() ? "Node.js" : String.join(" + ", stackTags);
        return new ScanReport(fileCount[0], stack, issues);
    }

    private static void scanRecursive(
            File baseRoot,
            File current,
            List<Issue> issues,
            Set<String> seenKeys,
            Set<String> stackTags,
            int[] fileCount,
            int depth
    ) {
        if (depth > 8 || current == null || !current.exists()) return;
        if (current.isDirectory()) {
            if (depth > 0 && IGNORED_DIRS.contains(current.getName().toLowerCase(Locale.ROOT))) {
                return;
            }
            File[] children = current.listFiles();
            if (children == null) return;
            for (File child : children) {
                scanRecursive(baseRoot, child, issues, seenKeys, stackTags, fileCount, depth + 1);
            }
            return;
        }

        String name = current.getName().toLowerCase(Locale.ROOT);
        String relPath = relativize(baseRoot, current);

        if ("package.json".equals(name)) {
            fileCount[0]++;
            String content = readUtf8(current);
            detectStack(content, stackTags);
            scanManifestContent(relPath, content, issues, seenKeys);
            return;
        }

        if ("package-lock.json".equals(name)) {
            fileCount[0]++;
            String content = readUtf8(current);
            scanManifestContent(relPath, content, issues, seenKeys);
            return;
        }

        for (String ext : SOURCE_EXTS) {
            if (name.endsWith(ext)) {
                fileCount[0]++;
                String content = readUtf8(current);
                scanSourceContent(relPath, content, issues, seenKeys);
                return;
            }
        }
    }

    private static void detectStack(String pkgJson, Set<String> stackTags) {
        if (pkgJson == null) return;
        if (pkgJson.contains("\"react\"")) stackTags.add("React");
        if (pkgJson.contains("\"vite\"")) stackTags.add("Vite");
        if (pkgJson.contains("\"next\"")) stackTags.add("Next.js");
        if (pkgJson.contains("\"express\"")) stackTags.add("Express");
        if (pkgJson.contains("\"mongoose\"")) stackTags.add("MongoDB");
    }

    /**
     * Scans package.json / package-lock.json text for desktop-only packages and Windows-only scripts.
     */
    public static void scanManifestContent(String relPath, String content, List<Issue> issues, Set<String> seenKeys) {
        if (content == null || content.isEmpty()) return;
        boolean isLockfile = relPath.endsWith("package-lock.json");
        for (Map.Entry<String, String> e : NATIVE_ADDONS.entrySet()) {
            String pkg = e.getKey();
            Matcher m = buildManifestMatcher(pkg, isLockfile, content);
            if (m.find()) {
                int line = lineNumberAt(content, m.start());
                String snippet = extractLineSnippet(content, m.start());
                addUniqueIssue(issues, seenKeys, new Issue(relPath, line, snippet, pkg, "Native C++ Addon", e.getValue()));
            }
        }
        for (Map.Entry<String, String> e : DESKTOP_RUNTIMES.entrySet()) {
            String pkg = e.getKey();
            Matcher m = buildManifestMatcher(pkg, isLockfile, content);
            if (m.find()) {
                int line = lineNumberAt(content, m.start());
                String snippet = extractLineSnippet(content, m.start());
                addUniqueIssue(issues, seenKeys, new Issue(relPath, line, snippet, pkg, "Desktop Browser / GUI", e.getValue()));
            }
        }
        if (relPath.endsWith("package.json")) {
            Matcher m = WIN_START_PATTERN.matcher(content);
            if (m.find()) {
                int line = lineNumberAt(content, m.start());
                String snippet = extractLineSnippet(content, m.start());
                addUniqueIssue(issues, seenKeys, new Issue(
                        relPath, line, snippet, "start /B", "Windows-Only Script",
                        "Uses Windows CMD 'start /B' syntax which is incompatible with Android Linux bash"
                ));
            }
        }
    }

    private static Matcher buildManifestMatcher(String pkg, boolean isLockfile, String content) {
        if (isLockfile) {
            return Pattern.compile("\"node_modules/" + Pattern.quote(pkg) + "\"\\s*:\\s*\\{").matcher(content);
        }
        return Pattern.compile("\"" + Pattern.quote(pkg) + "\"\\s*:\\s*\"[\\^~>=<0-9*lv]").matcher(content);
    }

    /**
     * Scans JS/TS source code for direct imports of desktop-only packages or desktop binary calls.
     */
    public static void scanSourceContent(String relPath, String content, List<Issue> issues, Set<String> seenKeys) {
        if (content == null || content.isEmpty()) return;
        for (Map.Entry<String, String> e : NATIVE_ADDONS.entrySet()) {
            String pkg = e.getKey();
            Matcher m = Pattern.compile("(?:require\\s*\\(\\s*['\"]|from\\s+['\"])" + Pattern.quote(pkg) + "['\"/]").matcher(content);
            if (m.find()) {
                int line = lineNumberAt(content, m.start());
                String snippet = extractLineSnippet(content, m.start());
                addUniqueIssue(issues, seenKeys, new Issue(relPath, line, snippet, pkg, "Native C++ Import", e.getValue()));
            }
        }
        for (Map.Entry<String, String> e : DESKTOP_RUNTIMES.entrySet()) {
            String pkg = e.getKey();
            Matcher m = Pattern.compile("(?:require\\s*\\(\\s*['\"]|from\\s+['\"])" + Pattern.quote(pkg) + "['\"/]").matcher(content);
            if (m.find()) {
                int line = lineNumberAt(content, m.start());
                String snippet = extractLineSnippet(content, m.start());
                addUniqueIssue(issues, seenKeys, new Issue(relPath, line, snippet, pkg, "Desktop Runtime Import", e.getValue()));
            }
        }
        Matcher binMatcher = DESKTOP_BIN_PATTERN.matcher(content);
        if (binMatcher.find()) {
            String bin = binMatcher.group(1);
            int line = lineNumberAt(content, binMatcher.start());
            String snippet = extractLineSnippet(content, binMatcher.start());
            addUniqueIssue(issues, seenKeys, new Issue(
                    relPath, line, snippet, bin, "Desktop System Binary",
                    "Invokes desktop binary '" + bin + "' via child_process (not available on Android)"
            ));
        }
    }

    /**
     * Backwards-compatible helper for unit tests checking raw package.json text.
     */
    public static List<Issue> scanPackageJsonContent(String pkgJson) {
        List<Issue> issues = new ArrayList<>();
        scanManifestContent("package.json", pkgJson, issues, new HashSet<>());
        return issues;
    }

    public static String extractDevScript(String pkgJson) {
        if (pkgJson == null || pkgJson.isEmpty()) return null;
        Matcher m = Pattern.compile("\"dev\"\\s*:\\s*\"([^\"]+)\"").matcher(pkgJson);
        return m.find() ? m.group(1).trim() : null;
    }

    /**
     * Resolves a safe Node start command that avoids .bin shebang permission issues for Vite/Next.
     */
    public static String resolveSafeStartCommand(File dir, String pkgJson) {
        String devScript = extractDevScript(pkgJson);
        if (devScript != null) {
            if (devScript.equals("vite") || devScript.startsWith("vite ")) {
                return "node ./node_modules/vite/bin/vite.js --port 3000 --host 127.0.0.1";
            }
            if (devScript.equals("next dev") || devScript.startsWith("next dev ")) {
                return "node ./node_modules/next/dist/bin/next dev -p 3000 -H 127.0.0.1";
            }
            return "npm run dev";
        }
        if (pkgJson != null && pkgJson.contains("\"start\"")) return "npm start";
        if (dir != null && new File(dir, "server.js").exists()) return "node server.js";
        if (dir != null && new File(dir, "index.js").exists()) return "node index.js";
        return "npm run dev";
    }

    private static int lineNumberAt(String text, int offset) {
        int line = 1;
        int limit = Math.min(offset, text.length());
        for (int i = 0; i < limit; i++) {
            if (text.charAt(i) == '\n') line++;
        }
        return line;
    }

    private static String extractLineSnippet(String text, int offset) {
        int start = text.lastIndexOf('\n', Math.max(0, offset - 1));
        start = (start < 0) ? 0 : start + 1;
        int end = text.indexOf('\n', offset);
        if (end < 0) end = text.length();
        String line = text.substring(start, end).trim();
        return line.length() > 80 ? line.substring(0, 77) + "..." : line;
    }

    private static void addUniqueIssue(List<Issue> issues, Set<String> seenKeys, Issue issue) {
        String key = issue.filePath + "::" + issue.item;
        if (seenKeys.add(key)) {
            issues.add(issue);
        }
    }

    private static String relativize(File baseRoot, File target) {
        try {
            String rel = baseRoot.toURI().relativize(target.toURI()).getPath();
            return (rel == null || rel.isEmpty()) ? target.getName() : rel;
        } catch (Exception ignored) {
            return target.getName();
        }
    }

    private static String readUtf8(File file) {
        try {
            if (file.length() > 2 * 1024 * 1024) return "";
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return "";
        }
    }
}
