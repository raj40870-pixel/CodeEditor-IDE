package com.rajkumar.codereditor.terminal;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.system.Os;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

public class TermuxEnvironment {

    private static final String TAG = "TermuxEnvironment";

    private final Context context;
    private final File filesDir;
    private final File usrDir;
    private final File binDir;
    private final File libDir;
    private final File homeDir;
    private final File tmpDir;
    private final File prootTmpDir;
    private final File projectsDir;
    private final String nativeLibDir;

    public TermuxEnvironment(Context context) {
        this.context = context;
        this.filesDir = context.getFilesDir();
        this.usrDir = new File(filesDir, "usr");
        this.binDir = new File(usrDir, "bin");
        this.libDir = new File(usrDir, "lib");
        this.homeDir = new File(filesDir, "home");
        this.tmpDir = new File(filesDir, "tmp");
        this.prootTmpDir = new File(filesDir, "proot-tmp");
        this.projectsDir = new File(homeDir, "projects");
        this.nativeLibDir = context.getApplicationInfo().nativeLibraryDir;

        setupDirectories();
    }

    private void setupDirectories() {
        if (!usrDir.exists()) usrDir.mkdirs();
        if (!binDir.exists()) binDir.mkdirs();
        if (!libDir.exists()) libDir.mkdirs();
        if (!homeDir.exists()) homeDir.mkdirs();
        ensureDirectory(tmpDir);
        ensureDirectory(prootTmpDir);
        if (!projectsDir.exists()) projectsDir.mkdirs();
        File binCacheDir = new File(homeDir, ".bin_cache");
        if (!binCacheDir.exists()) binCacheDir.mkdirs();
        new File(binCacheDir, "npm").mkdirs();
        new File(binCacheDir, "tmp").mkdirs();
        binCacheDir.setExecutable(true, false);
        binCacheDir.setWritable(true, false);
        binCacheDir.setReadable(true, false);
        ensureResolvConf();
        ensureEssentialLibraries(usrDir);
        fixBinaryPermissions(binDir);
        setupDefaultScripts();
        if (needsExecWorkaround()) {
            setupExecWrappers();
        }
    }

