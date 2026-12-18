package com.rajkumar.codereditor.runner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.rajkumar.codereditor.terminal.ToolchainInstaller;

import org.junit.Test;

public class LanguageRoutingFixTest {

    private final RunManager runManager = new RunManager();

    @Test
    public void schemeFilesRouteToGuileNotRacket() {
        assertEquals("Guile", runManager.getRunnerForFile("main.scm").getLanguageName());
        assertEquals("Guile", runManager.getRunnerForFile("main.guile").getLanguageName());
        assertEquals("Racket", runManager.getRunnerForFile("main.rkt").getLanguageName());
    }

    @Test
    public void bunRunnerRunsDotBunFilesThroughTsLoader() {
        String cmd = runManager.getRunnerForFile("index.bun").getRunCommand("index.bun");
        assertTrue(cmd.contains("*.bun)"));
        assertTrue(cmd.contains("bun_main.ts"));
        assertTrue(cmd.contains("bun run"));
        assertTrue(cmd.contains("TMPDIR=\"$HOME/.bin_cache/tmp\""));
    }

    @Test
    public void tclRunnerFindsTclShAndLibrary() {
        String cmd = runManager.getRunnerForFile("script.tcl").getRunCommand("script.tcl");
        assertTrue(cmd.contains("TCL_LIBRARY"));
        assertTrue(cmd.contains("command -v tclsh"));
        assertTrue(cmd.contains("tclsh9.1"));
    }

    @Test
    public void groovyRunnerFallsBackToOptPath() {
        String cmd = runManager.getRunnerForFile("Main.groovy").getRunCommand("Main.groovy");
        assertTrue(cmd.contains("command -v groovy"));
        assertTrue(cmd.contains("$PREFIX/opt/groovy/bin/groovy"));
        assertTrue(cmd.contains("JAVA_HOME"));
    }

    @Test
    public void octaveRunnerSetsTempDirAndFindsBinary() {
        String cmd = runManager.getRunnerForFile("main.m").getRunCommand("main.m");
        assertEquals("Octave", runManager.getRunnerForFile("main.m").getLanguageName());
        assertTrue(cmd.contains("TMPDIR=\"$HOME/.bin_cache/tmp\""));
        assertTrue(cmd.contains("octave-cli"));
        assertTrue(cmd.contains("--no-init-file"));
    }

    @Test
    public void phpRunnerSetsPhpRcWhenPresent() {
        String cmd = new PhpRunner().getRunCommand("index.php");
        assertTrue(cmd.contains("PHPRC"));
        assertTrue(cmd.contains("php "));
    }

    @Test
    public void deadSqlTargetsAreNoLongerResolvable() {
        assertNull(ToolchainInstaller.normalizeTarget("sqlite"));
        assertNull(ToolchainInstaller.normalizeTarget("postgresql"));
        assertNull(ToolchainInstaller.normalizeTarget("mariadb"));
        assertNull(ToolchainInstaller.normalizeTarget("sql"));
    }

    @Test
    public void typescriptMapsToDenoNotNode() {
        assertEquals("deno", ToolchainInstaller.normalizeTarget("ts"));
        assertEquals("deno", ToolchainInstaller.normalizeTarget("typescript"));
    }
}
