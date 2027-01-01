package com.rajkumar.codereditor.ui;

import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SyntaxErrorAnalyzerTest {

    @Test
    public void html_detectsUnclosedAndMismatchedTags() {
        String badHtml = "<!DOCTYPE html>\n<html>\n<body>\n  <div>\n    <p>Hello</span>\n  </div>\n</body>\n</html>";
        Set<Integer> errs = SyntaxErrorAnalyzer.analyze(badHtml, "index.html");
        assertTrue("Expected mismatched <p>...</span> flagged", errs.contains(4) || errs.contains(5));
    }

    @Test
    public void html_validDocumentHasNoErrors() {
        String goodHtml = "<!DOCTYPE html>\n<html>\n<head><meta charset=\"utf-8\"><link rel=\"stylesheet\" href=\"style.css\"></head>\n"
                + "<body>\n  <div class=\"card\">\n    <img src=\"a.png\" alt=\"pic\">\n    <br>\n    <p>Ok</p>\n  </div>\n</body>\n</html>";
        Set<Integer> errs = SyntaxErrorAnalyzer.analyze(goodHtml, "index.html");
        assertTrue("Valid HTML should have 0 errors, got: " + errs, errs.isEmpty());
    }

    @Test
    public void css_detectsMissingSemicolonAndMissingColon() {
        String badCss = "body {\n  color: red\n  font-size: 16px;\n  margin 10px;\n}";
        Set<Integer> errs = SyntaxErrorAnalyzer.analyze(badCss, "style.css");
        assertTrue("Expected missing semicolon on line 2, got: " + errs, errs.contains(2));
        assertTrue("Expected missing colon on line 4, got: " + errs, errs.contains(4));
    }

    @Test
    public void css_validStylesheetHasNoErrors() {
        String goodCss = "body {\n  color: #fff;\n  background: #111;\n}\n@media (max-width: 600px) {\n  body {\n    padding: 8px;\n  }\n}";
        Set<Integer> errs = SyntaxErrorAnalyzer.analyze(goodCss, "style.css");
        assertTrue("Valid CSS should have 0 errors, got: " + errs, errs.isEmpty());
    }

    @Test
    public void python_detectsMissingColonAndMissingComma() {
        String badPy = "def greet(name)\n    items = [\n        \"a\"\n        \"b\"\n    ]\n    print(items)";
        Set<Integer> errs = SyntaxErrorAnalyzer.analyze(badPy, "main.py");
        assertTrue("Expected missing colon on line 1, got: " + errs, errs.contains(1));
        assertTrue("Expected missing comma on line 3, got: " + errs, errs.contains(3));
    }

    @Test
    public void js_detectsMissingCommaInObjectAndArray() {
        String badJs = "const user = {\n  name: \"Raj\"\n  age: 21\n};\nconst nums = [\n  1\n  2\n];";
        Set<Integer> errs = SyntaxErrorAnalyzer.analyze(badJs, "app.js");
        assertTrue("Expected missing comma in object on line 2, got: " + errs, errs.contains(2));
        assertTrue("Expected missing comma in array on line 6, got: " + errs, errs.contains(6));
    }

    @Test
    public void javaAndCpp_detectsMissingSemicolonIncludingPackageAndCout() {
        String badJava = "package com.demo\npublic class Main {\n  public static void main(String[] args) {\n    int x\n    System.out.println(\"hi\")\n  }\n}";
        Set<Integer> javaErrs = SyntaxErrorAnalyzer.analyze(badJava, "Main.java");
        assertTrue("Expected package missing ; on line 1, got: " + javaErrs, javaErrs.contains(1));
        assertTrue("Expected int x missing ; on line 4, got: " + javaErrs, javaErrs.contains(4));
        assertTrue("Expected println missing ; on line 5, got: " + javaErrs, javaErrs.contains(5));

        String badCpp = "#include <iostream>\nusing namespace std\nint main() {\n  cout << \"hi\"\n  return 0;\n}";
        Set<Integer> cppErrs = SyntaxErrorAnalyzer.analyze(badCpp, "main.cpp");
        assertTrue("Expected using namespace std missing ; on line 2, got: " + cppErrs, cppErrs.contains(2));
        assertTrue("Expected cout missing ; on line 4, got: " + cppErrs, cppErrs.contains(4));
    }

    @Test
    public void validJavaAndPython_haveNoFalsePositives() {
        String validJava = "package com.demo;\npublic class Main {\n  public static void main(String[] args) {\n    int x = 10;\n    System.out.println(x);\n  }\n}";
        assertFalse(!SyntaxErrorAnalyzer.analyze(validJava, "Main.java").isEmpty());

        String validPy = "def add(a, b):\n    if a > 0:\n        return a + b\n    return 0\n";
        assertTrue(SyntaxErrorAnalyzer.analyze(validPy, "calc.py").isEmpty());
    }
}
