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

        LanguageRunner perlRunner = new GenericCommandRunner("Perl", "perl -v", null, "perl {src}");
        LanguageRunner dartRunner = new GenericCommandRunner("Dart", "export PATH=\"$PREFIX/lib/dart-sdk/bin:$PATH\" && dart --version", null, "export PATH=\"$PREFIX/lib/dart-sdk/bin:$PATH\" && dart run {src}");
        LanguageRunner zigRunner = new GenericCommandRunner("Zig", "zig version", null, "zig run {src}");
        LanguageRunner prologRunner = new GenericCommandRunner("Prolog", "swipl --version", null, "swipl -q -s {src} -g halt");
        LanguageRunner nasmRunner = new GenericCommandRunner("NASM", "nasm -v", null, "mkdir -p \"$HOME/.bin_cache\" && nasm -f elf64 {src} -o \"$HOME/.bin_cache/nasm_out.o\" && if command -v ld.lld >/dev/null 2>&1; then ld.lld \"$HOME/.bin_cache/nasm_out.o\" -o \"$HOME/.bin_cache/nasm_out\" && if [ \"$(uname -m)\" = \"x86_64\" ]; then \"$HOME/.bin_cache/nasm_out\"; elif command -v qemu-x86_64 >/dev/null 2>&1; then qemu-x86_64 \"$HOME/.bin_cache/nasm_out\"; else echo \"Assembled & linked x86_64 ELF ($HOME/.bin_cache/nasm_out); install qemu-x86_64 to run on arm64.\"; fi; else echo \"Assembled $HOME/.bin_cache/nasm_out.o\"; fi");
        LanguageRunner tclRunner = new GenericCommandRunner("Tcl", "tclsh", null, "for d in \"$PREFIX/lib/tcl9.1\" \"$PREFIX/lib/tcl9.0\" \"$PREFIX/lib/tcl8.6\"; do if [ -d \"$d\" ]; then export TCL_LIBRARY=\"$d\"; break; fi; done; if command -v tclsh >/dev/null 2>&1; then tclsh {src}; elif command -v tclsh9.1 >/dev/null 2>&1; then tclsh9.1 {src}; else echo 'Tcl (tclsh) is not installed'; exit 127; fi");
        LanguageRunner denoRunner = new GenericCommandRunner("Deno", "deno --version", null, "deno run -A {src}");
        LanguageRunner bunRunner = new GenericCommandRunner("Bun", "bun --version", null, "(cd \"$HOME\" && mkdir -p .bin_cache .bin_cache/tmp) && export TMPDIR=\"$HOME/.bin_cache/tmp\" TEMP=\"$HOME/.bin_cache/tmp\" TMP=\"$HOME/.bin_cache/tmp\" && if ! command -v bun >/dev/null 2>&1; then echo 'Bun is not installed'; exit 127; fi; case {src} in *.bun) cp {src} \"$HOME/.bin_cache/bun_main.ts\" && bun run \"$HOME/.bin_cache/bun_main.ts\";; *) bun run {src};; esac");
        LanguageRunner elixirRunner = new GenericCommandRunner("Elixir", "elixir --version", null, "elixir {src}");
        LanguageRunner erlangRunner = new GenericCommandRunner("Erlang", "erl -version", null, "MOD=$(sed -n 's/^-module([^A-Za-z0-9_]*\\([A-Za-z0-9_]*\\)[^)]*).*/\\1/p' {src} | head -n 1); MOD=${MOD:-$(basename {src} .erl)}; mkdir -p \"$HOME/.bin_cache\" && erlc -o \"$HOME/.bin_cache\" {src} && erl -pa \"$HOME/.bin_cache\" -noshell -s \"$MOD\" start -s init stop");
        LanguageRunner groovyRunner = new GenericCommandRunner("Groovy", "export JAVA_HOME=\"${JAVA_HOME:-$PREFIX/lib/jvm}\"; export PATH=\"$JAVA_HOME/bin:$PATH\"; if command -v groovy >/dev/null 2>&1; then groovy --version; elif [ -f \"$PREFIX/opt/groovy/bin/groovy\" ]; then sh \"$PREFIX/opt/groovy/bin/groovy\" --version; fi", null, "export JAVA_HOME=\"${JAVA_HOME:-$PREFIX/lib/jvm}\"; export PATH=\"$JAVA_HOME/bin:$PATH\"; if command -v groovy >/dev/null 2>&1; then groovy {src}; elif [ -f \"$PREFIX/opt/groovy/bin/groovy\" ]; then sh \"$PREFIX/opt/groovy/bin/groovy\" {src}; else echo 'Groovy is not installed'; exit 127; fi");
        LanguageRunner racketRunner = new GenericCommandRunner("Racket", "racket --version", null, "racket {src}");
        LanguageRunner nimRunner = new GenericCommandRunner("Nim", "nim --version", null, "nim c -r --verbosity:0 {src}");
        LanguageRunner crystalRunner = new GenericCommandRunner("Crystal", "crystal --version", null, "crystal run --link-flags=\"-L$PREFIX/lib -lgc\" {src}");
        LanguageRunner fortranRunner = new GenericCommandRunner("Fortran", "lfortran --version", null, "lfortran {src}");
        LanguageRunner gawkRunner = new GenericCommandRunner("AWK", "gawk --version", null, "gawk -f {src}");
        LanguageRunner swiftRunner = new GenericCommandRunner("Swift", "export LD_LIBRARY_PATH=\"$PREFIX/lib:$PREFIX/opt/ndk-multilib/aarch64-linux-android/lib:$PREFIX/lib/swift/android:$PREFIX/lib/swift/host:$PREFIX/lib/swift/host/compiler:$LD_LIBRARY_PATH\" && swiftc --version", null, "if [ ! -f \"$PREFIX/lib/libuuid.so\" ] || [ ! -f \"$PREFIX/lib/libandroid-spawn.so\" ] || [ ! -f \"$PREFIX/lib/libandroid-execinfo.so\" ]; then echo \"Fetching Swift runtime libs...\" && mkdir -p \"$HOME/.bin_cache\" && curl -fsSL \"https://github.com/raj40870-pixel/library/releases/download/v1.3.1/swift.zip\" -o \"$HOME/.bin_cache/swift.zip\" && echo \"c25963da8da3e870a93981b152bd349c85282bb82dab79e166b728c444fb83bf  $HOME/.bin_cache/swift.zip\" | sha256sum -c - && unzip -oq \"$HOME/.bin_cache/swift.zip\" \"lib/libuuid.so\" \"lib/libandroid-spawn.so\" \"lib/libandroid-execinfo.so\" -d \"$PREFIX\" && rm -f \"$HOME/.bin_cache/swift.zip\"; fi && export LD_LIBRARY_PATH=\"$PREFIX/lib:$PREFIX/opt/ndk-multilib/aarch64-linux-android/lib:$PREFIX/lib/swift/android:$PREFIX/lib/swift/host:$PREFIX/lib/swift/host/compiler:$LD_LIBRARY_PATH\" && mkdir -p \"$HOME/.bin_cache\" && swiftc -L \"$PREFIX/opt/ndk-multilib/aarch64-linux-android/lib\" -L \"$PREFIX/lib/swift/android\" {src} -o \"$HOME/.bin_cache/swift_out\" && chmod +x \"$HOME/.bin_cache/swift_out\" && \"$HOME/.bin_cache/swift_out\"");
        LanguageRunner dRunner = new GenericCommandRunner("D", "ldc2 --version", null, "(cd \"$HOME\" && mkdir -p .bin_cache) && if command -v ld.bfd >/dev/null 2>&1; then ldc2 {src} -of=\"$HOME/.bin_cache/d_out\"; else printf 'SECTIONS { .tbss : { *(.tbss .tbss.* .gnu.linkonce.tb.*) *(.tcommon) } } INSERT AFTER .tdata;\\n' > \"$HOME/.bin_cache/d_tls.ld\" && ldc2 -linker=lld -Xcc=-Wl,-z,norelro -L-T\"$HOME/.bin_cache/d_tls.ld\" {src} -of=\"$HOME/.bin_cache/d_out\"; fi && chmod +x \"$HOME/.bin_cache/d_out\" && \"$HOME/.bin_cache/d_out\"");
        LanguageRunner scalaRunner = new GenericCommandRunner("Scala", "cat \"$PREFIX/opt/scala/VERSION\" 2>/dev/null || echo \"Scala 3.x\"", null, "chmod -R 755 \"$PREFIX/opt/scala\" \"$PREFIX/lib/jvm\" 2>/dev/null; rm -rf \"$HOME/.bin_cache/scala_out\" && (cd \"$HOME\" && mkdir -p .bin_cache/scala_out) && SCALA_CP=$(find \"$PREFIX/opt/scala/maven2\" -name \"*.jar\" | tr '\\n' ':') && java -Xmx256m -cp \"$SCALA_CP\" dotty.tools.dotc.Main -usejavacp -d \"$HOME/.bin_cache/scala_out\" {src} && MAIN_CLS=$(ls \"$HOME/.bin_cache/scala_out\"/*.class 2>/dev/null | grep -v '\\$' | head -n 1 | xargs -r basename -s .class) && java -Xmx256m -cp \"$HOME/.bin_cache/scala_out:$SCALA_CP\" \"${MAIN_CLS:-Main}\"");
        LanguageRunner gleamRunner = new GenericCommandRunner("Gleam", "gleam --version", null, "(cd \"$HOME\" && mkdir -p .bin_cache/tmp .bin_cache/gleam_app/src) && export TMPDIR=\"$HOME/.bin_cache/tmp\" TEMP=\"$HOME/.bin_cache/tmp\" TMP=\"$HOME/.bin_cache/tmp\" && printf 'name = \"app\"\\nversion = \"1.0.0\"\\n\\n[dependencies]\\ngleam_stdlib = \">= 0.34.0 and < 2.0.0\"\\n' > \"$HOME/.bin_cache/gleam_app/gleam.toml\" && cp {src} \"$HOME/.bin_cache/gleam_app/src/app.gleam\" && (cd \"$HOME/.bin_cache/gleam_app\" && if command -v erl >/dev/null 2>&1; then gleam run; else gleam run --target javascript; fi)");
        LanguageRunner valaRunner = new GenericCommandRunner("Vala", "valac --version", null, "mkdir -p \"$HOME/.bin_cache\" && valac -X \"-I$PREFIX/include/glib-2.0\" -X \"-I$PREFIX/lib/glib-2.0/include\" -X \"-L$PREFIX/lib\" -X -lglib-2.0 -X -lgobject-2.0 {src} -o \"$HOME/.bin_cache/vala_out\" && chmod +x \"$HOME/.bin_cache/vala_out\" && \"$HOME/.bin_cache/vala_out\"");
        LanguageRunner cobolRunner = new GenericCommandRunner("COBOL", "cobc --version", null, "mkdir -p \"$HOME/.bin_cache\" && cobc -x -free {src} -o \"$HOME/.bin_cache/cob_out\" && chmod +x \"$HOME/.bin_cache/cob_out\" && \"$HOME/.bin_cache/cob_out\"");
        LanguageRunner guileRunner = new GenericCommandRunner("Guile", "guile --version", null, "GUILE_AUTO_COMPILE=0 guile --no-auto-compile -s {src}");
        LanguageRunner sbclRunner = new GenericCommandRunner("Lisp", "sbcl --version", null, "export SBCL_HOME=\"$PREFIX/lib/sbcl\"; sbcl --script {src}");
        LanguageRunner forthRunner = new GenericCommandRunner("Forth", "$(command -v gforth || command -v gforth-0.7.3) --version", null, "$(command -v gforth || command -v gforth-0.7.3) {src} -e bye");
        LanguageRunner psRunner = new GenericCommandRunner("PowerShell", "chmod -R 755 \"$PREFIX/lib/dotnet\" \"$PREFIX/lib/powershell\" 2>/dev/null; export LD_LIBRARY_PATH=\"$PREFIX/lib/powershell:$PREFIX/lib/dotnet:$PREFIX/lib:$LD_LIBRARY_PATH\"; DOTNET_GCHeapHardLimit=1C000000 \"$PREFIX/lib/dotnet/dotnet\" \"$PREFIX/lib/powershell/pwsh.dll\" --version", null, "chmod -R 755 \"$PREFIX/lib/dotnet\" \"$PREFIX/lib/powershell\" 2>/dev/null; export LD_LIBRARY_PATH=\"$PREFIX/lib/powershell:$PREFIX/lib/dotnet:$PREFIX/lib:$LD_LIBRARY_PATH\"; DOTNET_GCHeapHardLimit=1C000000 \"$PREFIX/lib/dotnet/dotnet\" \"$PREFIX/lib/powershell/pwsh.dll\" -NoProfile -File {src}");
        LanguageRunner zshRunner = new GenericCommandRunner("Zsh", "zsh --version", null, "zsh {src}");
        LanguageRunner fishRunner = new GenericCommandRunner("Fish", "fish --version", null, "fish {src}");
        LanguageRunner octaveRunner = new GenericCommandRunner("Octave", "export LD_LIBRARY_PATH=\"$PREFIX/lib:$PREFIX/lib/octave/11.3.0:$LD_LIBRARY_PATH\" && $(command -v octave-cli || command -v octave-cli-11.3.0 || command -v octave) --version", null, "cd \"$HOME\" && mkdir -p .bin_cache .bin_cache/tmp && export TMPDIR=\"$HOME/.bin_cache/tmp\" TEMP=\"$HOME/.bin_cache/tmp\" TMP=\"$HOME/.bin_cache/tmp\" && export LD_LIBRARY_PATH=\"$PREFIX/lib:$PREFIX/lib/octave/11.3.0:$PREFIX/lib/octave:$LD_LIBRARY_PATH\" && OCT=$(command -v octave-cli || command -v octave-cli-11.3.0 || command -v octave) && if [ -z \"$OCT\" ]; then echo 'Octave (octave-cli) is not installed'; exit 127; fi && \"$OCT\" --no-gui --quiet --no-init-file {src}");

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
        runners.put("scm", guileRunner);
        runners.put("nim", nimRunner);
        runners.put("crystal", crystalRunner);
        runners.put("cr", crystalRunner);
        runners.put("fortran", fortranRunner);
        runners.put("f90", fortranRunner);
        runners.put("f95", fortranRunner);
        runners.put("f03", fortranRunner);
        runners.put("awk", gawkRunner);
        runners.put("gawk", gawkRunner);
        runners.put("swift", swiftRunner);
        runners.put("d", dRunner);
        runners.put("ldc", dRunner);
        runners.put("scala", scalaRunner);
        runners.put("sc", scalaRunner);
        runners.put("gleam", gleamRunner);
        runners.put("vala", valaRunner);
        runners.put("cobol", cobolRunner);
        runners.put("cob", cobolRunner);
        runners.put("cbl", cobolRunner);
        runners.put("guile", guileRunner);
        runners.put("ss", guileRunner);
        runners.put("lisp", sbclRunner);
        runners.put("lsp", sbclRunner);
        runners.put("cl", sbclRunner);
        runners.put("sbcl", sbclRunner);
        runners.put("forth", forthRunner);
        runners.put("fs", forthRunner);
        runners.put("fth", forthRunner);
        runners.put("4th", forthRunner);
        runners.put("gforth", forthRunner);
        runners.put("ps1", psRunner);
        runners.put("powershell", psRunner);
        runners.put("zsh", zshRunner);
        runners.put("fish", fishRunner);
        runners.put("octave", octaveRunner);
        runners.put("m", octaveRunner);
        runners.put("oct", octaveRunner);

        // HTML & Shell
        runners.put("html", htmlRunner);
        runners.put("htm", htmlRunner);
        runners.put("shell", shellRunner);
        runners.put("sh", shellRunner);
        runners.put("bash", shellRunner);
    }

    public LanguageRunner getRunner(String languageOrExt) {
        if (languageOrExt == null) return null;
        String key = languageOrExt.trim().toLowerCase(java.util.Locale.US);
        if (key.startsWith(".")) {
            key = key.substring(1);
        }
        return runners.get(key);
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
        if (fileName == null) return null;
        String clean = fileName.trim();
        int dot = clean.lastIndexOf('.');
        if (dot != -1) {
            String ext = clean.substring(dot + 1).toLowerCase(java.util.Locale.US);
            return runners.get(ext);
        }
        return null;
    }
}
