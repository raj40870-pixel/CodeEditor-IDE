package com.rajkumar.codereditor.runner;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Automatic environment & linker self-healer with pre-run prevention,
 * user-code syntax error guardrails, loop-proof fix tracking, and local memory.
 */
public class SmartFixer {

    public static final int MAX_DISTINCT_FIXES = 2;

    public static final String FIX_MATH_LIB = "FIX_MATH_LIB";
    public static final String FIX_PTHREAD = "FIX_PTHREAD";
    public static final String FIX_DL = "FIX_DL";
    public static final String FIX_CHMOD = "FIX_CHMOD";
    public static final String FIX_TMPDIR = "FIX_TMPDIR";
    public static final String FIX_LD_PATH = "FIX_LD_PATH";
    public static final String FIX_PATH = "FIX_PATH";
    public static final String FIX_APT_LOCK = "FIX_APT_LOCK";

    private static final String PREFS_NAME = "smart_fixer_prefs";
    private static final String KEY_PREFIX = "learned_";

    private static final Pattern MATH_SYMBOL_ERR = Pattern.compile(
            "(undefined symbol|undefined reference to).*\\b(pow|sqrt|sin|cos|tan|log|log10|exp|ceil|floor|round|fabs|fmod|atan|atan2|asin|acos|hypot)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PTHREAD_ERR = Pattern.compile(
            "(undefined symbol|undefined reference to).*pthread_",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern DL_ERR = Pattern.compile(
            "(undefined symbol|undefined reference to).*\\bdl(open|sym|close|error)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern TMP_ERR = Pattern.compile(
            "(No such file or directory.*(/tmp|TMPDIR|\\.bin_cache)|Read-only file system.*tmp|Permission denied.*/tmp)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern LD_ERR = Pattern.compile(
            "(cannot open shared object file|library .* not found|CANNOT LINK EXECUTABLE)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern APT_LOCK_ERR = Pattern.compile(
            "(Could not get lock|dpkg was interrupted|Unable to lock the administration directory)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern USER_CODE_ERR = Pattern.compile(
            "(syntax error|expected ';'|expected '\\)'|expected '\\}'|expected expression|"
                    + "IndentationError:|SyntaxError:|NameError:|TypeError:|ValueError:|ZeroDivisionError:|"
                    + "NullPointerException|ArrayIndexOutOfBoundsException|"
                    + "error: cannot find symbol|error: ';' expected|error: class, interface, or enum expected|"
                    + "use of undeclared identifier)",
            Pattern.CASE_INSENSITIVE
    );

    public static class FixResult {
        public final String fixId;
        public final String description;
        public final String patchedCommand;

        public FixResult(String fixId, String description, String patchedCommand) {
            this.fixId = fixId;
            this.description = description;
            this.patchedCommand = patchedCommand;
        }
    }

    /**
     * Pre-run prevention: applies previously learned fixes and safe TMPDIR defaults
     * before the command runs so app/environment errors are prevented up front.
     */
    public static String prepareCommand(Context ctx, String langKey, String command) {
        if (command == null || command.trim().isEmpty()) return command;
        String prepared = command;

        if (ctx != null && langKey != null && !langKey.isEmpty()) {
            SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            Set<String> learned = prefs.getStringSet(KEY_PREFIX + langKey.toLowerCase(Locale.US), null);
            if (learned != null) {
                for (String fixId : learned) {
                    prepared = applyFixById(fixId, prepared);
                }
            }
        }
        return prepared;
    }

    /**
     * Returns true when output clearly indicates a user coding / syntax / logic error.
     * SmartFixer never intercepts or retries user code errors.
     */
    public static boolean isUserCodeError(String output) {
        if (output == null || output.isEmpty()) return false;
        return USER_CODE_ERR.matcher(output).find();
    }

    /**
     * Analyzes a failed run (exitCode != 0) and returns a loop-safe fix if it is
     * an environment/linker/permission issue, or null if it should not be retried.
     */
    public static FixResult analyzeAndFix(
            String command,
            int exitCode,
            String output,
            Set<String> appliedFixes
    ) {
        if (command == null || command.trim().isEmpty()) return null;
        if (exitCode == 0 || exitCode == 130) return null;
        if (appliedFixes != null && appliedFixes.size() >= MAX_DISTINCT_FIXES) return null;

        String out = output != null ? output : "";
        if (isUserCodeError(out)) return null;

        if (canApply(FIX_MATH_LIB, appliedFixes) && MATH_SYMBOL_ERR.matcher(out).find()) {
            String patched = applyFixById(FIX_MATH_LIB, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_MATH_LIB, "Added math linker flag (-lm)", patched);
            }
        }

        if (canApply(FIX_PTHREAD, appliedFixes) && PTHREAD_ERR.matcher(out).find()) {
            String patched = applyFixById(FIX_PTHREAD, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_PTHREAD, "Added POSIX thread flag (-lpthread)", patched);
            }
        }

