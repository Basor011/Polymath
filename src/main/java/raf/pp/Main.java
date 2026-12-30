package raf.pp;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import raf.pp.lang.PolyLang;
import raf.pp.workbench.WorkbenchApp;

/** sa --cli <fajl> prevodi i izvrsava. */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        PolyLang language = new PolyLang();
        if (args.length == 0) {
            WorkbenchApp.open(List.of(language));
            return;
        }
        if (args.length != 2 || !args[0].equals("--cli")) {
            throw new IllegalArgumentException("Upotreba: --cli <fajl>");
        }
        String source = Files.readString(Path.of(args[1]), StandardCharsets.UTF_8);
        var tokens = language.lex(source, "consume");
        var tree = language.parse(source, tokens, "descent").orElseThrow();
        var analysis = language.analyzeSemantic(tree, "full").orElseThrow();
        System.out.print(language.execute(language.generate(analysis, "jasmin").orElseThrow()));
    }
}