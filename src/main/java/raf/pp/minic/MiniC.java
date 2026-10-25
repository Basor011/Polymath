package raf.pp.minic;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import raf.pp.minic.lexer.Lexers;
import raf.pp.minic.lexer.Token;
import raf.pp.workbench.LanguageSystem;

/** MiniC za leksičku analizu. Stablo i rezultat semantike još ne postoje. */
public final class MiniC implements LanguageSystem<Token, Void, Void> {
    private static final List<Choice> LEXERS = List.of(
            new Choice("consume", "match / consume"),
            new Choice("regex", "jedan regex"),
            new Choice("none", "bez leksičke analize"));
    private static final List<Example> EXAMPLES = List.of(
            example("01-osnovni.mc", "Osnovni program"),
            example("02-stringovi.mc", "Stringovi"),
            example("03-nepoznat-znak.mc", "Leksička greška — nepoznat znak"),
            example("04-bez-tacke-zareza.mc", "Program bez tačke i zareza"),
            example("05-literali.mc", "Consume — dodatni literali"));
    private static final Pattern COMMENT_OR_STRING = Pattern.compile(
            "\"[^\"\\\\]*\"|//[^\\r\\n]*");

    @Override public String name() { return "MiniC"; }
    @Override public String sample() { return EXAMPLES.getFirst().source(); }
    @Override public List<Example> examples() { return EXAMPLES; }
    @Override public List<Choice> lexers() { return LEXERS; }

    @Override public List<Token> lex(String source, String lexerId) {
        return switch (lexerId) {
            case "consume" -> Lexers.consume(source);
            case "regex" -> Lexers.regex(source);
            case "none" -> List.of();
            default -> throw new IllegalArgumentException("Nepoznat lexer: " + lexerId);
        };
    }

    @Override public String formatToken(Token token) {
        return "%d:%d  %-15s %s".formatted(token.line(), token.column(), token.kind(),
                token.lexeme().replace("\n", "\\n"));
    }

    /** Bojenje koristi izabrani lexer u tolerantnom režimu. */
    @Override public List<StyleRange> highlight(String source, String lexerId) {
        if (lexerId.equals("none")) return List.of();
        List<Integer> lineStarts = new ArrayList<>();
        lineStarts.add(0);
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '\r') {
                if (i + 1 < source.length() && source.charAt(i + 1) == '\n') i++;
                lineStarts.add(i + 1);
            } else if (c == '\n') {
                lineStarts.add(i + 1);
            }
        }
        List<StyleRange> ranges = new ArrayList<>();
        for (Token token : Lexers.forHighlight(source, lexerId)) {
            String style = styleFor(token.kind());
            if (style == null) continue;
            int start = lineStarts.get(token.line() - 1) + token.column() - 1;
            // Lexeri normalizuju nove redove; raspon prati originalni tekst editora.
            int end = start;
            for (int i = 0; i < token.lexeme().length(); i++) {
                if (token.lexeme().charAt(i) == '\n' && source.charAt(end) == '\r'
                        && end + 1 < source.length() && source.charAt(end + 1) == '\n') end++;
                end++;
            }
            ranges.add(new StyleRange(start, end, style));
        }
        Matcher comments = COMMENT_OR_STRING.matcher(source);
        while (comments.find()) {
            if (comments.group().startsWith("//")) {
                ranges.add(new StyleRange(comments.start(), comments.end(), "comment"));
            }
        }
        return List.copyOf(ranges);
    }

    private static String styleFor(Token.Kind kind) {
        return switch (kind) {
            case INT, BOOL, STRING -> "type";
            case IF, ELSE, WHILE, PRINT, RETURN -> "keyword";
            case TRUE, FALSE -> "boolean";
            case NUMBER, HEX_LITERAL, REAL_LITERAL -> "number";
            case STRING_LITERAL, CHAR_LITERAL -> "string";
            case LPAREN, RPAREN, LBRACE, RBRACE -> "bracket";
            case COMMA, SEMICOLON -> "punctuation";
            case ASSIGN, EQUAL_EQUAL, BANG, BANG_EQUAL, LESS, LESS_EQUAL,
                    GREATER, GREATER_EQUAL, PLUS, MINUS, STAR, SLASH -> "operator";
            case IDENT, EOF -> null;
        };
    }

    private static Example example(String id, String label) {
        try (InputStream input = MiniC.class.getResourceAsStream("/examples/" + id)) {
            if (input == null) throw new IllegalStateException("Nedostaje primer: " + id);
            return new Example(id, label, new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException("Ne mogu da učitam primer: " + id, ex);
        }
    }
}
