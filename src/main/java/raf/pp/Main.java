package raf.pp;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import raf.pp.minic.MiniC;
import raf.pp.workbench.WorkbenchApp;

/** Bez argumenata otvara GUI, sa --cli ispisuje tokene. */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        MiniC language = new MiniC();
        if (args.length == 0) {
            WorkbenchApp.open(language);
            return;
        }
        if (args.length < 2 || args.length > 3 || !args[0].equals("--cli")) {
            throw new IllegalArgumentException("Upotreba: --cli <fajl.mc> [consume|regex|none]");
        }
        String source = Files.readString(Path.of(args[1]), StandardCharsets.UTF_8);
        String lexer = args.length == 3 ? args[2] : "consume";
        for (var token : language.lex(source, lexer)) {
            System.out.println(language.formatToken(token));
        }
    }
}
