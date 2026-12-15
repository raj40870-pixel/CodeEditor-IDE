package com.rajkumar.codereditor.runner;

import java.util.HashMap;
import java.util.Map;

public class TemplateManager {
    private static final Map<String, String> templates = new HashMap<>();

    static {
        templates.put("cpp",
                "#include <iostream>\n\n" +
                "int main() {\n" +
                "    std::cout << \"Hello from C++ in Code Editor!\" << std::endl;\n" +
                "    return 0;\n" +
                "}\n");

        templates.put("c",
                "#include <stdio.h>\n\n" +
                "int main() {\n" +
                "    printf(\"Hello from C in Code Editor!\\n\");\n" +
                "    return 0;\n" +
                "}\n");

        templates.put("py",
                "# Python 3 Script\n\n" +
                "def main():\n" +
                "    print(\"Hello from Python in Code Editor!\")\n\n" +
                "if __name__ == '__main__':\n" +
                "    main()\n");

        templates.put("rs",
                "fn main() {\n" +
                "    println!(\"Hello from Rust in Code Editor!\");\n" +
                "}\n");

        templates.put("html",
                "<!DOCTYPE html>\n" +
                "<html lang=\"en\">\n" +
                "<head>\n" +
                "    <meta charset=\"UTF-8\">\n" +
                "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                "    <title>My Project</title>\n" +
                "    <link rel=\"stylesheet\" href=\"style.css\">\n" +
                "</head>\n" +
                "<body>\n" +
                "    <h1>Hello from Code Editor!</h1>\n" +
                "    <p>Welcome to modern web development.</p>\n" +
                "    <script src=\"script.js\"></script>\n" +
                "</body>\n" +
                "</html>\n");

        templates.put("css",
                "/* CSS Stylesheet */\n" +
                "* {\n" +
                "    box-sizing: border-box;\n" +
                "    margin: 0;\n" +
                "    padding: 0;\n" +
                "}\n\n" +
                "body {\n" +
                "    font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;\n" +
                "    background-color: #1e1e1e;\n" +
                "    color: #f1f1f1;\n" +
                "    padding: 24px;\n" +
                "}\n\n" +
                "h1 {\n" +
                "    color: #4ec9b0;\n" +
                "}\n");

        templates.put("js",
                "// JavaScript\n" +
                "console.log(\"Hello from JavaScript in Code Editor!\");\n\n" +
                "function greet(name) {\n" +
                "    return `Welcome, ${name}!`;\n" +
                "}\n\n" +
                "console.log(greet(\"Developer\"));\n");

        templates.put("ts",
                "// TypeScript\n" +
                "const greeting: string = \"Hello from TypeScript in Code Editor!\";\n" +
                "console.log(greeting);\n\n" +
                "interface User {\n" +
                "    name: string;\n" +
                "    id: number;\n" +
                "}\n");

        templates.put("go",
                "package main\n\n" +
                "import \"fmt\"\n\n" +
                "func main() {\n" +
                "    fmt.Println(\"Hello from Go in Code Editor!\")\n" +
                "}\n");

        templates.put("json",
                "{\n" +
                "  \"name\": \"code-editor-project\",\n" +
                "  \"version\": \"1.0.0\",\n" +
                "  \"description\": \"Project built in Code Editor\"\n" +
                "}\n");

        templates.put("php",
                "<?php\n\n" +
                "echo \"Hello from PHP in Code Editor!\\n\";\n");

        templates.put("rb",
                "# Ruby Script\n" +
                "puts \"Hello from Ruby in Code Editor!\"\n");

        templates.put("lua",
                "-- Lua Script\n" +
                "print(\"Hello from Lua in Code Editor!\")\n");

        templates.put("sh",
                "#!/bin/bash\n\n" +
                "echo \"Hello from Shell in Code Editor!\"\n" +
                "echo \"Working Directory: $(pwd)\"\n");

        templates.put("md",
                "# Project Title\n\n" +
                "A brief description of what this project does.\n\n" +
                "## Getting Started\n\n" +
                "- Run your code directly from the toolbar.\n");

        templates.put("kt",
                "// Kotlin\n\n" +
                "fun main() {\n" +
                "    println(\"Hello from Kotlin in Code Editor!\");\n" +
                "}\n");

        templates.put("cs",
                "// C#\n\n" +
                "using System;\n\n" +
                "class Program {\n" +
                "    static void Main(string[] args) {\n" +
                "        Console.WriteLine(\"Hello from C# in Code Editor!\");\n" +
                "    }\n" +
                "}\n");

        templates.put("pl", "# Perl 5\nprint \"Hello from Perl in Code Editor!\\n\";\n");
        templates.put("dart", "void main() {\n  print('Hello from Dart in Code Editor!');\n}\n");
        templates.put("zig", "const std = @import(\"std\");\npub fn main() void {\n    std.debug.print(\"Hello from Zig in Code Editor!\\n\", .{});\n}\n");
        templates.put("pro", ":- initialization(main).\nmain :- write('Hello from Prolog in Code Editor!'), nl.\n");
        templates.put("asm", "section .data\n    msg db \"Hello from NASM in Code Editor!\", 10\nsection .text\nglobal _start\n_start:\n    mov rax, 1\n");
        templates.put("tcl", "puts \"Hello from Tcl in Code Editor!\"\n");
        templates.put("ex", "IO.puts(\"Hello from Elixir in Code Editor!\")\n");
        templates.put("groovy", "println 'Hello from Groovy in Code Editor!'\n");
        templates.put("rkt", "#lang racket/base\n(displayln \"Hello from Racket in Code Editor!\")\n");
        templates.put("nim", "echo \"Hello from Nim in Code Editor!\"\n");
        templates.put("cr", "puts \"Hello from Crystal in Code Editor!\"\n");
        templates.put("f90", "program hello\n    print *, \"Hello from Fortran in Code Editor!\"\nend program hello\n");
        templates.put("awk", "BEGIN { print \"Hello from GNU AWK in Code Editor!\" }\n");
        templates.put("bun", "console.log(\"Hello from Bun in Code Editor!\");\n");
        templates.put("swift", "print(\"Hello from Swift in Code Editor!\")\n");
        templates.put("d", "import std.stdio;\n\nvoid main() {\n    writeln(\"Hello from D (LDC) in Code Editor!\");\n}\n");
        templates.put("scala", "object Main {\n  def main(args: Array[String]): Unit = {\n    println(\"Hello from Scala in Code Editor!\")\n  }\n}\n");
        templates.put("gleam", "import gleam/io\n\npub fn main() {\n  io.println(\"Hello from Gleam in Code Editor!\")\n}\n");
        templates.put("vala", "void main() {\n    print(\"Hello from Vala in Code Editor!\\n\");\n}\n");
        templates.put("cob", "IDENTIFICATION DIVISION.\nPROGRAM-ID. HELLO.\nPROCEDURE DIVISION.\n    DISPLAY \"Hello from GnuCOBOL in Code Editor!\".\n    STOP RUN.\n");
        templates.put("guile", "(display \"Hello from GNU Guile (Scheme) in Code Editor!\")\n(newline)\n");
        templates.put("lisp", "(format t \"Hello from Common Lisp (SBCL) in Code Editor!~%\")\n");
        templates.put("fs", ".\" Hello from Gforth in Code Editor!\" cr\n");
        templates.put("ps1", "Write-Host \"Hello from PowerShell in Code Editor!\"\n");
        templates.put("zsh", "echo \"Hello from Zsh in Code Editor!\"\n");
        templates.put("fish", "echo \"Hello from Fish Shell in Code Editor!\"\n");
        templates.put("m", "disp(\"Hello from GNU Octave in Code Editor!\");\n");
    }

