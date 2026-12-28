package com.rajkumar.codereditor.runner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FullStackCompatibilityHelperTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void flagsBackendPackagesAsUnsupportedOnMobile() throws Exception {
        File dir = tmp.newFolder("backend-app");
        Files.write(
                new File(dir, "package.json").toPath(),
                "{\"dependencies\":{\"express\":\"^5.0.0\",\"mongoose\":\"^8.0.0\"}}".getBytes(StandardCharsets.UTF_8)
        );
        FullStackCompatibilityHelper.ScanReport report = FullStackCompatibilityHelper.checkFrontendCompatibility(dir);
        assertFalse(report.isCompatible());
        assertEquals(2, report.issues.size());
        assertEquals("express", report.issues.get(0).item);
        assertEquals("mongoose", report.issues.get(1).item);
    }

    @Test
    public void flagsServerJsEntryAsBackend() throws Exception {
        File dir = tmp.newFolder("server-entry");
        Files.write(new File(dir, "package.json").toPath(), "{\"dependencies\":{\"react\":\"^18.3.1\"}}".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(dir, "server.ts").toPath(), "console.log('server');".getBytes(StandardCharsets.UTF_8));
        FullStackCompatibilityHelper.ScanReport report = FullStackCompatibilityHelper.checkFrontendCompatibility(dir);
        assertFalse(report.isCompatible());
        assertTrue(report.issues.stream().anyMatch(i -> "server.ts".equals(i.item)));
    }

    @Test
    public void allowsPureFrontendReactViteProject() throws Exception {
        File dir = tmp.newFolder("frontend-app");
        Files.write(
                new File(dir, "package.json").toPath(),
                "{\"dependencies\":{\"react\":\"^18.3.1\",\"react-dom\":\"^18.3.1\"},\"devDependencies\":{\"vite\":\"^6.0.0\",\"tailwindcss\":\"^4.0.0\"}}".getBytes(StandardCharsets.UTF_8)
        );
        FullStackCompatibilityHelper.ScanReport report = FullStackCompatibilityHelper.checkFrontendCompatibility(dir);
        assertTrue(report.isCompatible());
        assertTrue(report.detectedStack.contains("React"));
        assertTrue(report.detectedStack.contains("Vite"));
    }

    @Test
    public void resolvesViteDevScriptToDirectNodeInvocation() {
        assertEquals(
                "node ./node_modules/vite/bin/vite.js --port 3000 --host 127.0.0.1",
                FullStackCompatibilityHelper.resolveSafeStartCommand(null, "{\"scripts\":{\"dev\":\"vite\"}}")
        );
    }
}
