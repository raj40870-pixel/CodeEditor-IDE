package com.rajkumar.codereditor.terminal;

import android.content.Context;
import android.system.Os;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class ToolchainInstaller {

    private static final String TAG = "ToolchainInstaller";
    private static final String GITHUB_RELEASE_BASE = "https://github.com/raj40870-pixel/library/releases/download/v1.3.1/";

    private static final Map<String, String> PACKAGE_TO_TARGET = new HashMap<>();
    private static final Map<String, String> TARGET_DISPLAY_NAMES = new HashMap<>();
    private static final Map<String, String> TARGET_SHA256 = new HashMap<>();

    static {
        // C & C++
        PACKAGE_TO_TARGET.put("clang", "c_cpp");
        PACKAGE_TO_TARGET.put("clang++", "c_cpp");
        PACKAGE_TO_TARGET.put("gcc", "c_cpp");
        PACKAGE_TO_TARGET.put("g++", "c_cpp");
        PACKAGE_TO_TARGET.put("c", "c_cpp");
        PACKAGE_TO_TARGET.put("cpp", "c_cpp");
        PACKAGE_TO_TARGET.put("c_cpp", "c_cpp");
        PACKAGE_TO_TARGET.put("make", "c_cpp");

        // Python
        PACKAGE_TO_TARGET.put("python", "python");
        PACKAGE_TO_TARGET.put("python3", "python");
        PACKAGE_TO_TARGET.put("py", "python");

        // Node.js / JavaScript / TypeScript
        PACKAGE_TO_TARGET.put("node", "nodejs");
        PACKAGE_TO_TARGET.put("nodejs", "nodejs");
        PACKAGE_TO_TARGET.put("npm", "nodejs");
        PACKAGE_TO_TARGET.put("js", "nodejs");
        PACKAGE_TO_TARGET.put("ts", "nodejs");

        // Java
        PACKAGE_TO_TARGET.put("java", "java");
        PACKAGE_TO_TARGET.put("jdk", "java");
        PACKAGE_TO_TARGET.put("openjdk", "java");
        PACKAGE_TO_TARGET.put("openjdk-17", "java");
        PACKAGE_TO_TARGET.put("openjdk-21", "java");
        PACKAGE_TO_TARGET.put("javac", "java");

        // Go
        PACKAGE_TO_TARGET.put("go", "go");
        PACKAGE_TO_TARGET.put("golang", "go");

        // Rust
        PACKAGE_TO_TARGET.put("rust", "rust");
        PACKAGE_TO_TARGET.put("rustc", "rust");
        PACKAGE_TO_TARGET.put("cargo", "rust");

        // Kotlin
        PACKAGE_TO_TARGET.put("kotlin", "kotlin");
        PACKAGE_TO_TARGET.put("kotlinc", "kotlin");

        // C#
        PACKAGE_TO_TARGET.put("csharp", "csharp");
        PACKAGE_TO_TARGET.put("mono", "csharp");
        PACKAGE_TO_TARGET.put("cs", "csharp");
        PACKAGE_TO_TARGET.put("mcs", "csharp");

        // PHP
        PACKAGE_TO_TARGET.put("php", "php");
        PACKAGE_TO_TARGET.put("php8", "php");

        // Ruby
        PACKAGE_TO_TARGET.put("ruby", "ruby");
        PACKAGE_TO_TARGET.put("gem", "ruby");

        // Lua
        PACKAGE_TO_TARGET.put("lua", "lua");
        PACKAGE_TO_TARGET.put("lua54", "lua");

        // SQL & Databases
        PACKAGE_TO_TARGET.put("sql", "sqlite");
        PACKAGE_TO_TARGET.put("sqlite", "sqlite");
        PACKAGE_TO_TARGET.put("sqlite3", "sqlite");
        PACKAGE_TO_TARGET.put("postgres", "postgresql");
        PACKAGE_TO_TARGET.put("postgresql", "postgresql");
        PACKAGE_TO_TARGET.put("psql", "postgresql");
        PACKAGE_TO_TARGET.put("mariadb", "mariadb");
        PACKAGE_TO_TARGET.put("mysql", "mariadb");

        // Git & Tools
        PACKAGE_TO_TARGET.put("git", "git");
        PACKAGE_TO_TARGET.put("gawk", "gawk");
        PACKAGE_TO_TARGET.put("awk", "gawk");
        PACKAGE_TO_TARGET.put("bc", "gawk");

        // Additional Termux Languages
        PACKAGE_TO_TARGET.put("perl", "perl");
        PACKAGE_TO_TARGET.put("pl", "perl");
        PACKAGE_TO_TARGET.put("dart", "dart");
        PACKAGE_TO_TARGET.put("zig", "zig");
        PACKAGE_TO_TARGET.put("prolog", "prolog");
        PACKAGE_TO_TARGET.put("swipl", "prolog");
        PACKAGE_TO_TARGET.put("swi-prolog", "prolog");
        PACKAGE_TO_TARGET.put("nasm", "nasm");
        PACKAGE_TO_TARGET.put("asm", "nasm");
        PACKAGE_TO_TARGET.put("tcl", "tcl");
        PACKAGE_TO_TARGET.put("tclsh", "tcl");
        PACKAGE_TO_TARGET.put("deno", "deno");
        PACKAGE_TO_TARGET.put("bun", "bun");
        PACKAGE_TO_TARGET.put("elixir", "elixir");
        PACKAGE_TO_TARGET.put("erlang", "elixir");
        PACKAGE_TO_TARGET.put("erl", "elixir");
        PACKAGE_TO_TARGET.put("groovy", "groovy");
        PACKAGE_TO_TARGET.put("racket", "racket");
        PACKAGE_TO_TARGET.put("nim", "nim");
        PACKAGE_TO_TARGET.put("crystal", "crystal");
        PACKAGE_TO_TARGET.put("fortran", "fortran");
        PACKAGE_TO_TARGET.put("lfortran", "fortran");
        PACKAGE_TO_TARGET.put("swift", "swift");
        PACKAGE_TO_TARGET.put("swiftc", "swift");
        PACKAGE_TO_TARGET.put("d", "ldc");
        PACKAGE_TO_TARGET.put("ldc", "ldc");
        PACKAGE_TO_TARGET.put("ldc2", "ldc");
        PACKAGE_TO_TARGET.put("scala", "scala");
        PACKAGE_TO_TARGET.put("scalac", "scala");
        PACKAGE_TO_TARGET.put("gleam", "gleam");
        PACKAGE_TO_TARGET.put("vala", "valac");
        PACKAGE_TO_TARGET.put("valac", "valac");
        PACKAGE_TO_TARGET.put("cobol", "gnucobol");
        PACKAGE_TO_TARGET.put("gnucobol", "gnucobol");
        PACKAGE_TO_TARGET.put("cobc", "gnucobol");
        PACKAGE_TO_TARGET.put("guile", "guile");
        PACKAGE_TO_TARGET.put("scheme", "guile");
        PACKAGE_TO_TARGET.put("lisp", "sbcl");
        PACKAGE_TO_TARGET.put("sbcl", "sbcl");
        PACKAGE_TO_TARGET.put("forth", "gforth");
        PACKAGE_TO_TARGET.put("gforth", "gforth");
        PACKAGE_TO_TARGET.put("powershell", "powershell");
        PACKAGE_TO_TARGET.put("pwsh", "powershell");
        PACKAGE_TO_TARGET.put("zsh", "zsh");
        PACKAGE_TO_TARGET.put("fish", "fish");
        PACKAGE_TO_TARGET.put("octave", "octave");
        PACKAGE_TO_TARGET.put("octave-cli", "octave");

        // Display names
        TARGET_DISPLAY_NAMES.put("c_cpp", "Clang & GCC (C/C++)");
        TARGET_DISPLAY_NAMES.put("python", "Python 3.14 Runtime");
        TARGET_DISPLAY_NAMES.put("nodejs", "Node.js & NPM");
        TARGET_DISPLAY_NAMES.put("java", "OpenJDK 21 (Java)");
        TARGET_DISPLAY_NAMES.put("go", "Go (Golang)");
        TARGET_DISPLAY_NAMES.put("rust", "Rust & Cargo");
        TARGET_DISPLAY_NAMES.put("kotlin", "Kotlin Compiler");
        TARGET_DISPLAY_NAMES.put("csharp", "C# Mono Compiler");
        TARGET_DISPLAY_NAMES.put("php", "PHP Interpreter");
        TARGET_DISPLAY_NAMES.put("ruby", "Ruby Interpreter");
        TARGET_DISPLAY_NAMES.put("lua", "Lua Interpreter");
        TARGET_DISPLAY_NAMES.put("sqlite", "SQLite 3 SQL Engine");
        TARGET_DISPLAY_NAMES.put("postgresql", "PostgreSQL 18 (psql)");
        TARGET_DISPLAY_NAMES.put("mariadb", "MariaDB / MySQL (SQL)");
        TARGET_DISPLAY_NAMES.put("git", "Git CLI (GitHub)");
        TARGET_DISPLAY_NAMES.put("perl", "Perl 5 Interpreter");
        TARGET_DISPLAY_NAMES.put("dart", "Google Dart SDK");
        TARGET_DISPLAY_NAMES.put("zig", "Zig Compiler");
        TARGET_DISPLAY_NAMES.put("prolog", "SWI-Prolog");
        TARGET_DISPLAY_NAMES.put("nasm", "NASM Assembler");
        TARGET_DISPLAY_NAMES.put("tcl", "Tcl 9.1 Scripting");
        TARGET_DISPLAY_NAMES.put("deno", "Deno (TypeScript & JS)");
        TARGET_DISPLAY_NAMES.put("bun", "Bun (TS / JS Runtime)");
        TARGET_DISPLAY_NAMES.put("elixir", "Elixir & Erlang/OTP");
        TARGET_DISPLAY_NAMES.put("groovy", "Apache Groovy (JVM)");
        TARGET_DISPLAY_NAMES.put("racket", "Racket (Lisp/Scheme)");
        TARGET_DISPLAY_NAMES.put("nim", "Nim Compiler");
        TARGET_DISPLAY_NAMES.put("crystal", "Crystal Compiler");
        TARGET_DISPLAY_NAMES.put("fortran", "LFortran Compiler");
        TARGET_DISPLAY_NAMES.put("gawk", "GNU AWK & BC");
        TARGET_DISPLAY_NAMES.put("swift", "Swift Compiler");
        TARGET_DISPLAY_NAMES.put("ldc", "D Language (LDC)");
        TARGET_DISPLAY_NAMES.put("scala", "Scala (JVM)");
        TARGET_DISPLAY_NAMES.put("gleam", "Gleam Compiler");
        TARGET_DISPLAY_NAMES.put("valac", "Vala Compiler");
        TARGET_DISPLAY_NAMES.put("gnucobol", "GnuCOBOL Compiler");
        TARGET_DISPLAY_NAMES.put("guile", "GNU Guile (Scheme)");
        TARGET_DISPLAY_NAMES.put("sbcl", "Common Lisp (SBCL)");
        TARGET_DISPLAY_NAMES.put("gforth", "Gforth (Forth)");
        TARGET_DISPLAY_NAMES.put("powershell", "PowerShell (pwsh)");
        TARGET_DISPLAY_NAMES.put("zsh", "Zsh Shell");
        TARGET_DISPLAY_NAMES.put("fish", "Fish Shell");
        TARGET_DISPLAY_NAMES.put("octave", "GNU Octave (Scientific)");

        TARGET_SHA256.put("csharp", "c924a246495b94d50e3ba4ffa53f398d7e35ae8ad46fd42d9c2134cf0c7c2db9");
        TARGET_SHA256.put("c_cpp", "08f1140dbf605f77be5125c6b9012dd40b9ff99f0f766d82413176885f03aed6");
        TARGET_SHA256.put("go", "7e160720732d5263e99ee34f1a398300f87672e4f8fad09e15edf3ef277ba255");
        TARGET_SHA256.put("java", "12383d6f911f47fc55472412f58f6458236bb67a344186cbf6c2a6cc70a78e6c");
        TARGET_SHA256.put("kotlin", "ceb43fcb95a2672beaeb088fdbfee2c59bf4e24140d7c3e6d42b4d58dccd1af7");
        TARGET_SHA256.put("lua", "d31346606c0a06c3c4dab870b74d722081147ddef3751d93ee84148e80f392a2");
        TARGET_SHA256.put("nodejs", "36d318500bce1be9d5048851d642755f09bea16d20ce4aa66bd3dbcebfc3fa58");
        TARGET_SHA256.put("php", "a0b09ffac8b2928c53dc935f077d8a0a48badcbc41d99f392c23e0af939a0fe4");
        TARGET_SHA256.put("python", "530aea72801e0f11bd4b8a810f537e1cc50827ca115bbeb0720009777cf1fe6a");
        TARGET_SHA256.put("ruby", "7d73424ae0bd7848ab554340d264f96b7f4062ba4e811f15f46d77affaf88dac");
        TARGET_SHA256.put("rust", "05df11c9f8239bac001caa073bfb5150b8037cf18f3a74a03382598122a2cc62");
        TARGET_SHA256.put("git", "8f7e5c1f78eecffb57c29cbb49cb19db08a81785f4e7ee9dde559e140acbdb49");
        TARGET_SHA256.put("perl", "d0a884c2dd0c020fd0c6e26edad0671c57f9e86137ca499c424d7681ae2425b4");
        TARGET_SHA256.put("dart", "f6ea2b1de260a1ef4c336bbce8905484d34e90866726fc27584e18ed9123c6df");
        TARGET_SHA256.put("zig", "d3a26021c58ae52f5bb22f08986d92992e87e38e76d7e08d452e2e058006fb07");
        TARGET_SHA256.put("prolog", "b77acb99e572073136920e2bf27800c1b84d600ee21377697b11aff362779882");
        TARGET_SHA256.put("nasm", "b6cecca2b2e9b56a77989fd202f552a88c420c6b754b612774d14ce9953372e9");
        TARGET_SHA256.put("tcl", "358ad4f0e45a162de08cdd919093bde2b56e102b65f0e5176bc94f4613e77dbf");
        TARGET_SHA256.put("deno", "c5d257bd07717dc1a0c5c47124a3ac29f42de5370d9d7ecbad869825169a2bb5");
        TARGET_SHA256.put("bun", "2ebfc16c27d946f6f06894f9c57f710b2eaed0846fef36a5417c8a6f2edaf734");
        TARGET_SHA256.put("elixir", "bb1a0b77945032dfc1a88dbe54d1c73a894560a028f9100fbac55abc5a840a51");
        TARGET_SHA256.put("groovy", "36808470f4c12d92998bd064ac6b3d0dc40726301cbba906d0c132c268eee8b6");
        TARGET_SHA256.put("racket", "986e5301c428842f23f4044b780afacbd5396a9570017edc5bea5795b485434e");
        TARGET_SHA256.put("nim", "b9784c280ca50ea4bab29cbea692e1ad698f59a49895339dd5065dc1d2745214");
        TARGET_SHA256.put("crystal", "754e9b98af123f023c6c6437e013ece24d6b13e596ec7fc49e7fca3631b514eb");
        TARGET_SHA256.put("fortran", "3528b71acc07787dcb628e3ff36bbbf4e08eaf8616d2502dce75d189c1b199d3");
        TARGET_SHA256.put("gawk", "5162e8edc325e5ee1324eda10b8d57d5df6c90a7aaeaf9ee49135e5bf7d0efb0");
        TARGET_SHA256.put("swift", "c25963da8da3e870a93981b152bd349c85282bb82dab79e166b728c444fb83bf");
        TARGET_SHA256.put("ldc", "611d071f43370f0b210f1ba1d37b2ac14448d12935ed63ebd0e17e385d8e037c");
        TARGET_SHA256.put("scala", "169956d8e05cac135f2ff8a0ef2e48e9f2e5201d762212bbd0ca18d71d03f642");
        TARGET_SHA256.put("gleam", "4330560a699ef3004b9c82fbf167c146c24dcfd329b0c70a143ccf9e15679b85");
        TARGET_SHA256.put("valac", "24c3e538e40cdb4fd262870f60cb844458f4435eb76bd6949ef4e5108932b948");
        TARGET_SHA256.put("gnucobol", "97bf3cd5dc1daed5849cf4d6cab3cb7dfe1d21580db4bb6482aaa1b1a2fdb6a4");
        TARGET_SHA256.put("guile", "d5d15c2aaa1c5c2eb68463a6d841357cce3b3c0b4626322d80c5ed3c60f3531a");
        TARGET_SHA256.put("sbcl", "d5c759ffb6180e99327aa82964286df892fbd9dd06c54ec1557db1723042ba47");
        TARGET_SHA256.put("gforth", "8a0fab18cebe9060d912a0d45fe4a7acdee4373fcb9b55774a342624207e0911");
        TARGET_SHA256.put("powershell", "dfa53f8177a1b0d88828b148c3c85216de3fa80b0876d5bbb0c82650486027fc");
        TARGET_SHA256.put("zsh", "ada0e45bc188ebd3f495b3c792b548ee7bcc2d5d0df6487ef4ef27e1cc4be8a7");
        TARGET_SHA256.put("fish", "1c8e5afac48741aa54413ee6be3e5ef3790e256e728645f445698ad6b6448724");
        TARGET_SHA256.put("octave", "3976ad90736837815a52c88f8d06817b33a8fe546f818aeb81a308f31ff5c3ff");
    }

    public interface InstallCallback {
        void onProgress(String status, int percentage);
        void onSuccess(String target, String displayName);
        void onError(String target, String error);
    }

    public static String normalizeTarget(String inputPkg) {
        if (inputPkg == null) return null;
        String key = inputPkg.trim().toLowerCase(Locale.ROOT);
        if (PACKAGE_TO_TARGET.containsKey(key)) {
            return PACKAGE_TO_TARGET.get(key);
        }
        return TARGET_DISPLAY_NAMES.containsKey(key) ? key : null;
    }

    public static String getDisplayName(String target) {
        String norm = normalizeTarget(target);
        if (TARGET_DISPLAY_NAMES.containsKey(norm)) {
            return TARGET_DISPLAY_NAMES.get(norm);
        }
        return target == null || target.trim().isEmpty() ? "Unknown package" : target;
    }

    private static final Map<String, String[]> TARGET_CHECK_BINS = new HashMap<>();
    static {
        TARGET_CHECK_BINS.put("c_cpp", new String[]{"clang", "gcc"});
        TARGET_CHECK_BINS.put("python", new String[]{"python", "python3"});
        TARGET_CHECK_BINS.put("nodejs", new String[]{"node"});
        TARGET_CHECK_BINS.put("java", new String[]{"javac", "java"});
        TARGET_CHECK_BINS.put("go", new String[]{"go"});
        TARGET_CHECK_BINS.put("rust", new String[]{"rustc"});
        TARGET_CHECK_BINS.put("kotlin", new String[]{"kotlinc"});
        TARGET_CHECK_BINS.put("csharp", new String[]{"mono", "mcs"});
        TARGET_CHECK_BINS.put("php", new String[]{"php"});
        TARGET_CHECK_BINS.put("ruby", new String[]{"ruby"});
        TARGET_CHECK_BINS.put("lua", new String[]{"lua", "lua5.4"});
        TARGET_CHECK_BINS.put("sqlite", new String[]{"sqlite3"});
        TARGET_CHECK_BINS.put("postgresql", new String[]{"psql"});
        TARGET_CHECK_BINS.put("mariadb", new String[]{"mariadb", "mysql"});
        TARGET_CHECK_BINS.put("git", new String[]{"git"});
        TARGET_CHECK_BINS.put("perl", new String[]{"perl"});
        TARGET_CHECK_BINS.put("dart", new String[]{"dart"});
        TARGET_CHECK_BINS.put("zig", new String[]{"zig"});
        TARGET_CHECK_BINS.put("prolog", new String[]{"swipl"});
        TARGET_CHECK_BINS.put("nasm", new String[]{"nasm"});
        TARGET_CHECK_BINS.put("tcl", new String[]{"tclsh", "tclsh9.1"});
        TARGET_CHECK_BINS.put("deno", new String[]{"deno"});
        TARGET_CHECK_BINS.put("bun", new String[]{"bun"});
        TARGET_CHECK_BINS.put("elixir", new String[]{"elixir", "erl"});
        TARGET_CHECK_BINS.put("groovy", new String[]{"groovy"});
        TARGET_CHECK_BINS.put("racket", new String[]{"racket"});
        TARGET_CHECK_BINS.put("nim", new String[]{"nim"});
        TARGET_CHECK_BINS.put("crystal", new String[]{"crystal"});
        TARGET_CHECK_BINS.put("fortran", new String[]{"lfortran"});
        TARGET_CHECK_BINS.put("gawk", new String[]{"gawk", "bc"});
        TARGET_CHECK_BINS.put("swift", new String[]{"swiftc", "swift-driver"});
        TARGET_CHECK_BINS.put("ldc", new String[]{"ldc2"});
        TARGET_CHECK_BINS.put("scala", new String[]{"scala", "scalac"});
        TARGET_CHECK_BINS.put("gleam", new String[]{"gleam"});
        TARGET_CHECK_BINS.put("valac", new String[]{"valac", "valac-0.56"});
        TARGET_CHECK_BINS.put("gnucobol", new String[]{"cobc"});
        TARGET_CHECK_BINS.put("guile", new String[]{"guile"});
        TARGET_CHECK_BINS.put("sbcl", new String[]{"sbcl"});
        TARGET_CHECK_BINS.put("gforth", new String[]{"gforth", "gforth-0.7.3"});
        TARGET_CHECK_BINS.put("powershell", new String[]{"pwsh"});
        TARGET_CHECK_BINS.put("zsh", new String[]{"zsh"});
        TARGET_CHECK_BINS.put("fish", new String[]{"fish"});
        TARGET_CHECK_BINS.put("octave", new String[]{"octave-cli", "octave-cli-11.3.0", "octave"});
    }

    public static boolean isToolchainInstalled(Context context, String pkgOrTarget) {
        String target = normalizeTarget(pkgOrTarget);
        if (target == null) return false;
        File usrDir = new File(context.getFilesDir(), "usr");
        File usrBin = new File(usrDir, "bin");
        String[] bins = TARGET_CHECK_BINS.get(target);
        if (bins != null) {
            for (String bin : bins) {
                if (isExecutable(new File(usrBin, bin))) return true;
            }
        }
        // Fallback checks for toolchains whose binaries live under usr/opt or usr/lib
        if ("groovy".equals(target) && isExecutable(new File(usrDir, "opt/groovy/bin/groovy"))) return true;
        if ("scala".equals(target) && isExecutable(new File(usrDir, "opt/scala/bin/scala"))) return true;
        if ("zig".equals(target) && isExecutable(new File(usrDir, "lib/zig/zig"))) return true;
        if ("nim".equals(target) && isExecutable(new File(usrDir, "lib/nim/bin/nim"))) return true;
        if ("dart".equals(target) && isExecutable(new File(usrDir, "lib/dart-sdk/bin/dart"))) return true;
        if ("elixir".equals(target) && isExecutable(new File(usrDir, "lib/erlang/bin/erl"))) return true;
        File manifest = new File(usrDir, "var/manifests/" + target + ".txt");
        return manifest.exists() && manifest.length() > 0;
    }

    private static boolean isExecutable(File file) {
        if (file == null) return false;
        try {
            return file.exists() && (file.isFile() || java.nio.file.Files.isSymbolicLink(file.toPath()));
        } catch (Exception e) {
            return file.exists();
        }
    }

    public static void install(Context context, String pkgOrTarget, InstallCallback callback) {
        final String target = normalizeTarget(pkgOrTarget);
        if (target == null) {
            callback.onError(pkgOrTarget, "Unsupported package. Use a supported compiler/runtime package name.");
            return;
        }
        final String displayName = getDisplayName(target);

        new Thread(() -> {
            File cacheDir = context.getCacheDir();
            File tempZip = new File(cacheDir, target + ".zip");
            File filesDir = context.getFilesDir();
            File usrDir = new File(filesDir, "usr");

            try {
                if (!usrDir.exists() && !usrDir.mkdirs()) {
                    throw new IOException("Unable to create the Linux library directory.");
                }
                String downloadUrl = GITHUB_RELEASE_BASE + target + ".zip";
                Log.d(TAG, "Downloading toolchain from: " + downloadUrl);

                int maxRetries = 5;
                int attempt = 0;
                boolean downloadSuccess = false;
                long totalSize = -1;

                while (attempt < maxRetries && !downloadSuccess) {
                    attempt++;
                    HttpURLConnection conn = null;
                    InputStream in = null;
                    OutputStream out = null;
                    try {
                        long existingLength = (tempZip.exists()) ? tempZip.length() : 0;
                        if (existingLength > 0) {
                            callback.onProgress("Resuming download for " + displayName + "...", 5);
                        } else {
                            callback.onProgress("Connecting to GitHub CDN for " + displayName + "...", 5);
                        }

                        URL currentUrl = new URL(downloadUrl);
                        int redirects = 0;
                        int responseCode = -1;

                        while (redirects < 6) {
                            conn = (HttpURLConnection) currentUrl.openConnection();
                            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android; CodeEditor)");
                            conn.setInstanceFollowRedirects(true);
                            conn.setConnectTimeout(45000);
                            conn.setReadTimeout(120000);

                            if (existingLength > 0) {
                                conn.setRequestProperty("Range", "bytes=" + existingLength + "-");
                            }

                            responseCode = conn.getResponseCode();
                            if (responseCode == HttpURLConnection.HTTP_MOVED_TEMP
                                    || responseCode == HttpURLConnection.HTTP_MOVED_PERM
                                    || responseCode == 307
                                    || responseCode == 308) {
                                String redirect = conn.getHeaderField("Location");
                                if (redirect != null) {
                                    conn.disconnect();
                                    currentUrl = new URL(redirect);
                                    redirects++;
                                    continue;
                                }
                            }
                            break;
                        }

                        boolean append = false;
                        long totalDownloaded = 0;

                        if (responseCode == 206) {
                            append = true;
                            totalDownloaded = existingLength;
                            long lengthRemaining = conn.getContentLengthLong();
                            if (lengthRemaining > 0) {
                                totalSize = existingLength + lengthRemaining;
                            }
                        } else if (responseCode == HttpURLConnection.HTTP_OK) {
                            append = false;
                            totalDownloaded = 0;
                            totalSize = conn.getContentLengthLong();
                        } else if (responseCode == 416) {
                            if (existingLength > 0 && hasExpectedSha256(tempZip, target)) {
                                downloadSuccess = true;
                                break;
                            }
                            if (tempZip.exists() && !tempZip.delete()) {
                                throw new IOException("Unable to discard the incomplete package download.");
                            }
                            continue;
                        } else {
                            throw new IOException("Server returned HTTP " + responseCode + " for " + downloadUrl);
                        }

                        String contentRange = conn.getHeaderField("Content-Range");
                        if (responseCode == 206
                                && (existingLength == 0
                                || contentRange == null
                                || !contentRange.startsWith("bytes " + existingLength + "-"))) {
                            if (tempZip.exists() && !tempZip.delete()) {
                                throw new IOException("The server returned an invalid partial package download.");
                            }
                            throw new IOException("The server returned an invalid partial package download.");
                        }

                        if (totalSize > 0) {
                            long remainingBytes = Math.max(0L, totalSize - totalDownloaded);
                            long requiredBytes = (long) (remainingBytes + (totalSize * 1.5));
                            long availableBytes = context.getFilesDir().getUsableSpace();
                            if (availableBytes > 0 && availableBytes < requiredBytes) {
                                if (tempZip.exists()) {
                                    tempZip.delete();
                                }
                                long needMb = Math.max(1L, requiredBytes / (1024L * 1024L));
                                throw new IOException("Not enough free storage: need ~" + needMb + " MB free.");
                            }
                        }

                        in = conn.getInputStream();
                        out = new FileOutputStream(tempZip, append);

                        byte[] buffer = new byte[32768];
                        int read;
                        int lastPercent = -1;

                        while ((read = in.read(buffer)) != -1) {
                            out.write(buffer, 0, read);
                            totalDownloaded += read;
                            if (totalSize > 0) {
                                int percent = 5 + (int) ((totalDownloaded * 60) / totalSize);
                                if (percent != lastPercent) {
                                    lastPercent = percent;
                                    long dlMB = totalDownloaded / (1024 * 1024);
                                    long totMB = totalSize / (1024 * 1024);
                                    callback.onProgress("Downloading " + target + ".zip (" + dlMB + "MB / " + totMB + "MB)...", percent);
                                }
                            }
                        }

                        out.flush();
                        downloadSuccess = true;

                    } catch (IOException e) {
                        Log.w(TAG, "Download attempt " + attempt + " failed: " + e.getMessage() + ". Retrying...");
                        if (attempt >= maxRetries) {
                            throw e;
                        }
                        try {
                            Thread.sleep(2000);
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Package installation was interrupted.", interrupted);
                        }
                    } finally {
                        if (in != null) try { in.close(); } catch (Exception ignored) {}
                        if (out != null) try { out.close(); } catch (Exception ignored) {}
                        if (conn != null) try { conn.disconnect(); } catch (Exception ignored) {}
                    }
                }

                if (!downloadSuccess) {
                    throw new IOException("The package download did not complete.");
                }
                if (!hasExpectedSha256(tempZip, target)) {
                    if (!tempZip.delete() && tempZip.exists()) {
                        Log.w(TAG, "Could not delete the package with an invalid checksum: " + tempZip);
                    }
                    throw new IOException("The downloaded package failed its SHA-256 integrity check.");
                }

                callback.onProgress("Extracting " + displayName + " into Linux environment...", 68);
                List<String> extractedFiles = new ArrayList<>();
                extractZip(tempZip, usrDir, callback, extractedFiles);
                saveInstallManifest(usrDir, target, extractedFiles);

                callback.onProgress("Configuring permissions and dynamic linker symlinks...", 92);
                if (!processSymlinks(usrDir)) {
                    throw new IOException("Could not configure the compiler package's symbolic links.");
                }
                makeExecutables(new File(usrDir, "bin"));
                makeExecutables(new File(usrDir, "libexec"));
                makeExecutables(new File(usrDir, "opt"));
                makeLibBinExecutables(new File(usrDir, "lib"));
                TermuxEnvironment.ensureEssentialLibraries(usrDir);

                // On Android 10+ (targetSdk 34), ensure binaries have proper exec flags
                // and LD_LIBRARY_PATH will find shared libraries
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    Log.d(TAG, "Android 10+ detected: applying additional exec permissions for targetSdk 34 compatibility");
                    File binDirCheck = new File(usrDir, "bin");
                    if (binDirCheck.exists()) {
                        File[] binFiles = binDirCheck.listFiles();
                        if (binFiles != null) {
                            for (File bf : binFiles) {
                                if (bf.isFile()) {
                                    bf.setExecutable(true, false);
                                    bf.setReadable(true, false);
                                    bf.setWritable(true, false);
                                    try {
                                        Os.chmod(bf.getAbsolutePath(), 0755);
                                    } catch (Exception ignored) {}
                                }
                            }
                        }
                    }
                }

                if (!isToolchainInstalled(context, target)) {
                    throw new IOException("Installation finished, but the " + displayName
                            + " executable was not found or is not executable.");
                }

                if (tempZip.exists()) {
                    tempZip.delete();
                }

                callback.onProgress("Library is installed successfully!", 100);
                callback.onSuccess(target, displayName);

            } catch (Exception e) {
                Log.e(TAG, "Installation failed for " + target, e);
                if (tempZip.exists()) tempZip.delete();
                callback.onError(target, e.getMessage() != null ? e.getMessage() : "Unknown installation error");
            }
        }).start();
    }

    private static void saveInstallManifest(File usrDir, String target, List<String> entries) {
        if (entries == null || entries.isEmpty()) return;
        try {
            File manifestDir = new File(usrDir, "var/manifests");
            if (!manifestDir.exists()) manifestDir.mkdirs();
            File manifestFile = new File(manifestDir, target + ".txt");
            try (FileWriter fw = new FileWriter(manifestFile, false)) {
                for (String e : entries) {
                    fw.write(e);
                    fw.write('\n');
                }
            }
        } catch (Exception ignored) {}
    }

    /**
     * Safely uninstalls a previously installed toolchain using its recorded file manifest
     * while preserving any files shared with other installed toolchains.
     */
    public static String uninstallToolchain(Context context, String packageOrTarget) {
        if (context == null) return "Invalid context";
        String target = normalizeTarget(packageOrTarget);
        if (target == null) return "Unknown package: " + packageOrTarget;

        File usrDir = new File(context.getFilesDir(), "usr");
        File manifestDir = new File(usrDir, "var/manifests");
        File manifestFile = new File(manifestDir, target + ".txt");

        Set<String> protectedPaths = new HashSet<>();
        protectedPaths.add("bin/bash");
        protectedPaths.add("bin/sh");
        protectedPaths.add("lib/libtermux-exec.so");

        File[] allManifests = manifestDir.listFiles();
        if (allManifests != null) {
            for (File mf : allManifests) {
                if (mf.isFile() && mf.getName().endsWith(".txt") && !mf.getName().equals(target + ".txt")) {
                    try (BufferedReader br = new BufferedReader(new FileReader(mf))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            String trimmed = line.trim();
                            if (!trimmed.isEmpty()) protectedPaths.add(trimmed);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        int removed = 0;
        if (manifestFile.exists()) {
            try (BufferedReader br = new BufferedReader(new FileReader(manifestFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String rel = line.trim();
                    if (rel.isEmpty() || protectedPaths.contains(rel)) continue;
                    try {
                        File f = resolveArchiveEntry(usrDir, rel);
                        if (f.exists() || isSymlink(f)) {
                            try { Os.remove(f.getAbsolutePath()); } catch (Exception ignored) {}
                            if (f.exists()) f.delete();
                            removed++;
                        }
                    } catch (Exception ignored) {}
                }
            } catch (Exception ignored) {}
            manifestFile.delete();
        } else {
            // Fallback: remove primary check binaries only if no manifest was recorded
            String[] bins = TARGET_CHECK_BINS.get(target);
            if (bins != null) {
                File binDir = new File(usrDir, "bin");
                for (String b : bins) {
                    File bf = new File(binDir, b);
                    if (bf.exists()) {
                        try { Os.remove(bf.getAbsolutePath()); } catch (Exception ignored) {}
                        if (bf.exists()) bf.delete();
                        removed++;
                    }
                }
            }
        }
        return "Uninstalled " + getDisplayName(target) + " (" + removed + " files removed, shared libraries preserved).";
    }

    private static boolean isSymlink(File file) {
        try {
            return Os.lstat(file.getAbsolutePath()) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static void extractZip(File zipFile, File targetDir, InstallCallback callback, List<String> recordedFiles) throws IOException {
        // Clean up any legacy backslash files in usr/
        File[] rootFiles = targetDir.listFiles();
        if (rootFiles != null) {
            for (File f : rootFiles) {
                if (f.isFile() && f.getName().contains("\\")) {
                    f.delete();
                }
            }
        }

        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            byte[] buffer = new byte[32768];
            int count = 0;

            while ((entry = zis.getNextEntry()) != null) {
                File destination = resolveArchiveEntry(targetDir, entry.getName());
                if (entry.isDirectory()) {
                    if (!destination.isDirectory()) {
                        try { Os.remove(destination.getAbsolutePath()); } catch (Exception ignored) {}
                        try { destination.delete(); } catch (Exception ignored) {}
                    }
                    destination.mkdirs();
                } else {
                    if (recordedFiles != null && !"SYMLINKS.txt".equals(entry.getName())) {
                        recordedFiles.add(entry.getName().replace('\\', '/'));
                    }
                    File parent = destination.getParentFile();
                    if (parent != null) {
                        if (!parent.isDirectory()) {
                            try { Os.remove(parent.getAbsolutePath()); } catch (Exception ignored) {}
                            try { parent.delete(); } catch (Exception ignored) {}
                        }
                        if (!parent.isDirectory()) {
                            if (!parent.mkdirs()) {
                                throw new IOException("Unable to create package directory: " + parent);
                            }
                        }
                    }

                    // Crucial: remove existing file or broken symlink before writing
                    try {
                        Os.remove(destination.getAbsolutePath());
                    } catch (Exception ignored) {}
                    try {
                        destination.delete();
                    } catch (Exception ignored) {}

                    try (FileOutputStream fos = new FileOutputStream(destination)) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }
                }
                zis.closeEntry();
                count++;
                if (count % 150 == 0) {
                    // Extract phase covers 68% to 92%
                    int pct = 68 + Math.min(24, count / 150);
                    callback.onProgress("Extracting files (" + count + " files extracted)...", pct);
                }
            }
            if (count == 0) {
                throw new ZipException("The downloaded toolchain archive is empty or invalid.");
            }
        }
    }

    static File resolveArchiveEntry(File targetDir, String entryName) throws IOException {
        String normalized = entryName.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.matches("^[A-Za-z]:.*")) {
            throw new IOException("The toolchain archive contains an absolute file path.");
        }
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        for (String segment : normalized.split("/")) {
            if ("..".equals(segment)) {
                throw new IOException("The toolchain archive contains a path outside its install directory.");
            }
        }

        return new File(targetDir, normalized);
    }

    static String expectedSha256(String target) {
        return TARGET_SHA256.get(normalizeTarget(target));
    }

    private static boolean hasExpectedSha256(File archive, String target) throws IOException {
        String expected = expectedSha256(target);
        if (expected == null) return false;
        try (InputStream input = new FileInputStream(archive)) {
            MessageDigest digest;
            try {
                digest = MessageDigest.getInstance("SHA-256");
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 is unavailable on this device.", e);
            }
            byte[] buffer = new byte[32768];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            StringBuilder actual = new StringBuilder();
            for (byte value : digest.digest()) {
                actual.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            }
            return expected.equals(actual.toString());
        }
    }

    private static void deleteRecursively(File fileOrDir) {
        if (fileOrDir == null || !fileOrDir.exists()) return;
        if (fileOrDir.isDirectory()) {
            File[] children = fileOrDir.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        try { Os.remove(fileOrDir.getAbsolutePath()); } catch (Exception ignored) {}
        try { fileOrDir.delete(); } catch (Exception ignored) {}
    }

    private static boolean processSymlinks(File targetDir) {
        File symlinksFile = new File(targetDir, "SYMLINKS.txt");
        if (!symlinksFile.exists()) return true;

        try (BufferedReader reader = new BufferedReader(new FileReader(symlinksFile))) {
            String line;
            int processed = 0;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                String linkRel = null;
                String target = null;

                if (line.contains(" -> ")) {
                    String[] parts = line.split(" -> ");
                    linkRel = parts[0].trim();
                    target = parts[1].trim();
                } else if (line.contains("←")) {
                    String[] parts = line.split("←");
                    target = parts[0].trim();
                    linkRel = parts[1].trim();
                } else if (line.contains("→")) {
                    String[] parts = line.split("→");
                    linkRel = parts[0].trim();
                    target = parts[1].trim();
                } else if (line.contains("<-")) {
                    String[] parts = line.split("<-");
                    target = parts[0].trim();
                    linkRel = parts[1].trim();
                }

                if (linkRel != null && target != null) {
                    linkRel = linkRel.replace('\\', '/');
                    target = target.replace('\\', '/');
                    while (linkRel.startsWith("./")) {
                        linkRel = linkRel.substring(2);
                    }
                    while (linkRel.startsWith("/")) {
                        linkRel = linkRel.substring(1);
                    }

                    File linkFile = resolveArchiveEntry(targetDir, linkRel);
                    File parent = linkFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        if (!parent.mkdirs()) {
                            throw new IOException("Unable to create symbolic-link directory: " + parent);
                        }
                    }

                    try {
                        File targetFile = new File(linkFile.getParentFile(), target);

                        // If linkFile already exists as a non-empty directory and targetFile is also a directory,
                        // both are already valid and populated (e.g. clang/latest and clang/21)
                        if (linkFile.isDirectory()) {
                            if (targetFile.exists() && targetFile.isDirectory()) {
                                processed++;
                                continue;
                            }
                            deleteRecursively(linkFile);
                        } else {
                            try { Os.remove(linkFile.getAbsolutePath()); } catch (Exception ignored) {}
                            try { linkFile.delete(); } catch (Exception ignored) {}
                        }

                        if (targetFile.exists() && targetFile.isFile() && (linkRel.startsWith("lib/") || linkRel.contains(".so"))) {
                            // Materialize directly as a real standalone file for maximum linker reliability
                            TermuxEnvironment.copyToRealFile(linkFile, targetFile);
                        } else {
                            try {
                                Os.symlink(target, linkFile.getAbsolutePath());
                            } catch (Exception symlinkEx) {
                                if (targetFile.exists() && targetFile.isFile()) {
                                    TermuxEnvironment.copyToRealFile(linkFile, targetFile);
                                } else {
                                    Log.w(TAG, "Non-fatal symlink notice: " + linkRel + " -> " + target + ": " + symlinkEx.getMessage());
                                }
                            }
                        }
                        processed++;
                    } catch (Exception e) {
                        Log.w(TAG, "Symlink entry skipped: " + linkRel + " -> " + target, e);
                    }
                } else {
                    Log.w(TAG, "Skipping unrecognized symlink entry: " + line);
                }
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error processing symlinks", e);
            return false;
        } finally {
            if (!symlinksFile.delete() && symlinksFile.exists()) {
                Log.w(TAG, "Could not remove processed symlink manifest: " + symlinksFile);
            }
        }
    }

    private static void makeLibBinExecutables(File dir) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        String name = dir.getName();
        if ("bin".equals(name) || "zig".equals(name)) {
            makeExecutables(dir);
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                makeLibBinExecutables(f);
            } else if ("zig".equals(f.getName()) || f.getName().endsWith(".so")) {
                f.setExecutable(true, false);
                f.setReadable(true, false);
                try { Os.chmod(f.getAbsolutePath(), 0755); } catch (Exception ignored) {}
            }
        }
    }

    private static void makeExecutables(File dir) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File f : files) {
            if (f.isDirectory()) {
                makeExecutables(f);
            } else {
                f.setExecutable(true, false);
                f.setReadable(true, false);
                try {
                    Os.chmod(f.getAbsolutePath(), 0755);
                } catch (Exception ignored) {}
            }
        }
    }
}
