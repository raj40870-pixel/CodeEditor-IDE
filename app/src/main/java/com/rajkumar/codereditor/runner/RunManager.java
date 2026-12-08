package com.rajkumar.codereditor.runner;

import java.util.HashMap;
import java.util.Map;

public class RunManager {
    private final Map<String, LanguageRunner> runners = new HashMap<>();

    public RunManager() {
        CppRunner cppRunner = new CppRunner();
        CRunner cRunner = new CRunner();
        PythonRunner pyRunner = new PythonRunner();
        JavaRunner javaRunner = new JavaRunner();
        ShellRunner shellRunner = new ShellRunner();
        RustRunner rustRunner = new RustRunner();
        NodeRunner nodeRunner = new NodeRunner();
        GoRunner goRunner = new GoRunner();
        RubyRunner rubyRunner = new RubyRunner();
        PhpRunner phpRunner = new PhpRunner();
        LuaRunner luaRunner = new LuaRunner();
        HtmlRunner htmlRunner = new HtmlRunner();
        KotlinRunner kotlinRunner = new KotlinRunner();
        CSharpRunner cSharpRunner = new CSharpRunner();

        LanguageRunner perlRunner = new GenericCommandRunner("Perl", "perl -v", null, "perl \"{src}\"");
        LanguageRunner dartRunner = new GenericCommandRunner("Dart", "dart --version", null, "dart run \"{src}\"");
        LanguageRunner zigRunner = new GenericCommandRunner("Zig", "zig version", null, "zig run \"{src}\"");
        LanguageRunner prologRunner = new GenericCommandRunner("Prolog", "swipl --version", null, "swipl -q -s \"{src}\" -g halt");
        LanguageRunner nasmRunner = new GenericCommandRunner("NASM", "nasm -v", null, "nasm -f elf64 \"{src}\" -o \"{src}.o\" && echo \"Assembled {src}.o\"");
        LanguageRunner tclRunner = new GenericCommandRunner("Tcl", "tclsh", null, "$(command -v tclsh || command -v tclsh9.1) \"{src}\"");
        LanguageRunner denoRunner = new GenericCommandRunner("Deno", "deno --version", null, "deno run -A \"{src}\"");
        LanguageRunner bunRunner = new GenericCommandRunner("Bun", "bun --version", null, "bun run \"{src}\"");
        LanguageRunner elixirRunner = new GenericCommandRunner("Elixir", "elixir --version", null, "elixir \"{src}\"");
        LanguageRunner erlangRunner = new GenericCommandRunner("Erlang", "erl -version", null, "erlc \"{src}\" && erl -noshell -s \"$(basename \"{src}\" .erl | tr '[:upper:]' '[:lower:]')\" start -s init stop");
        LanguageRunner groovyRunner = new GenericCommandRunner("Groovy", "sh \"$PREFIX/opt/groovy/bin/groovy\" --version", null, "sh \"$PREFIX/opt/groovy/bin/groovy\" \"{src}\"");
        LanguageRunner racketRunner = new GenericCommandRunner("Racket", "racket --version", null, "racket \"{src}\" < /dev/null");
        LanguageRunner nimRunner = new GenericCommandRunner("Nim", "nim --version", null, "nim c -r --verbosity:0 \"{src}\"");
        LanguageRunner crystalRunner = new GenericCommandRunner("Crystal", "crystal --version", null, "crystal run --link-flags=\"-L$PREFIX/lib -lgc\" \"{src}\"");
        LanguageRunner fortranRunner = new GenericCommandRunner("Fortran", "lfortran --version", null, "lfortran \"{src}\"");
        LanguageRunner gawkRunner = new GenericCommandRunner("AWK", "gawk --version", null, "gawk -f \"{src}\"");

        // C & C++
        runners.put("c++", cppRunner);
        runners.put("cpp", cppRunner);
        runners.put("cc", cppRunner);
        runners.put("cxx", cppRunner);
        runners.put("c", cRunner);
        runners.put("h", cRunner);

        // Python, Java, Rust
        runners.put("python", pyRunner);
        runners.put("py", pyRunner);
        runners.put("java", javaRunner);
        runners.put("rust", rustRunner);
        runners.put("rs", rustRunner);

        // JS / TypeScript / Deno
        runners.put("javascript", nodeRunner);
        runners.put("js", nodeRunner);
        runners.put("mjs", nodeRunner);
        runners.put("ts", denoRunner);
        runners.put("mts", denoRunner);
        runners.put("tsx", denoRunner);
        runners.put("deno", denoRunner);

        // Go, Ruby, PHP, Lua, Kotlin, C#
        runners.put("go", goRunner);
        runners.put("golang", goRunner);
        runners.put("ruby", rubyRunner);
        runners.put("rb", rubyRunner);
        runners.put("php", phpRunner);
        runners.put("lua", luaRunner);
        runners.put("kotlin", kotlinRunner);
        runners.put("kt", kotlinRunner);
        runners.put("c#", cSharpRunner);
        runners.put("cs", cSharpRunner);

        // Termux Pro Languages
        runners.put("bun", bunRunner);
        runners.put("perl", perlRunner);
        runners.put("pl", perlRunner);
        runners.put("dart", dartRunner);
        runners.put("zig", zigRunner);
        runners.put("prolog", prologRunner);
        runners.put("pro", prologRunner);
        runners.put("plg", prologRunner);
        runners.put("nasm", nasmRunner);
        runners.put("asm", nasmRunner);
        runners.put("tcl", tclRunner);
        runners.put("elixir", elixirRunner);
        runners.put("ex", elixirRunner);
        runners.put("exs", elixirRunner);
        runners.put("erl", erlangRunner);
        runners.put("groovy", groovyRunner);
        runners.put("gvy", groovyRunner);
        runners.put("racket", racketRunner);
        runners.put("rkt", racketRunner);
        runners.put("scm", racketRunner);
        runners.put("nim", nimRunner);
        runners.put("crystal", crystalRunner);
        runners.put("cr", crystalRunner);
        runners.put("fortran", fortranRunner);
        runners.put("f90", fortranRunner);
        runners.put("f95", fortranRunner);
        runners.put("f03", fortranRunner);
        runners.put("awk", gawkRunner);
        runners.put("gawk", gawkRunner);

        // HTML & Shell
        runners.put("html", htmlRunner);
        runners.put("htm", htmlRunner);
        runners.put("shell", shellRunner);
        runners.put("sh", shellRunner);
        runners.put("bash", shellRunner);
    }

    public LanguageRunner getRunner(String languageOrExt) {
        if (languageOrExt == null) return runners.get("cpp");
        String key = languageOrExt.trim().toLowerCase(java.util.Locale.US);
        if (key.startsWith(".")) {
            key = key.substring(1);
        }
        LanguageRunner runner = runners.get(key);
        if (runner != null) return runner;
        return runners.get("cpp");
    }

    public boolean isSupportedFile(String fileName) {
        if (fileName == null) return false;
        String clean = fileName.trim();
        int dot = clean.lastIndexOf('.');
        if (dot == -1 || dot == clean.length() - 1) return false;
        String ext = clean.substring(dot + 1).toLowerCase(java.util.Locale.US);
        return runners.containsKey(ext);
    }

    public LanguageRunner getRunnerForFile(String fileName) {
        if (fileName == null) return runners.get("cpp");
        String clean = fileName.trim();
        int dot = clean.lastIndexOf('.');
        if (dot != -1) {
            String ext = clean.substring(dot + 1).toLowerCase(java.util.Locale.US);
            LanguageRunner runner = runners.get(ext);
            if (runner != null) return runner;
        }
        return runners.get("cpp");
    }
}
