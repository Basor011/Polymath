package raf.pp.lang;

import raf.pp.ast.Ast;
import raf.pp.codegen.JasminGenerator;
import raf.pp.codegen.JasminRunner;
import raf.pp.parser.*;
import raf.pp.semantics.Analysis;
import raf.pp.semantics.SemanticAnalyzer;
import raf.pp.workbench.LanguageSystem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * C / Java / Python u jednom fajlu: jezik se prepoznaje automatski po liniji (vidi PolyLexer).
 * Pored automatskog režima postoje i "samo C/Java/Python" lexeri, korisni za proveru pojedinačnih lexera.
 * Posle leksičke analize slede parsiranje, semantika i generisanje Jasmin koda.
 */
public final class PolyLang implements LanguageSystem<LangToken, Ast.Program, Analysis> {
    private static final List<Choice> LEXERS = List.of(
            new Choice("consume", "match / consume - automatsko prepoznavanje jezika po liniji"),
            new Choice("force-c", "samo C (bez prepoznavanja)"),
            new Choice("force-java", "samo Java (bez prepoznavanja)"),
            new Choice("force-python", "samo Python (bez prepoznavanja)"),
            new Choice("none", "bez leksičke analize"));
    private static final Set<String> TYPES = Set.of("int", "char", "short", "long", "float", "double", "void",
            "bool", "string", "boolean", "byte", "signed", "unsigned");
    private static final List<Example> EXAMPLES = List.of(
            example("test-01-tri-jezika.txt", "Test tri jezika"),
            example("test-02-tok-i-rekurzija.txt", "Test toka i rekurzije"),
            example("test-03-operatori.txt","Test operatori"),
            example("test-04-prosti-brojevi.txt","Test prosti brojevi"),
            example("test-05-fibonaci-i-nzd.txt", "Test fibonacci"),
            example("test-06-cifre.txt", "Test cifre"),
            example("test-07-medjusobna-rekurzija.txt","Test međusobna rekurzija"),
            example("greska-1-leksicka.txt","Greska leksicka"),
            example("greska-2-sintaksna.txt","Greska sintaksna"),
            example("greska-3-nedeklarisano.txt","Greska - nedeklarisano"),
            example("greska-4-tipovi.txt", "Greska sa tipovima"),
            example("greska-5-povratak.txt","Greska sa return"),
            example("greska-6-izvrsavanje.txt","Greska sa izvrsavanjem"),
            example("mix-04-greska.txt", "Mešano: leksička greška u C liniji"));


    private static final List<Choice> PARSERS = List.of(
            new Choice("descent", "rekurzivni spust"),
            new Choice("none", "bez sintaksne analize"));

    @Override public List<Choice> parsers() { return PARSERS; }

    @Override public List<Choice> semanticAnalyzers() {
        return List.of(new Choice("full", "imena, funkcije i tipovi"),
                new Choice("none", "bez semantičke analize"));
    }

    @Override public Optional<Analysis> analyzeSemantic(Ast.Program ast, String analyzerId) {
        return analyzerId.equals("none") ? Optional.empty() : Optional.of(SemanticAnalyzer.analyze(ast));
    }

    @Override public Optional<Ast.Program> parse(String source, List<LangToken> tokens, String parserId) {
        if (parserId.equals("none") || tokens.isEmpty()) return Optional.empty();
        return Optional.of(new PolyParser(tokens).parse());
    }

    @Override public List<Choice> generators() {
        return List.of(new Choice("jasmin", "Jasmin (JVM)"), new Choice("none", "bez generisanja"));
    }

    @Override public Optional<String> generate(Analysis analysis, String generatorId) {
        return generatorId.equals("none") ? Optional.empty()
                : Optional.of(new JasminGenerator(analysis).generate());
    }

    @Override public String execute(String generatedCode) { return JasminRunner.run(generatedCode); }