    private void ensureResolvConf() {
        try {
            File etcDir = new File(usrDir, "etc");
            if (!etcDir.exists()) etcDir.mkdirs();
            File resolv = new File(etcDir, "resolv.conf");
            if (!resolv.exists() || resolv.length() == 0) {
                try (FileWriter fw = new FileWriter(resolv, false)) {
                    fw.write("nameserver 8.8.8.8\nnameserver 1.1.1.1\n");
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Unable to write resolv.conf: " + e.getMessage());
        }
    }

    private void ensureDirectory(File directory) {
        if ((!directory.exists() && !directory.mkdirs())
                || !directory.isDirectory()
                || !directory.canWrite()) {
            throw new IllegalStateException("Unable to create writable directory: "
                    + directory.getAbsolutePath());
        }
    }

    /**
     * Returns true if we need the exec-wrapper workaround.
     * Android 10+ (API 29+) with targetSdk >= 29 blocks execve() on filesDir binaries.
     */
    private boolean needsExecWorkaround() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
    }

    /**
     * Checks if PRoot native engine (libproot.so) is installed and available in nativeLibraryDir.
     */
    public boolean isProotAvailable() {
        if (nativeLibDir == null) return false;
        File prootFile = new File(nativeLibDir, "libproot.so");
        return prootFile.exists();
    }

    /**
     * Returns the absolute path of libproot.so executable.
     */
    public String getProotPath() {
        if (nativeLibDir == null) return null;
        File prootFile = new File(nativeLibDir, "libproot.so");
        return prootFile.exists() ? prootFile.getAbsolutePath() : null;
    }

    /**
     * Wraps a shell command with PRoot so that binaries in filesDir/usr execute seamlessly
     * on Android 10+ (Target SDK 34) without SELinux W^X permission errors.
     */
    public String wrapWithProot(String command, String workingDir) {
        if (!needsExecWorkaround() || !isProotAvailable()) {
            return command;
        }
        ensureEssentialLibraries(usrDir);
        String proot = getProotPath();
        String usr = usrDir.getAbsolutePath();
        String home = homeDir.getAbsolutePath();
        new File(homeDir, ".bin_cache/go-build").mkdirs();
        new File(homeDir, ".bin_cache/go-tmp").mkdirs();
        new File(homeDir, ".bin_cache/scala_out").mkdirs();
        new File(homeDir, ".bin_cache/gleam_app/src").mkdirs();
        String tmp = tmpDir.getAbsolutePath();
        String prootTmp = prootTmpDir.getAbsolutePath();
        File prootLoader = new File(nativeLibDir, "libproot-loader.so");
        String prootLoaderPath = prootLoader.exists() ? prootLoader.getAbsolutePath() : null;

        return buildProotCommand(proot, nativeLibDir, usr, home, tmp, prootTmp,
                prootLoaderPath, getProotWorkingDirectory(workingDir), command);
    }

    static String buildProotCommand(String proot, String nativeLibDir, String usr, String home,
                                    String tmp, String prootTmp, String prootLoaderPath,
                                    String prootWorkingDir, String command) {
        StringBuilder sb = new StringBuilder();
        sb.append("PROOT_TMP_DIR=").append(shellQuote(prootTmp)).append(" ");
        sb.append("LD_LIBRARY_PATH=\"").append(nativeLibDir).append(":").append(usr).append("/lib:$LD_LIBRARY_PATH\" ");
        if (prootLoaderPath != null) {
            sb.append("PROOT_LOADER=").append(shellQuote(prootLoaderPath)).append(" ");
        }
        sb.append(shellQuote(proot))
          .append(" -0")
          .append(" -b ").append(shellQuote(usr + ":/usr"))
          .append(" -b ").append(shellQuote(usr + ":/data/data/com.termux/files/usr"))
          .append(" -b ").append(shellQuote(home + ":/home"))
          .append(" -b ").append(shellQuote(home + ":/data/data/com.termux/files/home"))
          .append(" -b ").append(shellQuote(tmp + ":/tmp"))
          .append(" -b ").append(shellQuote("/dev:/dev"))
          .append(" -b ").append(shellQuote("/proc:/proc"));

        if (new File("/system").exists()) {
            sb.append(" -b ").append(shellQuote("/system:/system"));
        }
        if (new File("/system/bin/sh").exists()) {
            sb.append(" -b ").append(shellQuote("/system/bin/sh:/bin/sh"));
        }
        if (new File(usr, "etc").exists()) {
            sb.append(" -b ").append(shellQuote(usr + "/etc:/etc"));
        }
        if (new File("/apex").exists()) {
            sb.append(" -b ").append(shellQuote("/apex:/apex"));
        }
        if (new File("/storage").exists()) {
            sb.append(" -b ").append(shellQuote("/storage:/storage"));
        }
        if (new File("/sdcard").exists()) {
            sb.append(" -b ").append(shellQuote("/sdcard:/sdcard"));
        }

        if (!isMappedProotPath(prootWorkingDir, "/home")
                && !isMappedProotPath(prootWorkingDir, "/usr")) {
            sb.append(" -b ").append(shellQuote(prootWorkingDir + ":" + prootWorkingDir));
        }

        // Shared storage (/storage, /sdcard) blocks symlinks & +x (noexec), breaking npm install & vite.
        // Bind-mount node_modules from internal app Linux storage for project root & frontend/backend siblings.
        if (prootWorkingDir != null && isExternalStoragePath(prootWorkingDir)) {
            File projDir = new File(prootWorkingDir);
            File homeFile = new File(home);
            appendExternalNodeModulesBind(sb, homeFile, projDir);
            String name = projDir.getName().toLowerCase();
            if ("frontend".equals(name) || "client".equals(name) || "backend".equals(name) || "server".equals(name)) {
                File parent = projDir.getParentFile();
                if (parent != null) {
                    for (String sub : new String[]{"frontend", "client", "backend", "server"}) {
                        File sibling = new File(parent, sub);
                        if (!sibling.equals(projDir)) {
                            appendExternalNodeModulesBind(sb, homeFile, sibling);
                        }
                    }
                }
            } else {
                for (String sub : new String[]{"frontend", "client", "backend", "server"}) {
                    appendExternalNodeModulesBind(sb, homeFile, new File(projDir, sub));
                }
            }
        }

        sb.append(" -w ").append(shellQuote(prootWorkingDir))
          .append(" /system/bin/sh -c 'export TMPDIR=/tmp; export HOME=/home; export PREFIX=/usr; export PATH=/data/data/com.termux/files/usr/bin:/usr/bin:/usr/lib/dart-sdk/bin:/data/data/com.termux/files/usr/lib/dart-sdk/bin:$PATH; export LD_LIBRARY_PATH=/data/data/com.termux/files/usr/lib:/usr/lib:/usr/opt/ndk-multilib/aarch64-linux-android/lib:/usr/lib/swift/android:/usr/lib/swift/host:/usr/lib/swift/host/compiler:").append(usr).append("/lib:$LD_LIBRARY_PATH; export MONO_PATH=/usr/lib/mono/4.5:/data/data/com.termux/files/usr/lib/mono/4.5; if [ -d /usr/lib/jvm/java-21-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-21-openjdk; elif [ -d /usr/lib/jvm/java-17-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-17-openjdk; fi; if [ -n \"$JAVA_HOME\" ]; then export PATH=$PATH:$JAVA_HOME/bin; export LD_LIBRARY_PATH=$LD_LIBRARY_PATH:$JAVA_HOME/lib:$JAVA_HOME/lib/server; export JAVA_OPTS=\"-Djansi.graceful=true -Djansi.passthrough=true -Dkotlin.colors.enabled=false $JAVA_OPTS\"; fi; if [ -d /usr/opt/kotlin ]; then export KOTLIN_HOME=/usr/opt/kotlin; export PATH=/usr/opt/kotlin/bin:$PATH; elif [ -d \"$PREFIX/opt/kotlin\" ]; then export KOTLIN_HOME=\"$PREFIX/opt/kotlin\"; export PATH=\"$PREFIX/opt/kotlin/bin:$PATH\"; elif [ -d /data/data/com.termux/files/usr/opt/kotlin ]; then export KOTLIN_HOME=/data/data/com.termux/files/usr/opt/kotlin; export PATH=/data/data/com.termux/files/usr/opt/kotlin/bin:$PATH; fi; ")
          .append(command.replace("'", "'\\''")).append("'");
        return sb.toString();
    }

    private static void appendExternalNodeModulesBind(StringBuilder sb, File homeDir, File dir) {
        if (dir == null || !dir.exists() || !new File(dir, "package.json").exists()) return;
        File internalNm = getEffectiveNodeModulesDir(homeDir, dir);
        internalNm.mkdirs();
        File mountPoint = new File(dir, "node_modules");
        if (!mountPoint.exists()) {
            mountPoint.mkdirs();
        }
        if (mountPoint.exists()) {
            sb.append(" -b ").append(shellQuote(internalNm.getAbsolutePath() + ":" + mountPoint.getAbsolutePath()));
        }
    }

    public static boolean isExternalStoragePath(String path) {
        if (path == null) return false;
        String p = new File(path).getAbsolutePath();
        return p.startsWith("/storage/") || p.startsWith("/sdcard/");
    }

    public File getEffectiveNodeModulesDir(File projectRoot) {
        return getEffectiveNodeModulesDir(homeDir, projectRoot);
    }

    public static File getEffectiveNodeModulesDir(File homeDir, File projectRoot) {
        if (projectRoot != null && isExternalStoragePath(projectRoot.getAbsolutePath())) {
            String hash = Integer.toHexString(projectRoot.getAbsolutePath().hashCode());
            return new File(homeDir, ".bin_cache/nm_" + hash + "/node_modules");
        }
        return new File(projectRoot, "node_modules");
    }

    private String getProotWorkingDirectory(String workingDir) {
        if (workingDir == null || workingDir.isEmpty()) {
            return "/home";
        }

        String absoluteWorkingDir = new File(workingDir).getAbsolutePath();
        String homePath = mapToProotPath(absoluteWorkingDir, homeDir, "/home");
        if (homePath != null) {
            return homePath;
        }

        String usrPath = mapToProotPath(absoluteWorkingDir, usrDir, "/usr");
        return usrPath != null ? usrPath : absoluteWorkingDir;
    }

    private String mapToProotPath(String path, File hostDirectory, String prootDirectory) {
        String hostPath = hostDirectory.getAbsolutePath();
        if (path.equals(hostPath)) {
            return prootDirectory;
        }
        if (path.startsWith(hostPath + File.separator)) {
            String relativePath = path.substring(hostPath.length() + 1)
                    .replace(File.separatorChar, '/');
            return prootDirectory + "/" + relativePath;
        }
        return null;
    }

    private static boolean isMappedProotPath(String path, String root) {
        return path.equals(root) || path.startsWith(root + "/");
    }

    public static String shellQuote(String value) {
        if (value == null) return "''";
        return "'" + value.replace("'", "'\\''") + "'";
    }

    /**
     * Quotes a file or binary path safely for POSIX sh while preserving a leading "$HOME/" prefix.
     */
    public static String shellQuotePath(String value) {
        if (value == null) return "''";
        if (value.startsWith("$HOME/")) {
            return "\"$HOME\"/" + shellQuote(value.substring(6));
        }
        return shellQuote(value);
    }

    /**
     * Returns the path to the dynamic linker for the current architecture.
     * Used to execute ELF binaries from filesDir that would otherwise be blocked by SELinux.
     */
    private String getLinkerPath() {
        for (String abi : Build.SUPPORTED_ABIS) {
            if (abi.contains("arm64")) return "/system/bin/linker64";
            if (abi.contains("x86_64")) return "/system/bin/linker64";
        }
        return "/system/bin/linker";
    }

    private void setupExecWrappers() {
        File wrappersDir = new File(binDir, "wrappers");
        if (!wrappersDir.exists()) wrappersDir.mkdirs();

        File execHelper = new File(wrappersDir, "exec-helper.sh");
        try {
            String linker = getLinkerPath();
            String helperScript = "#!/system/bin/sh\n"
                + "# TermCode exec-wrapper: bypasses SELinux W^X for targetSdk 34\n"
                + "BINARY=\"$1\"\n"
                + "shift\n"
                + "if [ -x \"$BINARY\" ] 2>/dev/null; then\n"
                + "  exec \"$BINARY\" \"$@\" 2>/dev/null\n"
                + "fi\n"
                + "exec " + linker + " \"$BINARY\" \"$@\"\n";
            java.nio.file.Files.write(execHelper.toPath(), helperScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            execHelper.setExecutable(true, false);
            execHelper.setReadable(true, false);

            String[] tools = {"clang", "clang++", "gcc", "g++", "python", "python3", "node", "java", "javac", "bash", "sh", "rustc", "go"};
            for (String tool : tools) {
                File toolWrapper = new File(wrappersDir, tool);
                String script = "#!/system/bin/sh\n"
                    + "REAL_BIN=\"" + binDir.getAbsolutePath() + "/" + tool + "\"\n"
                    + "if [ -f \"$REAL_BIN\" ]; then\n"
                    + "  exec " + linker + " \"$REAL_BIN\" \"$@\"\n"
                    + "fi\n"
                    + "exec " + tool + " \"$@\"\n";
                java.nio.file.Files.write(toolWrapper.toPath(), script.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                toolWrapper.setExecutable(true, false);
                toolWrapper.setReadable(true, false);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to create exec-helper: " + e.getMessage());
        }
    }

    /**
     * After toolchain extraction, call this to make binaries executable.
     * On Android 10+ with targetSdk 34, this also creates wrapper scripts
     * that use the system linker to bypass SELinux restrictions.
     */
    public void fixBinaryPermissions(File dir) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File f : files) {
            if (f.isDirectory()) {
                fixBinaryPermissions(f);
            } else {
                f.setExecutable(true, false);
                f.setReadable(true, false);
                try {
                    Os.chmod(f.getAbsolutePath(), 0755);
                } catch (Exception ignored) {}
            }
        }
        ensureEssentialLibraries(usrDir);
        if (needsExecWorkaround()) {
            setupExecWrappers();
        }
    }

    /**
     * Checks and restores key shared libraries in usr/lib by converting symlinks into real physical files
     * and providing system fallbacks. This ensures the Android Bionic dynamic linker can always
     * resolve DT_NEEDED dependencies across all 14+ languages without namespace or symlink resolution errors.
     */
    public static void ensureEssentialLibraries(File usrDir) {
        if (usrDir == null || !usrDir.exists()) return;
        File libDir = new File(usrDir, "lib");
        if (!libDir.exists() || !libDir.isDirectory()) return;

        // 1. Materialize any existing symlinks in libDir into real regular files
        File[] allLibs = libDir.listFiles();
        if (allLibs != null) {
            for (File f : allLibs) {
                try {
                    if (java.nio.file.Files.isSymbolicLink(f.toPath())) {
                        java.nio.file.Path targetPath = java.nio.file.Files.readSymbolicLink(f.toPath());
                        File targetFile = targetPath.isAbsolute() ? targetPath.toFile() : new File(libDir, targetPath.toString());
                        if (targetFile.exists() && targetFile.isFile() && targetFile.length() > 0) {
                            copyToRealFile(f, targetFile);
                        }
                    }
                } catch (Exception ignored) {}
            }
        }

        // 2. Specific essentials list with versioned and system fallbacks
        String[][] essentials = {
            {"libz.so.1", "libz.so.1.3.2", "libz.so", "/system/lib64/libz.so", "/apex/com.android.runtime/lib64/bionic/libz.so", "/system/lib/libz.so"},
            {"libz.so", "libz.so.1.3.2", "libz.so.1", "/system/lib64/libz.so", "/apex/com.android.runtime/lib64/bionic/libz.so", "/system/lib/libz.so"},
            {"libLLVM.so", "libLLVM-21.so"},
            {"libLLVM-21.so", "libLLVM.so"},
            {"libzstd.so.1", "libzstd.so.1.5.7", "libzstd.so"},
            {"libzstd.so", "libzstd.so.1.5.7", "libzstd.so.1"},
            {"liblzma.so.5", "liblzma.so.5.8.4", "liblzma.so"},
            {"liblzma.so", "liblzma.so.5.8.4", "liblzma.so.5"},
            {"libxml2.so.16", "libxml2.so.16.1.4", "libxml2.so"},
            {"libxml2.so", "libxml2.so.16.1.4", "libxml2.so.16"},
            {"libncursesw.so", "libncursesw.so.6.5", "libncursesw.so.6"},
            {"libncursesw.so.6", "libncursesw.so.6.5", "libncursesw.so"},
            {"libncurses.so", "libncursesw.so.6.5", "libncursesw.so.6", "libncursesw.so"},
            {"libcurses.so", "libncursesw.so.6.5", "libncursesw.so.6", "libncursesw.so"},
            {"libtinfo.so", "libncursesw.so.6.5", "libncursesw.so.6", "libtinfo.so.6"},
            {"libtinfo.so.6", "libncursesw.so.6.5", "libncursesw.so.6"}
        };

        for (String[] pair : essentials) {
            String linkName = pair[0];
            File linkFile = new File(libDir, linkName);
            if (!isRealRegularFile(linkFile)) {
                for (int i = 1; i < pair.length; i++) {
                    String candidate = pair[i];
                    File target = candidate.startsWith("/") ? new File(candidate) : new File(libDir, candidate);
                    if (target.exists() && target.isFile() && target.length() > 0) {
                        if (copyToRealFile(linkFile, target)) {
                            break;
                        }
                    }
                }
            }
        }

        // 3. Ensure Clang's builtin header directory lib/clang/latest -> 21
        File clangDir = new File(libDir, "clang");
        if (clangDir.exists() && clangDir.isDirectory()) {
            File v21 = new File(clangDir, "21");
            File latest = new File(clangDir, "latest");
            if (v21.exists() && (!latest.exists() || java.nio.file.Files.isSymbolicLink(latest.toPath()))) {
                try {
                    try { Os.remove(latest.getAbsolutePath()); } catch (Exception ignored) {}
                    try { latest.delete(); } catch (Exception ignored) {}
                    Os.symlink("21", latest.getAbsolutePath());
                } catch (Exception ignored) {}
            }
        }
    }

    public static boolean isRealRegularFile(File file) {
        if (file == null) return false;
        try {
            java.nio.file.Path path = file.toPath();
            if (java.nio.file.Files.isSymbolicLink(path)) {
                return false;
            }
            return file.exists() && file.isFile() && file.length() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean copyToRealFile(File dest, File src) {
        if (src == null || !src.exists() || src.length() == 0) return false;
        try {
            try { Os.remove(dest.getAbsolutePath()); } catch (Exception ignored) {}
            try { dest.delete(); } catch (Exception ignored) {}

            try (InputStream in = new FileInputStream(src);
                 OutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[65536];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
                out.flush();
            }
            dest.setReadable(true, false);
            dest.setExecutable(true, false);
            dest.setWritable(true, false);
            try { Os.chmod(dest.getAbsolutePath(), 0755); } catch (Exception ignored) {}
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed copying to real file: " + dest + " from " + src, e);
            return false;
        }
    }

    private void setupDefaultScripts() {
        try {
            File pkgFile = new File(binDir, "pkg");
            if (!pkgFile.exists() || pkgFile.length() == 0) {
                String pkgScript = "#!/bin/sh\n"
                    + "CMD=\"$1\"\n"
                    + "shift 1 2>/dev/null || true\n"
                    + "case \"$CMD\" in\n"
                    + "  install|i)\n"
                    + "    TARGET=\"$1\"\n"
                    + "    [ -z \"$TARGET\" ] && echo \"Usage: pkg install <package>\" && exit 1\n"
                    + "    case \"$TARGET\" in\n"
                    + "      node|nodejs|npm) TARGET=\"nodejs\" ;;\n"
                    + "      py|python|python3) TARGET=\"python\" ;;\n"
                    + "      clang|clang++|gcc|g++|c|cpp|c_cpp|make) TARGET=\"c_cpp\" ;;\n"
                    + "      java|jdk|openjdk|openjdk-17|openjdk-21) TARGET=\"java\" ;;\n"
                    + "      golang|go) TARGET=\"go\" ;;\n"
                    + "      rust|rustc|cargo) TARGET=\"rust\" ;;\n"
                    + "      kotlin|kotlinc) TARGET=\"kotlin\" ;;\n"
                    + "      mono|cs|csharp) TARGET=\"csharp\" ;;\n"
                    + "      php|php8) TARGET=\"php\" ;;\n"
                    + "      ruby|gem) TARGET=\"ruby\" ;;\n"
                    + "      lua|lua54) TARGET=\"lua\" ;;\n"
                    + "    esac\n"
                    + "    echo \"==> TermCode Package Manager: Installing $TARGET...\"\n"
                    + "    TMP_INST=\"$HOME/.bin_cache/install_pinned.sh\"\n"
                    + "    mkdir -p \"$HOME/.bin_cache\"\n"
                    + "    curl -fsSL \"https://raw.githubusercontent.com/raj40870-pixel/library/f79b8effe1ccd0de0f8b87c006357726cec7e71d/install.sh\" -o \"$TMP_INST\" && \\\n"
                    + "    echo \"9a539d8664965ba578c65c95c211981cd586eaba72baf347f7a53e30be1e0efe  $TMP_INST\" | sha256sum -c - && \\\n"
                    + "    sh \"$TMP_INST\" \"$TARGET\"\n"
                    + "    rm -f \"$TMP_INST\"\n"
                    + "    ;;\n"
                    + "  search|list)\n"
                    + "    echo \"Available packages: python, nodejs, c_cpp, java, go, rust, kotlin, csharp, php, ruby, lua, all\"\n"
                    + "    ;;\n"
                    + "  *) \n"
                    + "    echo \"TermCode Package Manager\"\n"
                    + "    echo \"Usage: pkg install <package_name|all>\"\n"
                    + "    echo \"Example: pkg install nodejs\"\n"
                    + "    echo \"         pkg install python\"\n"
                    + "    echo \"         pkg install clang\"\n"
                    + "    echo \"         pkg install all\"\n"
                    + "    ;;\n"
                    + "esac\n";
                java.nio.file.Files.write(pkgFile.toPath(), pkgScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                pkgFile.setExecutable(true, false);
                pkgFile.setReadable(true, false);
            }

            File installFile = new File(binDir, "install");
            if (!installFile.exists() || installFile.length() == 0) {
                String instScript = "#!/bin/sh\n"
                    + "if [ \"$#\" -ge 1 ] && [ \"$1\" != \"-c\" ] && [ \"$1\" != \"-d\" ] && [ ! -f \"$1\" ]; then\n"
                    + "  pkg install \"$@\"\n"
                    + "  exit $?\n"
                    + "fi\n"
                    + "exec /system/bin/install \"$@\" 2>/dev/null || exit 1\n";
                java.nio.file.Files.write(installFile.toPath(), instScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                installFile.setExecutable(true, false);
                installFile.setReadable(true, false);
            }

            File aptFile = new File(binDir, "apt");
            if (!aptFile.exists() || aptFile.length() == 0) {
                String aptScript = "#!/bin/sh\npkg \"$@\"\n";
                java.nio.file.Files.write(aptFile.toPath(), aptScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                aptFile.setExecutable(true, false);
                aptFile.setReadable(true, false);
            }

            // Ensure sh and bash exist in binDir so shebangs like #!/data/data/com.termux/files/usr/bin/sh, #!/bin/sh and bash scripts always work!
            File shFile = new File(binDir, "sh");
            if (!shFile.exists() || shFile.length() == 0) {
                String shScript = "#!/system/bin/sh\nexec /system/bin/sh \"$@\"\n";
                java.nio.file.Files.write(shFile.toPath(), shScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                shFile.setExecutable(true, false);
                shFile.setReadable(true, false);
                try { Os.chmod(shFile.getAbsolutePath(), 0755); } catch (Exception ignored) {}
            }

            File bashFile = new File(binDir, "bash");
            if (!bashFile.exists() || bashFile.length() == 0) {
                String bashScript = "#!/system/bin/sh\nexec /system/bin/sh \"$@\"\n";
                java.nio.file.Files.write(bashFile.toPath(), bashScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                bashFile.setExecutable(true, false);
                bashFile.setReadable(true, false);
                try { Os.chmod(bashFile.getAbsolutePath(), 0755); } catch (Exception ignored) {}
            }

            // Ensure mcs wrapper script doesn't fail with inaccessible /data/data/com.termux shebang
            File mcsFile = new File(binDir, "mcs");
            if (mcsFile.exists()) {
                String mcsScript = "#!/system/bin/sh\n"
                    + "MONO_BIN=\"$(if command -v mono >/dev/null 2>&1; then command -v mono; elif [ -x /usr/bin/mono ]; then echo /usr/bin/mono; elif [ -x \"$PREFIX/bin/mono\" ]; then echo \"$PREFIX/bin/mono\"; else echo /data/data/com.termux/files/usr/bin/mono; fi)\"\n"
                    + "MCS_EXE=\"$(if [ -f /usr/lib/mono/4.5/mcs.exe ]; then echo /usr/lib/mono/4.5/mcs.exe; elif [ -f \"$PREFIX/lib/mono/4.5/mcs.exe\" ]; then echo \"$PREFIX/lib/mono/4.5/mcs.exe\"; else echo /data/data/com.termux/files/usr/lib/mono/4.5/mcs.exe; fi)\"\n"
                    + "exec \"$MONO_BIN\" $MONO_OPTIONS \"$MCS_EXE\" \"$@\"\n";
                java.nio.file.Files.write(mcsFile.toPath(), mcsScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                mcsFile.setExecutable(true, false);
                mcsFile.setReadable(true, false);
                try { Os.chmod(mcsFile.getAbsolutePath(), 0755); } catch (Exception ignored) {}
            }
            File pkgConfigFile = new File(binDir, "pkg-config");
            if (!pkgConfigFile.exists()) {
                String pkgCfg = "#!/system/bin/sh\n"
                        + "if command -v pkgconf >/dev/null 2>&1; then exec pkgconf \"$@\"; fi\n"
                        + "exit 0\n";
                java.nio.file.Files.write(pkgConfigFile.toPath(), pkgCfg.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                pkgConfigFile.setExecutable(true, false);
                pkgConfigFile.setReadable(true, false);
                try { Os.chmod(pkgConfigFile.getAbsolutePath(), 0755); } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    public Map<String, String> getEnvironment() {
        Map<String, String> env = new HashMap<>();
        String prefix = usrDir.getAbsolutePath();
        String home = homeDir.getAbsolutePath();
        String bin = binDir.getAbsolutePath();
        String lib = libDir.getAbsolutePath();
        String tmp = tmpDir.getAbsolutePath();

        env.put("PREFIX", prefix);
        env.put("HOME", home);

        // Build PATH: include nativeLibraryDir first for exec-capable binaries,
        // then usr/bin for downloaded toolchains, then system paths
        StringBuilder pathBuilder = new StringBuilder();
        if (nativeLibDir != null) {
            pathBuilder.append(nativeLibDir).append(":");
        }
        pathBuilder.append(bin).append(":");
        pathBuilder.append(bin).append("/applets:");
        pathBuilder.append("/system/bin:/system/xbin");
        env.put("PATH", pathBuilder.toString());

        // LD_LIBRARY_PATH: include nativeLibraryDir for bundled .so files + usr/lib for downloaded libs
        StringBuilder ldPathBuilder = new StringBuilder();
        if (nativeLibDir != null) {
            ldPathBuilder.append(nativeLibDir).append(":");
        }
        ldPathBuilder.append(lib);
        env.put("LD_LIBRARY_PATH", ldPathBuilder.toString());

        env.put("TMPDIR", tmp);
        env.put("TERMUX_APP_PACKAGE_MANAGER", "apt");
        env.put("USER", "u0_a100");
        env.put("LOGNAME", "u0_a100");
        env.put("TERM", "xterm-256color");
        env.put("LANG", "en_US.UTF-8");
        env.put("COLORTERM", "truecolor");

        // Store nativeLibraryDir path for use by exec-wrapper scripts
        if (nativeLibDir != null) {
            env.put("TERMCODE_NATIVE_LIB_DIR", nativeLibDir);
        }

        // Android SDK level for runtime detection
        env.put("TERMCODE_SDK_INT", String.valueOf(Build.VERSION.SDK_INT));

        File termuxExec = new File(libDir, "libtermux-exec.so");
        if (termuxExec.exists()) {
            env.put("LD_PRELOAD", termuxExec.getAbsolutePath());
        }

        // Shell: On Android 10+ with targetSdk 34, prefer bash from nativeLibraryDir if available,
        // then fall back to usr/bin/bash, then /system/bin/sh
        File bashFile = new File(binDir, "bash");
        if (bashFile.exists()) {
            env.put("SHELL", bashFile.getAbsolutePath());
        } else {
            env.put("SHELL", "/system/bin/sh");
        }

        File goDir = new File(libDir, "go");
        if (goDir.exists()) {
            env.put("GOROOT", goDir.getAbsolutePath());
        }
        File goPath = new File(homeDir, "go");
        if (!goPath.exists()) goPath.mkdirs();
        env.put("GOPATH", goPath.getAbsolutePath());
        File goCache = new File(homeDir, ".cache/go-build");
        if (!goCache.exists()) goCache.mkdirs();
        env.put("GOCACHE", goCache.getAbsolutePath());

        return env;
    }

    /**
     * Returns the default shell to use for command execution.
     * On Android 10+ (targetSdk 34), if bash from filesDir can't execute due to SELinux,
     * fall back to /system/bin/sh which is always available.
     */
    public String getDefaultShell() {
        // First try bash from usr/bin (works on Android < 10 or with targetSdk < 29)
        File bashFile = new File(binDir, "bash");
        if (bashFile.exists()) {
            // Test if bash is actually executable (may fail on Android 10+ with targetSdk 34)
            if (needsExecWorkaround()) {
                // On Android 10+, try to use bash but have /system/bin/sh as backup
                // ProcessBuilder will attempt bash first; if SELinux blocks it,
                // LocalTerminalSession will catch the error and retry with /system/bin/sh
                bashFile.setExecutable(true, false);
                try {
                    // Quick test: can we actually exec this binary?
                    ProcessBuilder testPb = new ProcessBuilder(bashFile.getAbsolutePath(), "-c", "true");
                    Process testProc = testPb.start();
                    int exitCode = testProc.waitFor();
                    if (exitCode == 0) {
                        return bashFile.getAbsolutePath();
                    }
                } catch (Exception e) {
                    // SELinux blocked it — fall back to /system/bin/sh
                    Log.w(TAG, "bash blocked by SELinux, using /system/bin/sh: " + e.getMessage());
                }
            } else {
                bashFile.setExecutable(true, false);
                return bashFile.getAbsolutePath();
            }
        }

        File shFile = new File(binDir, "sh");
        if (shFile.exists() && !needsExecWorkaround()) {
            shFile.setExecutable(true, false);
            return shFile.getAbsolutePath();
        }

        return "/system/bin/sh";
    }

    /**
     * Returns the native library directory path where APK-bundled .so files reside.
     * These files have execute permissions even on Android 10+ with targetSdk 34.
     */
    public String getNativeLibDir() {
        return nativeLibDir;
    }

    public String getHomePath() {
        return homeDir.getAbsolutePath();
    }

    public String getProjectsPath() {
        return projectsDir.getAbsolutePath();
    }

    public boolean isBinaryAvailable(String binaryName) {
        // Check nativeLibraryDir first (for bundled .so binaries)
        if (nativeLibDir != null) {
            File nativeBin = new File(nativeLibDir, "lib" + binaryName + ".so");
            if (nativeBin.exists()) return true;
        }
        File bin = new File(binDir, binaryName);
        if (bin.exists()) return true;
        File sysBin = new File("/system/bin", binaryName);
        return sysBin.exists();
    }

    private static String buildPinnedInstallCmd(String target) {
        return "TMP_INST=\"$HOME/.bin_cache/install_pinned.sh\" && mkdir -p \"$HOME/.bin_cache\" && "
                + "curl -fsSL \"https://raw.githubusercontent.com/raj40870-pixel/library/f79b8effe1ccd0de0f8b87c006357726cec7e71d/install.sh\" -o \"$TMP_INST\" && "
                + "echo \"9a539d8664965ba578c65c95c211981cd586eaba72baf347f7a53e30be1e0efe  $TMP_INST\" | sha256sum -c - && "
                + "sh \"$TMP_INST\" " + target + "; rm -f \"$TMP_INST\"";
    }

    public String getInstallHelp(String language) {
        if ("C++".equalsIgnoreCase(language) || "C".equalsIgnoreCase(language)) {
            return buildPinnedInstallCmd("c_cpp") + "\n(Fallback: 'pkg install clang')";
        } else if ("Python".equalsIgnoreCase(language)) {
            return buildPinnedInstallCmd("python") + "\n(Fallback: 'pkg install python')";
        } else if ("Java".equalsIgnoreCase(language)) {
            return buildPinnedInstallCmd("java") + "\n(Fallback: 'pkg install openjdk-21')";
        } else if ("Node.js".equalsIgnoreCase(language)) {
            return buildPinnedInstallCmd("nodejs") + "\n(Fallback: 'pkg install nodejs')";
        }
        return buildPinnedInstallCmd(shellQuote(language.toLowerCase())) + "\n(Fallback: 'pkg install " + language.toLowerCase() + "')";
    }

    public void clearAptLocks() {
        File[] dirs = {
            new File(usrDir, "var/lib/dpkg"),
            new File(usrDir, "var/lib/apt/lists"),
            new File(usrDir, "var/cache/apt/archives")
        };
        for (File d : dirs) {
            if (d.exists() && d.isDirectory()) {
                File[] files = d.listFiles((dir, name) -> name.startsWith("lock"));
                if (files != null) {
                    for (File f : files) {
                        try {
                            f.delete();
                        } catch (Exception ignored) {}
                    }
                }
            }
        }
        File[] locks = {
            new File(usrDir, "var/lib/dpkg/lock-frontend"),
            new File(usrDir, "var/lib/dpkg/lock"),
            new File(usrDir, "var/lib/apt/lists/lock"),
            new File(usrDir, "var/cache/apt/archives/lock")
        };
        for (File f : locks) {
            try {
                if (f.exists()) {
                    f.delete();
                }
            } catch (Exception ignored) {}
        }
    }
}
