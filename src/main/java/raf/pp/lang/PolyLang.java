package raf.pp.lang;

import java.util.List;
import java.util.Set;

/**
 * C / Java / Python u jednom fajlu: jezik se prepoznaje automatski po liniji (vidi PolyLexer).
 * Pored automatskog režima postoje i "samo C/Java/Python" lexeri, korisni za proveru pojedinačnih lexera.
 * Za sada je implementirana samo leksička analiza.
 */
public final class PolyLang extends LexOnlyLanguage {
    private static final List<Choice> LEXERS = List.of(
            new Choice("consume", "match / consume - automatsko prepoznavanje jezika po liniji"),
            new Choice("force-c", "samo C (bez prepoznavanja)"),
            new Choice("force-java", "samo Java (bez prepoznavanja)"),
            new Choice("force-python", "samo Python (bez prepoznavanja)"),
            new Choice("none", "bez leksičke analize"));
    private static final Set<String> TYPES = Set.of("int", "char", "short", "long", "float", "double", "void",
            "bool", "string", "boolean", "byte", "signed", "unsigned");
    private static final List<Example> EXAMPLES = List.of(
            example("mix-01-programi-po-blokovima.txt", "Mešano: C, Java i Python blok po blok"),
            example("mix-02-linija-po-linija.txt", "Mešano: jezik se menja iz linije u liniju"),
            example("mix-03-visolinijske-konstrukcije.txt", "Mešano: text block, blok komentar, trostruki string"),
            example("mix-04-greska.txt", "Mešano: leksička greška u C liniji"));

    @Override public String name() { return "C / Java / Python (automatski)"; }
    @Override public String sample() { return EXAMPLES.getFirst().source(); }
    @Override public List<Example> examples() { return EXAMPLES; }
    @Override public List<Choice> lexers() { return LEXERS; }
    @Override protected Set<String> typeKeywords() { return TYPES; }

    @Override public List<LangToken> lex(String source, String lexerId) {
        if (lexerId.equals("none")) return List.of();
        return scan(source, lexerId, false, false);
    }

    @Override protected List<LangToken> scan(String source, boolean tolerant, boolean comments) {
        return PolyLexer.scan(source, tolerant, comments, null);
    }

    @Override protected List<LangToken> scan(String source, String lexerId, boolean tolerant, boolean comments) {
        Lang forced = switch (lexerId) {
            case "consume" -> null;
            case "force-c" -> Lang.C;
            case "force-java" -> Lang.JAVA;
            case "force-python" -> Lang.PYTHON;
            default -> throw new IllegalArgumentException("Nepoznat lexer: " + lexerId);
        };
        return PolyLexer.scan(source, tolerant, comments, forced);
    }
}