    @Override public String name() { return "C / Java / Python (automatski)"; }
    @Override public String sample() { return EXAMPLES.getFirst().source(); }
    @Override public List<Example> examples() { return EXAMPLES; }
    @Override public List<Choice> lexers() { return LEXERS; }

    @Override public List<LangToken> lex(String source, String lexerId) {
        if (lexerId.equals("none")) return List.of();
        return scan(source, lexerId, false, false);
    }

    private List<LangToken> scan(String source, String lexerId, boolean tolerant, boolean comments) {
        Lang forced = switch (lexerId) {
            case "consume" -> null;
            case "force-c" -> Lang.C;
            case "force-java" -> Lang.JAVA;
            case "force-python" -> Lang.PYTHON;
            default -> throw new IllegalArgumentException("Nepoznat lexer: " + lexerId);
        };
        return PolyLexer.scan(source, tolerant, comments, forced);
    }

    // ---------- ispis i bojenje ----------

    @Override public String formatAst(Ast.Program ast) { return Ast.format(ast); }

    @Override public String formatToken(LangToken token) {
        String text = token.kind() == LangToken.Kind.INDENT
                ? "\"" + token.lexeme().replace("\t", "\\t") + "\""
                : token.lexeme().replace("\n", "\\n");
        String tag = token.lang() == null ? "" : "%-7s".formatted("[" + token.lang().tag() + "]");
        return "%d:%d  %s%-15s %s".formatted(token.line(), token.column(), tag, token.kind(), text);
    }

    /** Bojenje: tolerantni lexer + komentari; imena stilova su ista kao u editor.css za MiniC. */
    @Override public List<StyleRange> highlight(String source, String lexerId) {
        if (lexerId.equals("none")) return List.of();
        List<Integer> lineStarts = new ArrayList<>();
        lineStarts.add(0);
        for (int i = 0; i < source.length(); i++) {
            char ch = source.charAt(i);
            if (ch == '\r') {
                if (i + 1 < source.length() && source.charAt(i + 1) == '\n') i++;
                lineStarts.add(i + 1);
            } else if (ch == '\n') {
                lineStarts.add(i + 1);
            }
        }
        List<StyleRange> ranges = new ArrayList<>();
        for (LangToken token : scan(source, lexerId, true, true)) {
            String style = styleFor(token);
            if (style == null) continue;
            int start = lineStarts.get(token.line() - 1) + token.column() - 1;
            int end = start;
            // Lexer normalizuje \r\n u \n; raspon mora da prati originalni tekst editora.
            for (int i = 0; i < token.lexeme().length() && end < source.length(); i++) {
                if (token.lexeme().charAt(i) == '\n' && source.charAt(end) == '\r'
                        && end + 1 < source.length() && source.charAt(end + 1) == '\n') end++;
                end++;
            }
            ranges.add(new StyleRange(start, end, style));
        }
        return List.copyOf(ranges);
    }

    private static String styleFor(LangToken token) {
        return switch (token.kind()) {
            case PREPROCESSOR -> "keyword";
            case KEYWORD -> TYPES.contains(token.lexeme()) ? "type" : "keyword";
            case BOOL_LITERAL, NULL_LITERAL -> "boolean";
            case INT_LITERAL, FLOAT_LITERAL -> "number";
            case STRING_LITERAL, CHAR_LITERAL -> "string";
            case OPERATOR -> "operator";
            case SEPARATOR -> switch (token.lexeme()) {
                case "(", ")", "{", "}", "[", "]" -> "bracket";
                default -> "punctuation";
            };
            case COMMENT -> "comment";
            case IDENT, NEWLINE, INDENT, DEDENT, EOF -> null;
        };
    }

    /** Učitava primer iz resursa projekta (/examples/<fajl>). */
    private static Example example(String file, String label) {
        try (InputStream input = PolyLang.class.getResourceAsStream("/examples/" + file)) {
            if (input == null) throw new IllegalStateException("Nedostaje primer: " + file);
            return new Example(file, label, new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException("Ne mogu da učitam primer: " + file, ex);
        }
    }
}