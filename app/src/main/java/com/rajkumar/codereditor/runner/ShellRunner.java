package com.rajkumar.codereditor.runner;

public class ShellRunner implements LanguageRunner {
    @Override
    public String getLanguageName() {
        return "Shell";
    }

    @Override
    public boolean isToolchainInstalled() {
        return true;
    }

    @Override
    public String getVersionCommand() {
        return "if command -v bash >/dev/null 2>&1; then bash --version; else sh --version 2>/dev/null || echo \"Shell: /system/bin/sh\"; fi";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        return null; // Shell is interpreted
    }

    @Override
    public String getRunCommand(String sourcePath) {
        return "if command -v bash >/dev/null 2>&1; then bash \"" + sourcePath + "\"; else sh \"" + sourcePath + "\"; fi";
    }
}
