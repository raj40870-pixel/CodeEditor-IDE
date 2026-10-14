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
        return "kotlinc -version";
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        return "mkdir -p \"$HOME/.bin_cache\" && export KOTLIN_HOME=\"$(if [ -d /usr/opt/kotlin ]; then echo /usr/opt/kotlin; elif [ -d \"$PREFIX/opt/kotlin\" ]; then echo \"$PREFIX/opt/kotlin\"; else echo \"$PREFIX\"; fi)\" && kotlinc -J-Djansi.graceful=true -J-Djansi.passthrough=true -J-Dkotlin.colors.enabled=false \"" + sourcePath + "\" -include-runtime -d \"$HOME/.bin_cache/app.jar\"";
    }

    @Override
    public String getRunCommand(String outputPath) {
        return "java -jar \"$HOME/.bin_cache/app.jar\"";
    }
}
