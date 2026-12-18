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
                "-b '/data/user/0/com.rajkumar.codereditor/files/usr:/data/data/com.termux/files/usr'"));
        assertTrue(command.contains(
                "/system/bin/sh -c 'export TMPDIR=/tmp; export HOME=/home; export PREFIX=/usr; export PATH=/data/data/com.termux/files/usr/bin:/usr/bin:/usr/lib/dart-sdk/bin:/data/data/com.termux/files/usr/lib/dart-sdk/bin:$PATH; export LD_LIBRARY_PATH=/data/data/com.termux/files/usr/lib:/usr/lib:/usr/opt/ndk-multilib/aarch64-linux-android/lib:/usr/lib/swift/android:/usr/lib/swift/host:/usr/lib/swift/host/compiler:/data/user/0/com.rajkumar.codereditor/files/usr/lib:$LD_LIBRARY_PATH; export MONO_PATH=/usr/lib/mono/4.5:/data/data/com.termux/files/usr/lib/mono/4.5; if [ -d /usr/lib/jvm/java-21-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-21-openjdk; elif [ -d /usr/lib/jvm/java-17-openjdk ]; then export JAVA_HOME=/usr/lib/jvm/java-17-openjdk; fi; if [ -n \"$JAVA_HOME\" ]; then export PATH=$PATH:$JAVA_HOME/bin; export LD_LIBRARY_PATH=$LD_LIBRARY_PATH:$JAVA_HOME/lib:$JAVA_HOME/lib/server; export JAVA_OPTS=\"-Djansi.graceful=true -Djansi.passthrough=true -Dkotlin.colors.enabled=false $JAVA_OPTS\"; fi; if [ -d /usr/opt/kotlin ]; then export KOTLIN_HOME=/usr/opt/kotlin; export PATH=/usr/opt/kotlin/bin:$PATH; elif [ -d \"$PREFIX/opt/kotlin\" ]; then export KOTLIN_HOME=\"$PREFIX/opt/kotlin\"; export PATH=\"$PREFIX/opt/kotlin/bin:$PATH\"; elif [ -d /data/data/com.termux/files/usr/opt/kotlin ]; then export KOTLIN_HOME=/data/data/com.termux/files/usr/opt/kotlin; export PATH=/data/data/com.termux/files/usr/opt/kotlin/bin:$PATH; fi; clang++ --version'"));
        assertFalse(command.contains("/data/data/com.termux/files/usr/tmp"));
        assertFalse(command.contains("/linkerconfig"));
        assertFalse(command.contains(":/lib'"));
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
