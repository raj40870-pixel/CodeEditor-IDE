package com.rajkumar.codereditor.runner;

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
        return "mkdir -p \"$HOME/.bin_cache\" && clang++ -std=c++17 \"" + sourcePath + "\" -o \"" + outputPath + "\" && chmod +x \"" + outputPath + "\"";
    }

    @Override
    public String getRunCommand(String outputPath) {
        String exec = (outputPath.startsWith("/") || outputPath.startsWith("$")) ? "\"" + outputPath + "\"" : "./\"" + outputPath + "\"";
        return "if command -v stdbuf >/dev/null 2>&1; then stdbuf -o0 -e0 " + exec + " 2>/dev/null; else " + exec + "; fi";
    }
}
