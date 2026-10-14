package com.rajkumar.codereditor.terminal;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.system.Os;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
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
        binCacheDir.setExecutable(true, false);
        binCacheDir.setWritable(true, false);
        binCacheDir.setReadable(true, false);
        ensureEssentialLibraries(usrDir);
        fixBinaryPermissions(binDir);
        setupDefaultScripts();
        if (needsExecWorkaround()) {
            setupExecWrappers();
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
        String proot = getProotPath();
        String usr = usrDir.getAbsolutePath();
        String home = homeDir.getAbsolutePath();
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
        if (new File("/apex").exists()) {
            sb.append(" -b ").append(shellQuote("/apex:/apex"));
        }

        if (!isMappedProotPath(prootWorkingDir, "/home")
                && !isMappedProotPath(prootWorkingDir, "/usr")) {
            sb.append(" -b ").append(shellQuote(prootWorkingDir + ":" + prootWorkingDir));
        }

        sb.append(" -w ").append(shellQuote(prootWorkingDir))
          .append(" /system/bin/sh -c 'export TMPDIR=/tmp; export HOME=/home; export PREFIX=/usr; export PATH=/data/data/com.termux/files/usr/bin:/usr/bin:$PATH; export LD_LIBRARY_PATH=/data/data/com.termux/files/usr/lib:/usr/lib:").append(usr).append("/lib:$LD_LIBRARY_PATH; if [ -d /usr/lib/jvm/java-21-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-21-openjdk; elif [ -d /usr/lib/jvm/java-17-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-17-openjdk; fi; if [ -n \"$JAVA_HOME\" ]; then export PATH=$JAVA_HOME/bin:$PATH; export LD_LIBRARY_PATH=$JAVA_HOME/lib:$JAVA_HOME/lib/server:$LD_LIBRARY_PATH; fi; ")
          .append(command.replace("'", "'\\''")).append("'");
        return sb.toString();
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

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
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
     * Checks and restores key shared libraries (like libz.so.1, libLLVM.so) in usr/lib.
     * If broken symlinks or missing files are detected, copies from the real versioned
     * file so the Android dynamic linker can always resolve DT_NEEDED dependencies.
     */
    public static void ensureEssentialLibraries(File usrDir) {
        if (usrDir == null || !usrDir.exists()) return;
        File libDir = new File(usrDir, "lib");
        if (!libDir.exists() || !libDir.isDirectory()) return;

        String[][] essentials = {
            {"libz.so.1", "libz.so.1.3.2", "libz.so"},
            {"libz.so", "libz.so.1.3.2", "libz.so.1"},
            {"libLLVM.so", "libLLVM-21.so"},
            {"libzstd.so.1", "libzstd.so.1.5.7", "libzstd.so"},
            {"libzstd.so", "libzstd.so.1.5.7", "libzstd.so.1"},
            {"liblzma.so.5", "liblzma.so.5.8.4", "liblzma.so"},
            {"liblzma.so", "liblzma.so.5.8.4", "liblzma.so.5"}
        };

        for (String[] pair : essentials) {
            String linkName = pair[0];
            File linkFile = new File(libDir, linkName);
            if (!linkFile.exists() || linkFile.length() == 0) {
                for (int i = 1; i < pair.length; i++) {
                    File target = new File(libDir, pair[i]);
                    if (target.exists() && target.length() > 0) {
                        try {
                            if (linkFile.exists()) linkFile.delete();
                            java.nio.file.Files.copy(target.toPath(), linkFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            linkFile.setReadable(true, false);
                            linkFile.setExecutable(true, false);
                            break;
                        } catch (Exception ignored) {}
                    }
                }
            }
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
                    + "    curl -sL https://raw.githubusercontent.com/raj40870-pixel/library/main/install.sh | sh -s \"$TARGET\"\n"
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

    public String getInstallHelp(String language) {
        if ("C++".equalsIgnoreCase(language) || "C".equalsIgnoreCase(language)) {
            return "curl -sL https://raw.githubusercontent.com/raj40870-pixel/library/main/install.sh | sh -s c_cpp\n(Fallback: 'pkg install clang')";
        } else if ("Python".equalsIgnoreCase(language)) {
            return "curl -sL https://raw.githubusercontent.com/raj40870-pixel/library/main/install.sh | sh -s python\n(Fallback: 'pkg install python')";
        } else if ("Java".equalsIgnoreCase(language)) {
            return "curl -sL https://raw.githubusercontent.com/raj40870-pixel/library/main/install.sh | sh -s java\n(Fallback: 'pkg install openjdk-21')";
        } else if ("Node.js".equalsIgnoreCase(language)) {
            return "curl -sL https://raw.githubusercontent.com/raj40870-pixel/library/main/install.sh | sh -s nodejs\n(Fallback: 'pkg install nodejs')";
        }
        return "curl -sL https://raw.githubusercontent.com/raj40870-pixel/library/main/install.sh | sh -s " + language.toLowerCase() + "\n(Fallback: 'pkg install " + language.toLowerCase() + "')";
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
