package com.rajkumar.codereditor.runner;

public class PhpRunner implements LanguageRunner {
    @Override
    public String getLanguageName() {
        return "PHP";
    }

    @Override
    public boolean isToolchainInstalled() {
        return true;
    }

    @Override
    public String getVersionCommand() {
        return "php -v";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        return null;
    }

    @Override
    public String getRunCommand(String sourcePath) {
        return "export LD_LIBRARY_PATH=\"$PREFIX/lib:/usr/lib:/data/data/com.termux/files/usr/lib:$LD_LIBRARY_PATH\" && if [ -f \"$PREFIX/lib/php.ini\" ]; then export PHPRC=\"$PREFIX/lib/php.ini\"; fi && if command -v php >/dev/null 2>&1; then php \"" + sourcePath + "\"; else echo 'PHP is not installed'; exit 127; fi";
    }
}
