package com.rajkumar.codereditor.terminal;

import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class LocalTerminalSession implements TerminalSession {

    private static final String TAG = "LocalTerminal";

    private Process activeProcess;
    private String defaultShell;
    private String defaultCwd;
    private Map<String, String> environment;
    private OutputListener outputListener;
    private volatile boolean isBusy = false;
    private String initError = null;
    private volatile int lastExitCode = 0;
    private final StringBuilder lastOutputBuffer = new StringBuilder();

    public int getLastExitCode() {
        return lastExitCode;
    }

    public String getLastOutput() {
        synchronized (lastOutputBuffer) {
            return lastOutputBuffer.toString();
        }
    }

    public LocalTerminalSession(String shell, String cwd, Map<String, String> environment) {
        this.defaultShell = shell;
        this.defaultCwd = cwd;
        this.environment = environment;
    }

    public LocalTerminalSession(String shell, String cwd) {
        this(shell, cwd, null);
    }

    @Override
    public void setOutputListener(OutputListener listener) {
        this.outputListener = listener;
    }

    @Override
    public boolean isBusy() {
        return isBusy && activeProcess != null && isAlive(activeProcess);
    }

    private boolean isAlive(Process p) {
        try {
            p.exitValue();
            return false;
        } catch (IllegalThreadStateException e) {
            return true;
        }
    }

    public void restart(String newShell, String newCwd, Map<String, String> newEnv) {
        stop();
        this.defaultShell = newShell;
        this.defaultCwd = newCwd;
        this.environment = newEnv;
        this.initError = null;
    }

    @Override
    public synchronized void execute(String command, String workingDir, Runnable onComplete) {
        if (isBusy()) {
            if (outputListener != null) {
                outputListener.onOutput("\u001B[33m[Warning: A process is already running. Type input or tap STOP/CLEAR to terminate.]\u001B[0m\n");
            }
            if (onComplete != null) onComplete.run();
            return;
        }

        isBusy = true;
        lastExitCode = 0;
        synchronized (lastOutputBuffer) {
            lastOutputBuffer.setLength(0);
        }

        new Thread(() -> {
            try {
                // Determine shell to use
                String shellPath = defaultShell;
                if (shellPath == null || !new File(shellPath).exists()) {
                    shellPath = "/system/bin/sh";
                }

                // Determine working directory
                File workDir = null;
                if (workingDir != null && !workingDir.isEmpty()) {
                    workDir = new File(workingDir);
                }
                if (workDir == null || !workDir.exists() || !workDir.isDirectory()) {
                    if (defaultCwd != null && !defaultCwd.isEmpty()) {
                        workDir = new File(defaultCwd);
                    }
                }
                if (workDir != null && !workDir.exists()) {
                    workDir.mkdirs();
                }

                // Try to start process with configured shell first
                Process process = null;
                boolean usedFallbackShell = false;
                try {
                    ProcessBuilder pb = new ProcessBuilder(shellPath, "-c", command);
                    if (workDir != null && workDir.exists()) {
                        pb.directory(workDir);
                    }
                    if (environment != null && !environment.isEmpty()) {
                        pb.environment().putAll(environment);
                    }
                    pb.redirectErrorStream(true);
                    process = pb.start();
                } catch (IOException e) {
                    // Shell execution failed — likely SELinux blocking bash from filesDir
                    // Fall back to /system/bin/sh which is always executable
                    if (!shellPath.equals("/system/bin/sh")) {
                        Log.w(TAG, "Shell '" + shellPath + "' blocked (SELinux?), falling back to /system/bin/sh: " + e.getMessage());
                        shellPath = "/system/bin/sh";
                        usedFallbackShell = true;
                        ProcessBuilder pb = new ProcessBuilder(shellPath, "-c", command);
                        if (workDir != null && workDir.exists()) {
                            pb.directory(workDir);
                        }
                        if (environment != null && !environment.isEmpty()) {
                            pb.environment().putAll(environment);
                        }
                        pb.redirectErrorStream(true);
                        process = pb.start();
                    } else {
                        throw e;
                    }
                }

                long startMs = System.currentTimeMillis();
                activeProcess = process;

                // Live read stdout + stderr with immediate flushing
                try (InputStream in = activeProcess.getInputStream();
                     InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    char[] buf = new char[512];
                    int read;
                    while ((read = reader.read(buf)) != -1) {
                        String chunk = new String(buf, 0, read);
                        synchronized (lastOutputBuffer) {
                            if (lastOutputBuffer.length() < 16384) {
                                lastOutputBuffer.append(chunk);
                            }
                        }
                        if (outputListener != null) {
                            outputListener.onOutput(chunk);
                        }
                    }
                }

                int exitCode = activeProcess.waitFor();
                lastExitCode = exitCode;
                long elapsedMs = System.currentTimeMillis() - startMs;
                double elapsedSec = elapsedMs / 1000.0;
                String timeFormatted = String.format(java.util.Locale.US, "%.2fs", elapsedSec);

                if (outputListener != null) {
                    if (exitCode == 0) {
                        outputListener.onOutput("\n\u001B[32m[⚡ Finished in " + timeFormatted + " | Exit code 0]\u001B[0m\n");
                    } else {
                        outputListener.onOutput("\n\u001B[33m[⚡ Finished in " + timeFormatted + " | Exit code " + exitCode + "]\u001B[0m\n");
                    }
                }

            } catch (Exception e) {
                lastExitCode = -1;
                Log.e(TAG, "Command execution error", e);
                initError = e.getMessage();
                if (outputListener != null) {
                    String errMsg = e.getMessage() != null ? e.getMessage() : "Unknown error";
                    synchronized (lastOutputBuffer) {
                        if (lastOutputBuffer.length() < 16384) {
                            lastOutputBuffer.append(errMsg);
                        }
                    }
                    // Provide helpful error message for SELinux-related failures
                    if (errMsg.contains("Permission denied") || errMsg.contains("EACCES")) {
                        outputListener.onOutput("\n\u001B[31m[SELinux Error: Binary execution blocked. The Linux environment may need reinstallation.]\u001B[0m\n");
                    } else {
                        outputListener.onOutput("\n\u001B[31m[Execution Error: " + errMsg + "]\u001B[0m\n");
                    }
                }
            } finally {
                isBusy = false;
                activeProcess = null;
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        }).start();
    }

    @Override
    public void write(String data) {
        if (data != null) {
            write(data.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Override
    public void write(byte[] data) {
        if (activeProcess != null && isAlive(activeProcess) && data != null) {
            try {
                OutputStream os = activeProcess.getOutputStream();
                os.write(data);
                os.flush();
            } catch (IOException e) {
                Log.w(TAG, "Error writing to process stdin", e);
            }
        }
    }

    public void sendCtrlC() {
        stop();
        if (outputListener != null) {
            outputListener.onOutput("\n^C\n\u001B[31m[Process interrupted]\u001B[0m\n");
        }
    }

    @Override
    public void resize(int rows, int cols) {}

    @Override
    public void stop() {
        if (activeProcess != null) {
            try {
                activeProcess.destroyForcibly();
            } catch (Exception ignored) {}
            activeProcess = null;
        }
        isBusy = false;
    }

    @Override
    public InputStream getInputStream() {
        return activeProcess != null ? activeProcess.getInputStream() : null;
    }

    @Override
    public OutputStream getOutputStream() {
        return activeProcess != null ? activeProcess.getOutputStream() : null;
    }

    @Override
    public String getInitError() {
        return initError;
    }
}
