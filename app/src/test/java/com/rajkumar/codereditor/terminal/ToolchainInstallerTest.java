package com.rajkumar.codereditor.terminal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;

import org.junit.Test;

public class ToolchainInstallerTest {

    @Test
    public void normalizesSupportedPackageAliases() {
        assertEquals("c_cpp", ToolchainInstaller.normalizeTarget("clang++"));
        assertEquals("python", ToolchainInstaller.normalizeTarget(" PYTHON3 "));
        assertEquals("java", ToolchainInstaller.normalizeTarget("openjdk-21"));
        assertEquals("lua", ToolchainInstaller.normalizeTarget("lua54"));
        assertEquals("nodejs", ToolchainInstaller.normalizeTarget("node"));
    }

    @Test
    public void rejectsUnknownOrEmptyPackages() {
        assertEquals(null, ToolchainInstaller.normalizeTarget(null));
        assertEquals(null, ToolchainInstaller.normalizeTarget(" "));
        assertEquals(null, ToolchainInstaller.normalizeTarget("../../arbitrary.zip"));
        assertFalse(ToolchainInstaller.isToolchainInstalled(null, "unknown"));
        assertEquals("Unknown package", ToolchainInstaller.getDisplayName(null));
    }

    @Test
    public void packageUrlsHavePinnedReleaseDigests() {
        String[] targets = {
                "csharp", "c_cpp", "go", "java", "kotlin", "lua",
                "nodejs", "php", "python", "ruby", "rust"
        };
        for (String target : targets) {
            String checksum = ToolchainInstaller.expectedSha256(target);
            assertTrue("Missing or malformed checksum for " + target,
                    checksum != null && checksum.matches("[0-9a-f]{64}"));
        }
        assertFalse(ToolchainInstaller.expectedSha256("unknown") != null);
    }

    @Test
    public void archivePathsStayInsideInstallDirectory() throws IOException {
        File root = new File("build/toolchain-test-root").getCanonicalFile();

        assertEquals(new File(root, "bin/lua").getCanonicalFile(),
                ToolchainInstaller.resolveArchiveEntry(root, "./bin/lua"));
        assertRejectedArchivePath(root, "../outside");
        assertRejectedArchivePath(root, "bin/../../outside");
        assertRejectedArchivePath(root, "/absolute/path");
        assertRejectedArchivePath(root, "C:\\outside\\file");
    }

    private void assertRejectedArchivePath(File root, String path) throws IOException {
        try {
            ToolchainInstaller.resolveArchiveEntry(root, path);
        } catch (IOException expected) {
            return;
        }
        fail("Archive path should be rejected: " + path);
    }
}