    public static String getTemplate(String fileNameOrLang) {
        if (fileNameOrLang == null || fileNameOrLang.isEmpty()) {
            return templates.get("cpp");
        }

        // Clean out any spaces that Android soft keyboard might have inserted (e.g. "class. java" -> "class.java")
        String raw = fileNameOrLang.replaceAll("\\s+", "");
        String clean = raw.toLowerCase();

        // 0. Erlang dynamic module name matching file name!
        if (clean.endsWith(".erl") || clean.equals("erlang")) {
            String modName = "main";
            if (raw.contains(".")) {
                String base = raw.substring(0, raw.lastIndexOf('.')).replaceAll("[^a-zA-Z0-9_]", "").toLowerCase();
                if (!base.isEmpty() && Character.isLetter(base.charAt(0))) {
                    modName = base;
                }
            }
            return "-module(" + modName + ").\n"
                    + "-export([start/0]).\n\n"
                    + "start() ->\n"
                    + "    io:format(\"Hello from Erlang (" + modName + ") in Code Editor!~n\").\n";
        }

        // 1. Check for Java with dynamic Class name matching file name!
        if (clean.endsWith(".java") || clean.equals("java")) {
            String className = "Main";
            if (raw.contains(".")) {
                String base = raw.substring(0, raw.lastIndexOf('.'));
                base = base.replaceAll("[^a-zA-Z0-9_]", "");
                if (!base.isEmpty() && Character.isJavaIdentifierStart(base.charAt(0))) {
                    // Capitalize first letter while preserving remaining casing
                    className = Character.toUpperCase(base.charAt(0)) + (base.length() > 1 ? base.substring(1) : "");
                }
            }
            if (className.equalsIgnoreCase("class") || className.equalsIgnoreCase("interface") || className.equalsIgnoreCase("enum")) {
                className = "MainClass";
            }
            return "public class " + className + " {\n" +
                    "    public static void main(String[] args) {\n" +
                    "        System.out.println(\"Hello from Java (" + className + ") in Code Editor!\");\n" +
                    "    }\n" +
                    "}\n";
        }

        // 2. Check by extension
        int dotIdx = clean.lastIndexOf('.');
        String ext = dotIdx != -1 ? clean.substring(dotIdx + 1) : clean;

        if (ext.equals("cpp") || ext.equals("cc") || ext.equals("cxx") || ext.equals("c++")) return templates.get("cpp");
        if (ext.equals("c") || ext.equals("h")) return templates.get("c");
        if (ext.equals("py") || ext.equals("python")) return templates.get("py");
        if (ext.equals("rs") || ext.equals("rust")) return templates.get("rs");
        if (ext.equals("html") || ext.equals("htm")) return templates.get("html");
        if (ext.equals("css")) return templates.get("css");
        if (ext.equals("js") || ext.equals("mjs") || ext.equals("cjs") || ext.equals("javascript")) return templates.get("js");
        if (ext.equals("ts") || ext.equals("tsx") || ext.equals("mts") || ext.equals("typescript") || ext.equals("deno")) return templates.get("ts");
        if (ext.equals("go") || ext.equals("golang")) return templates.get("go");
        if (ext.equals("json")) return templates.get("json");
        if (ext.equals("php")) return templates.get("php");
        if (ext.equals("rb") || ext.equals("ruby")) return templates.get("rb");
        if (ext.equals("lua")) return templates.get("lua");
        if (ext.equals("kt") || ext.equals("kotlin")) return templates.get("kt");
        if (ext.equals("cs") || ext.equals("csharp")) return templates.get("cs");
        if (ext.equals("sh") || ext.equals("bash")) return templates.get("sh");
        if (ext.equals("md") || ext.equals("markdown")) return templates.get("md");
        if (ext.equals("pl") || ext.equals("perl")) return templates.get("pl");
        if (ext.equals("pro") || ext.equals("plg") || ext.equals("prolog")) return templates.get("pro");
        if (ext.equals("asm") || ext.equals("nasm")) return templates.get("asm");
        if (ext.equals("ex") || ext.equals("exs") || ext.equals("elixir")) return templates.get("ex");
        if (ext.equals("groovy") || ext.equals("gvy")) return templates.get("groovy");
        if (ext.equals("rkt") || ext.equals("scm") || ext.equals("racket")) return templates.get("rkt");
        if (ext.equals("cr") || ext.equals("crystal")) return templates.get("cr");
        if (ext.equals("f90") || ext.equals("f95") || ext.equals("f03") || ext.equals("fortran")) return templates.get("f90");
        if (ext.equals("awk") || ext.equals("gawk")) return templates.get("awk");
        if (ext.equals("swift")) return templates.get("swift");
        if (ext.equals("d") || ext.equals("ldc")) return templates.get("d");
        if (ext.equals("scala") || ext.equals("sc")) return templates.get("scala");
        if (ext.equals("gleam")) return templates.get("gleam");
        if (ext.equals("vala")) return templates.get("vala");
        if (ext.equals("cob") || ext.equals("cbl") || ext.equals("cobol")) return templates.get("cob");
        if (ext.equals("guile") || ext.equals("ss") || ext.equals("scheme")) return templates.get("guile");
        if (ext.equals("lisp") || ext.equals("lsp") || ext.equals("cl") || ext.equals("sbcl")) return templates.get("lisp");
        if (ext.equals("fs") || ext.equals("fth") || ext.equals("4th") || ext.equals("forth") || ext.equals("gforth")) return templates.get("fs");
        if (ext.equals("ps1") || ext.equals("powershell")) return templates.get("ps1");
        if (ext.equals("zsh")) return templates.get("zsh");
        if (ext.equals("fish")) return templates.get("fish");
        if (ext.equals("m") || ext.equals("oct") || ext.equals("octave")) return templates.get("m");
        if (templates.containsKey(ext)) return templates.get(ext);

        return "// Start coding in " + fileNameOrLang + "\n\n";
    }
}
