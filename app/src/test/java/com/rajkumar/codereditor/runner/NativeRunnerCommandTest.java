package com.rajkumar.codereditor.runner;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class NativeRunnerCommandTest {
    @Test
    public void cppRunnerOnlyFallsBackWhenStdbufIsUnavailable() {
        assertEquals(
                "if command -v stdbuf >/dev/null 2>&1; then stdbuf -o0 -e0 \"$HOME/.bin_cache/main.out\" 2>/dev/null; else \"$HOME/.bin_cache/main.out\"; fi",
                new CppRunner().getRunCommand("$HOME/.bin_cache/main.out")
        );
    }

    @Test
    public void cRunnerOnlyFallsBackWhenStdbufIsUnavailable() {
        assertEquals(
                "if command -v stdbuf >/dev/null 2>&1; then stdbuf -o0 -e0 \"$HOME/.bin_cache/main.out\" 2>/dev/null; else \"$HOME/.bin_cache/main.out\"; fi",
                new CRunner().getRunCommand("$HOME/.bin_cache/main.out")
        );
    }
}
