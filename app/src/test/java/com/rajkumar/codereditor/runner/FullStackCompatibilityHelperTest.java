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
    public void detectsDesktopNativePackagesInPackageJson() {
        String pkg = "{\"dependencies\":{\"express\":\"^5.0.0\",\"canvas\":\"^3.2.3\",\"puppeteer\":\"^22.0.0\"}}";
        var issues = FullStackCompatibilityHelper.scanPackageJsonContent(pkg);
        assertEquals(2, issues.size());
        assertEquals("canvas", issues.get(0).item);
        assertEquals("puppeteer", issues.get(1).item);
    }

    @Test
    public void allowsPureJsFullStackPackages() {
        String pkg = "{\"dependencies\":{\"react\":\"^18.3.1\",\"express\":\"^4.21.2\",\"bcryptjs\":\"^2.4.3\",\"pdf-lib\":\"^1.17.1\"}}";
        var issues = FullStackCompatibilityHelper.scanPackageJsonContent(pkg);
        assertTrue(issues.isEmpty());
    }

    @Test
    public void resolvesViteDevScriptToDirectNodeInvocation() {
        String pkg = "{\"scripts\":{\"dev\":\"vite\"}}";
        String cmd = FullStackCompatibilityHelper.resolveSafeStartCommand(null, pkg);
        assertEquals("node ./node_modules/vite/bin/vite.js --port 3000 --host 127.0.0.1", cmd);
    }

    @Test
    public void deepScanDetectsSourceImportsAndWindowsScriptsRecursively() throws Exception {
        File root = tmp.newFolder("convertai");
        File backendUtils = new File(root, "backend/utils");
        assertTrue(backendUtils.mkdirs());
        Files.write(
                new File(root, "package.json").toPath(),
                "{\"scripts\":{\"dev\":\"vite\",\"dev:all\":\"start /B npm run backend\"},\"dependencies\":{\"react\":\"^19.0.0\",\"express\":\"^5.0.0\"}}".getBytes(StandardCharsets.UTF_8)
        );
        Files.write(
                new File(backendUtils, "NodeCanvasFactory.js").toPath(),
                "import { createCanvas } from 'canvas';\nimport { execSync } from 'child_process';\nexecSync('libreoffice --headless');".getBytes(StandardCharsets.UTF_8)
        );

        FullStackCompatibilityHelper.ScanReport report = FullStackCompatibilityHelper.deepScanProject(root);
        assertFalse(report.isCompatible());
        assertEquals(2, report.filesScanned);
        assertTrue(report.detectedStack.contains("React"));
        assertTrue(report.detectedStack.contains("Express"));
        assertTrue(report.issues.stream().anyMatch(i -> "canvas".equals(i.item) && i.filePath.contains("NodeCanvasFactory.js")));
        assertTrue(report.issues.stream().anyMatch(i -> "libreoffice".equals(i.item)));
        assertTrue(report.issues.stream().anyMatch(i -> "start /B".equals(i.item)));
    }
}
