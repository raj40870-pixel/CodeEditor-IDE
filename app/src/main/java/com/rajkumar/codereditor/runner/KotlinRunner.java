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
        return "chmod -R 755 /usr/lib/jvm /usr/opt/kotlin 2>/dev/null; export KOTLIN_HOME=\"$(if [ -d /usr/opt/kotlin ]; then echo /usr/opt/kotlin; elif [ -d \"$PREFIX/opt/kotlin\" ]; then echo \"$PREFIX/opt/kotlin\"; else echo \"$PREFIX\"; fi)\" && bash \"$(if [ -f \"$KOTLIN_HOME/bin/kotlinc\" ]; then echo \"$KOTLIN_HOME/bin/kotlinc\"; else command -v kotlinc 2>/dev/null || echo \"kotlinc\"; fi)\" -version";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        return "chmod -R 755 /usr/lib/jvm /usr/opt/kotlin 2>/dev/null; mkdir -p \"$HOME/.bin_cache\" && export KOTLIN_HOME=\"$(if [ -d /usr/opt/kotlin ]; then echo /usr/opt/kotlin; elif [ -d \"$PREFIX/opt/kotlin\" ]; then echo \"$PREFIX/opt/kotlin\"; else echo \"$PREFIX\"; fi)\" && bash \"$(if [ -f \"$KOTLIN_HOME/bin/kotlinc\" ]; then echo \"$KOTLIN_HOME/bin/kotlinc\"; else command -v kotlinc 2>/dev/null || echo \"kotlinc\"; fi)\" -J-Djansi.graceful=true -J-Djansi.passthrough=true -J-Dkotlin.colors.enabled=false \"" + sourcePath + "\" -include-runtime -d \"$HOME/.bin_cache/app.jar\"";
    }

    @Override
    public String getRunCommand(String outputPath) {
        return "chmod -R 755 /usr/lib/jvm /usr/opt/kotlin 2>/dev/null; java -jar \"$HOME/.bin_cache/app.jar\"";
    }
}
