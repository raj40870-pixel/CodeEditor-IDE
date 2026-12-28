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
        String pkg = "{\n  \"dependencies\": {\n    \"express\": \"^5.0.0\",\n    \"canvas\": \"^3.2.3\",\n    \"puppeteer\": \"^22.0.0\"\n  }\n}";
        var issues = FullStackCompatibilityHelper.scanPackageJsonContent(pkg);
        assertEquals(2, issues.size());
        assertEquals("canvas", issues.get(0).item);
        assertEquals(4, issues.get(0).lineNumber);
        assertTrue(issues.get(0).matchedSnippet.contains("\"canvas\""));
        assertEquals("puppeteer", issues.get(1).item);
        assertEquals(5, issues.get(1).lineNumber);
    }

    @Test
    public void allowsPureJsFullStackPackages() {
        String pkg = "{\"dependencies\":{\"react\":\"^18.3.1\",\"express\":\"^4.21.2\",\"bcryptjs\":\"^2.4.3\",\"pdf-lib\":\"^1.17.1\"}}";
        var issues = FullStackCompatibilityHelper.scanPackageJsonContent(pkg);
        assertTrue(issues.isEmpty());
    }

    @Test
    public void ignoresBcryptjsBinEntryInPackageLock() {
        String lock = "{\"packages\":{\"node_modules/bcryptjs\":{\"version\":\"3.0.3\",\"bin\":{\"bcrypt\":\"bin/bcrypt\"}}}}";
        var issues = new java.util.ArrayList<FullStackCompatibilityHelper.Issue>();
        FullStackCompatibilityHelper.scanManifestContent("package-lock.json", lock, issues, new java.util.HashSet<>());
        assertTrue(issues.isEmpty());
    }

    @Test
    public void resolvesViteAndNextScriptsToDirectNodeInvocation() {
        assertEquals(
                "node ./node_modules/vite/bin/vite.js --port 3000 --host 127.0.0.1",
                FullStackCompatibilityHelper.resolveSafeStartCommand(null, "{\"scripts\":{\"dev\":\"vite\"}}")
        );
        assertEquals(
                "node ./node_modules/next/dist/bin/next dev -p 3000 -H 127.0.0.1",
                FullStackCompatibilityHelper.resolveSafeStartCommand(null, "{\"scripts\":{\"dev\":\"next dev\"}}")
        );
    }

    @Test
    public void deepScanDetectsSourceImportsLineNumbersAndWindowsScriptsRecursively() throws Exception {
        File root = tmp.newFolder("convertai");
        File backendUtils = new File(root, "backend/utils");
        assertTrue(backendUtils.mkdirs());
        Files.write(
                new File(root, "package.json").toPath(),
                "{\n  \"scripts\": {\n    \"dev\": \"vite\",\n    \"dev:all\": \"start /B npm run backend\"\n  },\n  \"dependencies\": {\n    \"react\": \"^19.0.0\",\n    \"express\": \"^5.0.0\"\n  }\n}".getBytes(StandardCharsets.UTF_8)
        );
        Files.write(
                new File(backendUtils, "NodeCanvasFactory.js").toPath(),
                "// PDF renderer\nimport { createCanvas } from 'canvas';\nimport { execSync } from 'child_process';\nexecSync('libreoffice --headless');".getBytes(StandardCharsets.UTF_8)
        );

        FullStackCompatibilityHelper.ScanReport report = FullStackCompatibilityHelper.deepScanProject(root);
        assertFalse(report.isCompatible());
        assertEquals(2, report.filesScanned);
        assertTrue(report.detectedStack.contains("React"));
        assertTrue(report.detectedStack.contains("Express"));
        assertTrue(report.issues.stream().anyMatch(i ->
                "canvas".equals(i.item)
                        && i.filePath.contains("NodeCanvasFactory.js")
                        && i.lineNumber == 2
                        && i.matchedSnippet.contains("createCanvas")
        ));
        assertTrue(report.issues.stream().anyMatch(i -> "libreoffice".equals(i.item) && i.lineNumber == 4));
        assertTrue(report.issues.stream().anyMatch(i -> "start /B".equals(i.item) && i.lineNumber == 4));
    }
}
