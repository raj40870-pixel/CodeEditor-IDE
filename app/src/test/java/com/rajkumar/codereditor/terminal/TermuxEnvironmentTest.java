package com.rajkumar.codereditor.terminal;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TermuxEnvironmentTest {

    @Test
    public void prootUsesAppOwnedTemporaryDirectories() {
        String command = TermuxEnvironment.buildProotCommand(
                "/app/lib/libproot.so",
                "/app/lib",
                "/data/user/0/com.rajkumar.codereditor/files/usr",
                "/data/user/0/com.rajkumar.codereditor/files/home",
                "/data/user/0/com.rajkumar.codereditor/files/tmp",
                "/data/user/0/com.rajkumar.codereditor/files/proot-tmp",
                "/app/lib/libproot-loader.so",
                "/home/projects",
                "clang++ --version"
        );

        assertTrue(command.contains(
                "PROOT_TMP_DIR='/data/user/0/com.rajkumar.codereditor/files/proot-tmp'"));
        assertTrue(command.contains(
                "-b '/data/user/0/com.rajkumar.codereditor/files/tmp:/tmp'"));
        assertTrue(command.contains(
                "-b '/data/user/0/com.rajkumar.codereditor/files/usr/lib:/lib'"));
        assertTrue(command.contains(
                "-b '/data/user/0/com.rajkumar.codereditor/files/usr/include:/include'"));
        assertTrue(command.contains(
                "-b '/data/user/0/com.rajkumar.codereditor/files/usr:/data/data/com.termux/files/usr'"));
        assertTrue(command.contains(
                "/system/bin/sh -c 'export TMPDIR=/tmp; export HOME=/home; export PREFIX=/usr; export PATH=/data/data/com.termux/files/usr/bin:/usr/bin:/bin:/system/bin:$PATH; export LD_LIBRARY_PATH=/data/data/com.termux/files/usr/lib:/usr/lib:/lib:$LD_LIBRARY_PATH; if [ -d /usr/lib/jvm/java-21-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-21-openjdk; elif [ -d /usr/lib/jvm/java-17-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-17-openjdk; fi; if [ -n \"$JAVA_HOME\" ]; then export PATH=$JAVA_HOME/bin:$PATH; export LD_LIBRARY_PATH=$JAVA_HOME/lib:$JAVA_HOME/lib/server:$LD_LIBRARY_PATH; fi; clang++ --version'"));
        assertFalse(command.contains("/data/data/com.termux/files/usr/tmp"));
    }

    @Test
    public void prootEscapesShellArgumentsAndOnlyBindsUnmappedWorkingDirectories() {
        String command = TermuxEnvironment.buildProotCommand(
                "/app/lib/libproot.so",
                "/app/lib",
                "/app/files/usr",
                "/app/files/home",
                "/app/files/tmp",
                "/app/files/proot-tmp",
                null,
                "/mnt/shared/project's code",
                "echo 'hello'"
        );

        assertTrue(command.contains("-b '/mnt/shared/project'\\''s code:/mnt/shared/project'\\''s code'"));
        assertTrue(command.contains("echo '\\''hello'\\'''"));
        assertTrue(command.contains("PROOT_TMP_DIR='/app/files/proot-tmp'"));
    }
}