        if (canApply(FIX_DL, appliedFixes) && DL_ERR.matcher(out).find()) {
            String patched = applyFixById(FIX_DL, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_DL, "Added dynamic loader flag (-ldl)", patched);
            }
        }

        if (canApply(FIX_TMPDIR, appliedFixes) && TMP_ERR.matcher(out).find()) {
            String patched = applyFixById(FIX_TMPDIR, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_TMPDIR, "Configured writable TMPDIR cache", patched);
            }
        }

        if (canApply(FIX_LD_PATH, appliedFixes) && LD_ERR.matcher(out).find()) {
            String patched = applyFixById(FIX_LD_PATH, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_LD_PATH, "Exported $PREFIX/lib library path", patched);
            }
        }

        if (canApply(FIX_CHMOD, appliedFixes) && (exitCode == 126 || out.contains("Permission denied"))) {
            String patched = applyFixById(FIX_CHMOD, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_CHMOD, "Repaired executable permissions (chmod)", patched);
            }
        }

        if (canApply(FIX_PATH, appliedFixes) && (exitCode == 127 || out.contains("command not found"))) {
            String patched = applyFixById(FIX_PATH, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_PATH, "Added Termux/opt bin directories to PATH", patched);
            }
        }

        if (canApply(FIX_APT_LOCK, appliedFixes) && APT_LOCK_ERR.matcher(out).find()) {
            String patched = applyFixById(FIX_APT_LOCK, command);
            if (!patched.equals(command)) {
                return new FixResult(FIX_APT_LOCK, "Cleared stale dpkg/apt lock", patched);
            }
        }

        return null;
    }

    /**
     * Persists fixes that resolved an environment error for this language so future runs
     * prevent the error before execution.
     */
    public static void recordSuccess(Context ctx, String langKey, Set<String> appliedFixes) {
        if (ctx == null || langKey == null || langKey.isEmpty() || appliedFixes == null || appliedFixes.isEmpty()) {
            return;
        }
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String key = KEY_PREFIX + langKey.toLowerCase(Locale.US);
        Set<String> existing = prefs.getStringSet(key, new HashSet<>());
        Set<String> updated = new HashSet<>(existing != null ? existing : new HashSet<>());
        updated.addAll(appliedFixes);
        prefs.edit().putStringSet(key, updated).apply();
    }

    private static boolean canApply(String fixId, Set<String> appliedFixes) {
        return appliedFixes == null || !appliedFixes.contains(fixId);
    }

    static String applyFixById(String fixId, String command) {
        if (command == null) return null;
        switch (fixId) {
            case FIX_MATH_LIB:
                return injectLinkerFlag(command, "-lm");
            case FIX_PTHREAD:
                return injectLinkerFlag(command, "-lpthread");
            case FIX_DL:
                return injectLinkerFlag(command, "-ldl");
            case FIX_TMPDIR:
                if (command.contains("TMPDIR=\"$HOME/.bin_cache/tmp\"")) return command;
                return "mkdir -p \"$HOME/.bin_cache/tmp\" && export TMPDIR=\"$HOME/.bin_cache/tmp\" TEMP=\"$HOME/.bin_cache/tmp\" TMP=\"$HOME/.bin_cache/tmp\" && " + command;
            case FIX_LD_PATH:
                if (command.contains("LD_LIBRARY_PATH=\"$PREFIX/lib:")) return command;
                return "export LD_LIBRARY_PATH=\"$PREFIX/lib:$PREFIX/lib64:$LD_LIBRARY_PATH\" && " + command;
            case FIX_PATH:
                if (command.contains("$PREFIX/bin:$PATH")) return command;
                return "export PATH=\"$PREFIX/bin:$PREFIX/lib/dart-sdk/bin:$PREFIX/opt/groovy/bin:$PATH\" && " + command;
            case FIX_CHMOD:
                if (command.contains("chmod -R 755 \"$HOME/.bin_cache\"")) return command;
                return "chmod -R 755 \"$HOME/.bin_cache\" \"$PREFIX/bin\" 2>/dev/null; " + command;
            case FIX_APT_LOCK:
                if (command.contains("dpkg --configure -a")) return command;
                return "rm -f \"$PREFIX/var/lib/dpkg/lock\"* \"$PREFIX/var/cache/apt/archives/lock\" 2>/dev/null; dpkg --configure -a 2>/dev/null; " + command;
            default:
                return command;
        }
    }

    private static String injectLinkerFlag(String command, String flag) {
        if (command.contains(" " + flag + " ") || command.endsWith(" " + flag)) {
            return command;
        }
        // Insert flag right before " -o " in clang/clang++/gcc/g++ commands
        if (command.contains(" -o ")) {
            return command.replaceFirst(" -o ", " " + flag + " -o ");
        }
        return command;
    }
}
