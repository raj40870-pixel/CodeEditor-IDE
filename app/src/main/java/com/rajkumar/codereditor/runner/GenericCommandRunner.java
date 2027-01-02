package com.rajkumar.codereditor.runner;

import com.rajkumar.codereditor.terminal.TermuxEnvironment;

/**
 * Reusable command-based LanguageRunner for Termux CLI compilers and interpreters.
 */
public class GenericCommandRunner implements LanguageRunner {

    private final String languageName;
    private final String versionCommand;
    private final String compileTemplate;
    private final String runTemplate;

    public GenericCommandRunner(String languageName, String versionCommand, String compileTemplate, String runTemplate) {
        this.languageName = languageName;
        this.versionCommand = versionCommand;
        this.compileTemplate = compileTemplate;
        this.runTemplate = runTemplate;
    }

    @Override
    public String getLanguageName() {
        return languageName;
    }

    @Override
    public boolean isToolchainInstalled() {
        return true;
    }

    @Override
    public String getVersionCommand() {
        return versionCommand;
    }

    @Override
    public String getCompileCommand(String sourcePath, String outputPath) {
        if (compileTemplate == null) return null;
        return compileTemplate
                .replace("{src}", TermuxEnvironment.shellQuotePath(sourcePath))
                .replace("{out}", TermuxEnvironment.shellQuotePath(outputPath));
    }

    @Override
    public String getRunCommand(String targetPath) {
        String quoted = TermuxEnvironment.shellQuotePath(targetPath);
        return runTemplate.replace("{src}", quoted).replace("{out}", quoted);
    }
}
