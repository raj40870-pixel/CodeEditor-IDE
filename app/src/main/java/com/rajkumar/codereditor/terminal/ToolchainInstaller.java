package com.rajkumar.codereditor.terminal;

import android.content.Context;
import android.system.Os;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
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

    public static boolean isToolchainInstalled(Context context, String pkgOrTarget) {
        String target = normalizeTarget(pkgOrTarget);
        if (target == null) return false;
        File filesDir = context.getFilesDir();
        File usrBin = new File(filesDir, "usr/bin");

        if ("c_cpp".equals(target)) {
            return isExecutable(new File(usrBin, "clang")) || isExecutable(new File(usrBin, "gcc"));
        } else if ("python".equals(target)) {
            return isExecutable(new File(usrBin, "python")) || isExecutable(new File(usrBin, "python3"));
        } else if ("nodejs".equals(target)) {
            return isExecutable(new File(usrBin, "node"));
        } else if ("java".equals(target)) {
            return isExecutable(new File(usrBin, "javac")) || isExecutable(new File(usrBin, "java"));
        } else if ("go".equals(target)) {
            return isExecutable(new File(usrBin, "go"));
        } else if ("rust".equals(target)) {
            return isExecutable(new File(usrBin, "rustc"));
        } else if ("kotlin".equals(target)) {
            return isExecutable(new File(usrBin, "kotlinc"));
        } else if ("csharp".equals(target)) {
            return isExecutable(new File(usrBin, "mono")) || isExecutable(new File(usrBin, "mcs"));
        } else if ("php".equals(target)) {
            return isExecutable(new File(usrBin, "php"));
        } else if ("ruby".equals(target)) {
            return isExecutable(new File(usrBin, "ruby"));
        } else if ("lua".equals(target)) {
            return isExecutable(new File(usrBin, "lua"));
        }
        return false;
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

                        URL url = new URL(downloadUrl);
                        conn = (HttpURLConnection) url.openConnection();
                        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android; CodeEditor)");
                        conn.setInstanceFollowRedirects(true);
                        conn.setConnectTimeout(30000);
                        conn.setReadTimeout(120000);

                        if (existingLength > 0) {
                            conn.setRequestProperty("Range", "bytes=" + existingLength + "-");
                        }

                        int responseCode = conn.getResponseCode();
                        if (responseCode == HttpURLConnection.HTTP_MOVED_TEMP || 
                            responseCode == HttpURLConnection.HTTP_MOVED_PERM || 
                            responseCode == 307 || responseCode == 308) {
                            String redirect = conn.getHeaderField("Location");
                            if (redirect != null) {
                                conn.disconnect();
                                url = new URL(redirect);
                                conn = (HttpURLConnection) url.openConnection();
                                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android; CodeEditor)");
                                conn.setConnectTimeout(30000);
                                conn.setReadTimeout(120000);
                                if (existingLength > 0) {
                                    conn.setRequestProperty("Range", "bytes=" + existingLength + "-");
                                }
                                responseCode = conn.getResponseCode();
                            }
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
                extractZip(tempZip, usrDir, callback);

                callback.onProgress("Configuring permissions and dynamic linker symlinks...", 92);
                if (!processSymlinks(usrDir)) {
                    throw new IOException("Could not configure the compiler package's symbolic links.");
                }
                makeExecutables(new File(usrDir, "bin"));
                makeExecutables(new File(usrDir, "libexec"));
                makeExecutables(new File(usrDir, "lib/go"));
                makeExecutables(new File(usrDir, "lib/rustlib"));
                makeExecutables(new File(usrDir, "lib/jvm"));
                makeExecutables(new File(usrDir, "opt"));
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

    private static void extractZip(File zipFile, File targetDir, InstallCallback callback) throws IOException {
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
