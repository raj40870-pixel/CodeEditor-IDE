package com.rajkumar.codereditor.runner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class SmartFixerTest {

    @Test
    public void fixesUndefinedPowSymbolWithMathFlag() {
        String cmd = "clang \"main.c\" -o \"main.out\"";
        String out = "ld.lld: error: undefined symbol: pow\n>>> referenced by main.c";
        SmartFixer.FixResult fix = SmartFixer.analyzeAndFix(cmd, 1, out, new HashSet<>());
        assertNotNull(fix);
        assertEquals(SmartFixer.FIX_MATH_LIB, fix.fixId);
        assertTrue(fix.patchedCommand.contains("-lm -o"));
    }

    @Test
    public void skipsUserSyntaxErrorsCompletely() {
        String cmd = "clang \"main.c\" -o \"main.out\"";
        String out = "main.c:4:5: error: expected ';' after expression\nPermission denied";
        SmartFixer.FixResult fix = SmartFixer.analyzeAndFix(cmd, 1, out, new HashSet<>());
        assertNull(fix);
    }

    @Test
    public void skipsUserCancelledExitCode130() {
        String cmd = "python \"app.py\"";
        SmartFixer.FixResult fix = SmartFixer.analyzeAndFix(cmd, 130, "Permission denied", new HashSet<>());
        assertNull(fix);
    }

    @Test
    public void neverRepeatsSameFixAndRespectsMaxCap() {
        String cmd = "clang \"main.c\" -o \"main.out\"";
        String out = "ld.lld: error: undefined symbol: pow";
        Set<String> applied = new HashSet<>();
        applied.add(SmartFixer.FIX_MATH_LIB);
        assertNull(SmartFixer.analyzeAndFix(cmd, 1, out, applied));

        applied.add(SmartFixer.FIX_CHMOD);
        assertNull(SmartFixer.analyzeAndFix(cmd, 126, "Permission denied", applied));
    }

    @Test
    public void cAndCppRunnersIncludeMathFlagByDefault() {
        assertTrue(new CRunner().getCompileCommand("main.c", "main.out").contains("-lm"));
        assertTrue(new CppRunner().getCompileCommand("main.cpp", "main.out").contains("-lm"));
    }
}
