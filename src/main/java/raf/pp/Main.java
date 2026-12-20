package raf.pp;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import raf.pp.lang.PolyLang;
import raf.pp.minic.MiniC;
import raf.pp.workbench.LanguageSystem;
import raf.pp.workbench.WorkbenchApp;

/**
 * Bez argumenata otvara GUI, sa --cli ispisuje tokene.
 * Jezik se prepoznaje automatski po liniji (C / Java / Python); samo fajlovi sa ekstenzijom .mc
 * idu kroz stari MiniC lexer (uključujući regex varijantu).
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            // Dodaj new MiniC() u listu da se vrati padajući meni jezika i stari MiniC lexer u GUI-ju.
            WorkbenchApp.open(List.<LanguageSystem<?, ?, ?>>of(new PolyLang()));
            return;
        }
        if (args.length < 2 || args.length > 3 || !args[0].equals("--cli")) {
            throw new IllegalArgumentException("Upotreba: --cli <fajl> [consume|force-c|force-java|force-python|none]"
                    + "  (za .mc fajlove: [consume|regex|none])");
        }
        Path file = Path.of(args[1]);
        String source = Files.readString(file, StandardCharsets.UTF_8);
        String lexer = args.length == 3 ? args[2] : "consume";
        LanguageSystem<?, ?, ?> language = file.getFileName().toString().toLowerCase().endsWith(".mc")
                ? new MiniC() : new PolyLang();
        printTokens(language, source, lexer);
    }

    private static <T> void printTokens(LanguageSystem<T, ?, ?> language, String source, String lexer) {
        for (T token : language.lex(source, lexer)) {
            System.out.println(language.formatToken(token));
        }
    }
}
