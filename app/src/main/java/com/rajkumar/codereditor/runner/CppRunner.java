package com.rajkumar.codereditor.runner;

import com.rajkumar.codereditor.terminal.TermuxEnvironment;

public class CppRunner implements LanguageRunner {
    @Override
    public String getLanguageName() {
        return "C++";
    }

    @Override
    public boolean isToolchainInstalled() {
        return true; 
    }

    @Override
    public String getVersionCommand() {
        return "clang++ --version";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        String qSrc = TermuxEnvironment.shellQuotePath(sourcePath);
        String qOut = TermuxEnvironment.shellQuotePath(outputPath);
        return "mkdir -p \"$HOME/.bin_cache\" && clang++ -std=c++17 " + qSrc + " -o " + qOut + " && chmod +x " + qOut;
    }

    @Override
    public String getRunCommand(String outputPath) {
        String exec = (outputPath.startsWith("/") || outputPath.startsWith("$"))
                ? TermuxEnvironment.shellQuotePath(outputPath)
                : "./" + TermuxEnvironment.shellQuotePath(outputPath);
        return "if command -v stdbuf >/dev/null 2>&1; then stdbuf -o0 -e0 " + exec + "; else " + exec + "; fi";
    }
}
