package com.rajkumar.codereditor.runner;

public class GoRunner implements LanguageRunner {
    @Override
    public String getLanguageName() {
        return "Go";
    }

    @Override
    public boolean isToolchainInstalled() {
        return true;
    }

    @Override
    public String getVersionCommand() {
        return "go version";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        return null;
    }

    @Override
    public String getRunCommand(String sourcePath) {
        return "chmod -R 755 \"$PREFIX/lib/go\" 2>/dev/null; (cd \"$HOME\" && mkdir -p .bin_cache .bin_cache/go-build .bin_cache/go-tmp) && GOCACHE=\"$HOME/.bin_cache/go-build\" GOTMPDIR=\"$HOME/.bin_cache/go-tmp\" go build -o \"$HOME/.bin_cache/go_out\" \"" + sourcePath + "\" && chmod +x \"$HOME/.bin_cache/go_out\" && \"$HOME/.bin_cache/go_out\"";
    }
}
