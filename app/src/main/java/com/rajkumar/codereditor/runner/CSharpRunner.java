package com.rajkumar.codereditor.runner;

public class CSharpRunner implements LanguageRunner {
    @Override
    public String getLanguageName() {
        return "C#";
    }

    @Override
    public boolean isToolchainInstalled() {
        return true;
    }

    @Override
    public String getVersionCommand() {
        return "mono --version";
    }

    private String toExePath(String path) {
        String base = path.contains(".") ? path.substring(0, path.lastIndexOf('.')) : path;
        if (base.contains("/")) {
            base = base.substring(base.lastIndexOf('/') + 1);
        }
        return "$HOME/.bin_cache/" + base + ".exe";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        String exe = toExePath(outputPath != null && !outputPath.isEmpty() ? outputPath : sourcePath);
        return "mkdir -p \"$HOME/.bin_cache\" && export MONO_PATH=\"$(if [ -f /usr/lib/mono/4.5/mcs.exe ]; then echo /usr/lib/mono/4.5; elif [ -f \"$PREFIX/lib/mono/4.5/mcs.exe\" ]; then echo \"$PREFIX/lib/mono/4.5\"; elif [ -f /data/data/com.termux/files/usr/lib/mono/4.5/mcs.exe ]; then echo /data/data/com.termux/files/usr/lib/mono/4.5; else echo \"$PREFIX/lib/mono/4.5\"; fi)\" && if [ -f \"$MONO_PATH/mcs.exe\" ]; then mono \"$MONO_PATH/mcs.exe\" \"" + sourcePath + "\" -out:\"" + exe + "\"; else mcs \"" + sourcePath + "\" -out:\"" + exe + "\"; fi";
    }

    @Override
    public String getRunCommand(String sourceOrOutputPath) {
        return "mono \"" + toExePath(sourceOrOutputPath) + "\"";
    }
}
