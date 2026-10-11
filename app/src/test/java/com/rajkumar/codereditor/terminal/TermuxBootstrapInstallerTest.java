package com.rajkumar.codereditor.terminal;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;

public class TermuxBootstrapInstallerTest {
    @Test
    public void remapsOfficialTermuxPrefixToCurrentAppFiles() {
        File usrDir = new File("app-files/usr");

        assertEquals(
                new File(usrDir, "bin/bash").getAbsolutePath(),
                TermuxBootstrapInstaller.remapBootstrapSymlinkTarget(
                        "/data/data/com.termux/files/usr/bin/bash",
                        usrDir
                )
        );
    }

    @Test
    public void remapsDeviceProtectedTermuxPrefixToCurrentAppFiles() {
        File usrDir = new File("app-files/usr");

        assertEquals(
                new File(usrDir, "lib/libc.so").getAbsolutePath(),
                TermuxBootstrapInstaller.remapBootstrapSymlinkTarget(
                        "/data/user_de/0/com.termux/files/usr/lib/libc.so",
                        usrDir
                )
        );
    }

    @Test
    public void remapsUserTermuxPrefixToCurrentAppFiles() {
        File usrDir = new File("app-files/usr");

        assertEquals(
                new File(usrDir, "bin/bash").getAbsolutePath(),
                TermuxBootstrapInstaller.remapBootstrapSymlinkTarget(
                        "/data/user/0/com.termux/files/usr/bin/bash",
                        usrDir
                )
        );
    }

    @Test
    public void leavesNonTermuxAbsoluteSymlinkTargetsUnchanged() {
        File usrDir = new File("app-files/usr");
        String target = "/system/bin/sh";

        assertEquals(target, TermuxBootstrapInstaller.remapBootstrapSymlinkTarget(target, usrDir));
    }

    @Test
    public void doesNotRemapPackageNamesThatOnlyStartWithTermux() {
        File usrDir = new File("app-files/usr");
        String target = "/data/data/com.termux-backup/files/usr/bin/bash";

        assertEquals(target, TermuxBootstrapInstaller.remapBootstrapSymlinkTarget(target, usrDir));
    }
}
