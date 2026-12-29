package raf.pp.lang;

import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import raf.pp.ast.Ast;
import raf.pp.semantics.Analysis;
import raf.pp.workbench.LanguageSystem;

/**
 * Osnova za jezike kojima je za sada implementirana samo leksička analiza.
 * Kada dođu parser i semantika, jezik samo pregazi parsers()/parse()/analyzeSemantic()...
 * (menja se Void u tip stabla), a leksički deo ostaje isti.
 */
public abstract class LexOnlyLanguage implements LanguageSystem<LangToken, Ast.Program, Analysis> {
    private static final List<Choice> LEXERS = List.of(
            new Choice("consume", "match / consume"),
            new Choice("none", "bez leksičke analize"));

    /** @param tolerant preskači greške; @param comments vraća i COMMENT tokene */
    protected abstract List<LangToken> scan(String source, boolean tolerant, boolean comments);

    /** Varijanta koja zna koji je lexer izabran (višejezični jezik je koristi za "samo C/Java/Python"). */
    protected List<LangToken> scan(String source, String lexerId, boolean tolerant, boolean comments) {
        return scan(source, tolerant, comments);
    }

    /** Ključne reči koje se boje kao tipovi (int, boolean...). */
    protected Set<String> typeKeywords() { return Set.of(); }

    @Override public String formatAst(Ast.Program ast) { return Ast.format(ast); }
    @Override public List<Choice> lexers() { return LEXERS; }

    @Override public List<LangToken> lex(String source, String lexerId) {
        return switch (lexerId) {
            case "consume" -> scan(source, false, false);
            case "none" -> List.of();
            default -> throw new IllegalArgumentException("Nepoznat lexer: " + lexerId);
        };
    }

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

    protected String styleFor(LangToken token) {
        return switch (token.kind()) {
            case PREPROCESSOR -> "keyword";
            case KEYWORD -> typeKeywords().contains(token.lexeme()) ? "type" : "keyword";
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
    protected static Example example(String file, String label) {
        try (InputStream input = LexOnlyLanguage.class.getResourceAsStream("/examples/" + file)) {
            if (input == null) throw new IllegalStateException("Nedostaje primer: " + file);
            return new Example(file, label, new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException("Ne mogu da učitam primer: " + file, ex);
        }
    }
}
