package com.rajkumar.codereditor.runner;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates Node.js web projects before running on Android:
 * supports Frontend apps (React, Vite, Tailwind, Next.js dev),
 * while clearly flagging Backend servers and Desktop-only C++ addons.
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

    private static final Map<String, String> BACKEND_PACKAGES = new LinkedHashMap<>();
    static {
        BACKEND_PACKAGES.put("express", "Node.js/Express backend servers are officially supported on Laptop/Desktop only");
        BACKEND_PACKAGES.put("mongoose", "MongoDB backend ODM requires a server environment (Laptop/Desktop only)");
        BACKEND_PACKAGES.put("fastify", "Fastify backend servers are officially supported on Laptop/Desktop only");
        BACKEND_PACKAGES.put("@nestjs/core", "NestJS backend servers are officially supported on Laptop/Desktop only");
        BACKEND_PACKAGES.put("koa", "Koa backend servers are officially supported on Laptop/Desktop only");
    }

    private static final Map<String, String> DESKTOP_ADDONS = new LinkedHashMap<>();
    static {
        DESKTOP_ADDONS.put("canvas", "Requires desktop C++ Cairo/Pango libraries via node-gyp");
        DESKTOP_ADDONS.put("sharp", "Requires desktop C++ libvips native binary");
        DESKTOP_ADDONS.put("bcrypt", "Requires C++ node-gyp compilation (desktop only)");
        DESKTOP_ADDONS.put("better-sqlite3", "Requires C++ SQLite native addon (desktop only)");
        DESKTOP_ADDONS.put("sqlite3", "Requires C++ SQLite native addon (desktop only)");
        DESKTOP_ADDONS.put("puppeteer", "Requires desktop Chromium browser binary");
        DESKTOP_ADDONS.put("playwright", "Requires desktop browser binaries");
        DESKTOP_ADDONS.put("electron", "Desktop Electron runtime is not supported on Android");
    }

    private FullStackCompatibilityHelper() {}

    /**
     * Checks a frontend project directory for backend servers or desktop-only packages.
     */
    public static ScanReport checkFrontendCompatibility(File projectDir) {
        List<Issue> issues = new ArrayList<>();
        Set<String> stackTags = new LinkedHashSet<>();
        int filesScanned = 0;

        if (projectDir != null && projectDir.exists()) {
            File pkgFile = new File(projectDir, "package.json");
            if (pkgFile.exists()) {
                filesScanned++;
                String pkgJson = readUtf8(pkgFile);
                if (pkgJson.contains("\"react\"")) stackTags.add("React");
                if (pkgJson.contains("\"vite\"")) stackTags.add("Vite");
                if (pkgJson.contains("\"next\"")) stackTags.add("Next.js");
                if (pkgJson.contains("\"tailwindcss\"")) stackTags.add("Tailwind");
                scanManifest("package.json", pkgJson, issues);
            }

            for (String serverEntry : new String[]{"server.js", "server.ts", "app.js", "backend/server.js", "server/server.js"}) {
                File f = new File(projectDir, serverEntry);
                if (f.exists()) {
                    filesScanned++;
                    issues.add(new Issue(
                            serverEntry, 1, serverEntry, serverEntry, "Backend Server",
                            "Backend server entry '" + serverEntry + "' is not supported on mobile (Frontend React/Vite only)"
                    ));
                }
            }
        }

        String stack = stackTags.isEmpty() ? "Frontend JS" : String.join(" + ", stackTags);
        return new ScanReport(filesScanned, stack, issues);
    }

    public static void scanManifest(String relPath, String pkgJson, List<Issue> issues) {
        if (pkgJson == null || pkgJson.isEmpty()) return;
        for (Map.Entry<String, String> e : BACKEND_PACKAGES.entrySet()) {
            Matcher m = Pattern.compile("\"" + Pattern.quote(e.getKey()) + "\"\\s*:\\s*\"[\\^~>=<0-9*lv]").matcher(pkgJson);
            if (m.find()) {
                issues.add(new Issue(relPath, lineNumberAt(pkgJson, m.start()), extractLineSnippet(pkgJson, m.start()), e.getKey(), "Backend Package", e.getValue()));
            }
        }
        for (Map.Entry<String, String> e : DESKTOP_ADDONS.entrySet()) {
            Matcher m = Pattern.compile("\"" + Pattern.quote(e.getKey()) + "\"\\s*:\\s*\"[\\^~>=<0-9*lv]").matcher(pkgJson);
            if (m.find()) {
                issues.add(new Issue(relPath, lineNumberAt(pkgJson, m.start()), extractLineSnippet(pkgJson, m.start()), e.getKey(), "Desktop-Only Package", e.getValue()));
            }
        }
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

    private static String readUtf8(File file) {
        try {
            if (file.length() > 2 * 1024 * 1024) return "";
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return "";
        }
    }
}
