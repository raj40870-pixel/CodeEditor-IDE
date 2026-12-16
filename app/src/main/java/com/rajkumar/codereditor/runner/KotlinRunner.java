package com.rajkumar.codereditor.runner;

public class KotlinRunner implements LanguageRunner {
    @Override
    public String getLanguageName() {
        return "Kotlin";
    }

    @Override
    public boolean isToolchainInstalled() {
        return true;
    }

    @Override
    public String getVersionCommand() {
        return "chmod -R 755 /usr/lib/jvm /usr/opt/kotlin 2>/dev/null; export KOTLIN_HOME=\"$(if [ -d /usr/opt/kotlin ]; then echo /usr/opt/kotlin; elif [ -d \"$PREFIX/opt/kotlin\" ]; then echo \"$PREFIX/opt/kotlin\"; elif [ -d /data/data/com.termux/files/usr/opt/kotlin ]; then echo /data/data/com.termux/files/usr/opt/kotlin; else echo \"$PREFIX\"; fi)\" && if [ -f \"$KOTLIN_HOME/lib/kotlin-compiler.jar\" ]; then java -jar \"$KOTLIN_HOME/lib/kotlin-compiler.jar\" -version; else kotlinc -version 2>/dev/null || echo \"Kotlin 2.x\"; fi";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        return "chmod -R 755 /usr/lib/jvm /usr/opt/kotlin 2>/dev/null; mkdir -p \"$HOME/.bin_cache\" && export KOTLIN_HOME=\"$(if [ -d /usr/opt/kotlin ]; then echo /usr/opt/kotlin; elif [ -d \"$PREFIX/opt/kotlin\" ]; then echo \"$PREFIX/opt/kotlin\"; elif [ -d /data/data/com.termux/files/usr/opt/kotlin ]; then echo /data/data/com.termux/files/usr/opt/kotlin; else echo \"$PREFIX\"; fi)\" && if [ -f \"$KOTLIN_HOME/lib/kotlin-compiler.jar\" ]; then java -Djansi.graceful=true -Djansi.passthrough=true -Dkotlin.colors.enabled=false -jar \"$KOTLIN_HOME/lib/kotlin-compiler.jar\" \"" + sourcePath + "\" -include-runtime -d \"$HOME/.bin_cache/app.jar\"; else kotlinc -include-runtime -d \"$HOME/.bin_cache/app.jar\" \"" + sourcePath + "\"; fi";
    }

    @Override
    public String getRunCommand(String outputPath) {
        return "chmod -R 755 /usr/lib/jvm /usr/opt/kotlin 2>/dev/null; java -jar \"$HOME/.bin_cache/app.jar\"";
    }
}
