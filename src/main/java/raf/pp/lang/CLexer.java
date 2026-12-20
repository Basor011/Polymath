package raf.pp.lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static raf.pp.lang.LangToken.Kind.*;

/**
 * Leksička analiza C-a (match/consume stil). Pravila MiniC-a su sačuvana (bool, string, print, true/false,
 * hex, real i char literali) uz standardne C ključne reči, operatore i #direktive.
 * Ključne reči se lako menjaju u skupu KEYWORDS.
 */
public final class CLexer implements LineLexer {
    private static final Set<String> KEYWORDS = Set.of(
            // MiniC
            "int", "bool", "string", "if", "else", "while", "print", "return",
            // standardni C
            "for", "do", "break", "continue", "void", "char", "short", "long", "float", "double",
            "signed", "unsigned", "struct", "union", "enum", "typedef", "static", "extern", "const",
            "volatile", "register", "auto", "inline", "sizeof", "switch", "case", "default", "goto");

    private static final String[] SYMBOLS = {
            "<<=", ">>=", "...",
            "->", "++", "--", "&&", "||", "==", "!=", "<=", ">=",
            "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<", ">>",
            "(", ")", "{", "}", "[", "]", ",", ";", ".", "=", "!", "<", ">",
            "+", "-", "*", "/", "%", "&", "|", "^", "~", "?", ":"};
    private static final Set<String> SEPARATORS = Set.of("(", ")", "{", "}", "[", "]", ",", ";", ".", "...");

    private final SourceCursor c;
    private final boolean tolerant;
    private final boolean comments;
    private final List<LangToken> tokens;
    private boolean lineBlank = true;   // na ovoj liniji još nije bilo tokena (za #direktive)

    CLexer(SourceCursor cursor, boolean tolerant, boolean comments, List<LangToken> sink) {
        this.c = cursor;
        this.tolerant = tolerant;
        this.comments = comments;
        this.tokens = sink;
    }

    public static List<LangToken> scan(String source, boolean tolerant, boolean comments) {
        List<LangToken> out = new ArrayList<>();
        CLexer lexer = new CLexer(new SourceCursor(source), tolerant, comments, out);
        while (!lexer.c.atEnd()) lexer.scanLine();
        out.add(new LangToken(EOF, "", lexer.c.line(), lexer.c.column()));
        return List.copyOf(out);
    }

    @Override public void scanLine() {
        int startLine = c.line();
        while (!c.atEnd()) {
            try { scanOne(); }
            catch (LexException ex) { if (!tolerant) throw ex; }
            if (c.line() > startLine && c.column() == 1) return;
        }
    }

    @Override public void finish() { }

    private void scanOne() {
        int start = c.pos(), line = c.line(), col = c.column();
        char ch = c.peek();
        if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\f' || ch == '\u000B') {
            c.consume();
            if (ch == '\n') lineBlank = true;
            return;
        }
        if (c.lookingAt("//")) {
            while (!c.atEnd() && c.peek() != '\n') c.consume();
            if (comments) tokens.add(new LangToken(COMMENT, c.slice(start), line, col));
            return;
        }
        if (c.lookingAt("/*")) {
            c.consume();
            c.consume();
            while (!c.atEnd() && !c.lookingAt("*/")) c.consume();
            if (c.atEnd()) throw c.error(line, col, "nezavršen komentar /* ... */");
            c.consume();
            c.consume();
            if (comments) tokens.add(new LangToken(COMMENT, c.slice(start), line, col));
            return;
        }
        if (ch == '#') {
            if (lineBlank && Character.isLetter(c.peek(1))) { directive(start, line, col); return; }
            c.consume();
            throw c.error(line, col, "neočekivan znak '#'");
        }
        if (ch == '\'') { c.consume(); charLiteral(start, line, col); return; }
        if (ch == '"') { c.consume(); stringLiteral(start, line, col); return; }
        if (Chars.isDigit(ch) || ch == '.' && Chars.isDigit(c.peek(1))) {
            c.consume();
            number(start, line, col, ch);
            return;
        }
        if (Chars.isCIdentStart(ch)) {
            c.consume();
            while (!c.atEnd() && Chars.isCIdentPart(c.peek())) c.consume();
            String text = c.slice(start);
            LangToken.Kind kind = switch (text) {
                case "true", "false" -> BOOL_LITERAL;
                default -> KEYWORDS.contains(text) ? KEYWORD : IDENT;
            };
            add(kind, start, line, col);
            return;
        }
        for (String symbol : SYMBOLS) {
            if (c.matchText(symbol)) {
                add(SEPARATORS.contains(symbol) ? SEPARATOR : OPERATOR, start, line, col);
                return;
            }
        }
        c.consume();
        throw c.error(line, col, "neočekivan znak '" + ch + "'");
    }

    /** Cela direktiva (#include, #define...) je jedan token; '\' na kraju reda je nastavak. */
    private void directive(int start, int line, int col) {
        while (!c.atEnd()) {
            char ch = c.peek();
            if (ch == '\n') break;
            c.consume();
            if (ch == '\\' && c.peek() == '\n') c.consume();
        }
        add(PREPROCESSOR, start, line, col);
    }

    private void charLiteral(int start, int line, int col) {
        if (c.atEnd() || c.peek() == '\n') throw c.error(line, col, "nedovršen karakter literal");
        if (c.peek() == '\'') {
            c.consume();
            throw c.error(line, col, "prazan karakter literal");
        }
        if (c.consume() == '\\') escape();
        if (!c.match('\'')) throw c.error(line, col, "karakter literal nije zatvoren");
        add(CHAR_LITERAL, start, line, col);
    }

    private void stringLiteral(int start, int line, int col) {
        while (true) {
            if (c.atEnd() || c.peek() == '\n') throw c.error(line, col, "nezavršen string literal");
            char d = c.consume();
            if (d == '"') break;
            if (d == '\\') escape();
        }
        add(STRING_LITERAL, start, line, col);
    }

    /** Backslash je već potrošen. */
    private void escape() {
        int line = c.line(), col = c.column() - 1;
        if (c.atEnd()) throw c.error(line, col, "nezavršen escape niz");
        char e = c.peek();
        if (Chars.isOctal(e)) {
            c.consume();
            for (int i = 0; i < 2 && Chars.isOctal(c.peek()); i++) c.consume();
        } else if (e == 'x') {
            c.consume();
            if (!Chars.isHex(c.peek())) throw c.error(line, col, "\\x escape traži bar jednu heksadekadnu cifru");
            while (Chars.isHex(c.peek())) c.consume();
        } else if ("ntrabfv\\'\"?".indexOf(e) >= 0) {
            c.consume();
        } else {
            c.consume();
            throw c.error(line, col, "neispravan escape niz '\\" + e + "'");
        }
    }

    /** Prvi znak broja je već potrošen. */
    private void number(int start, int line, int col, char first) {
        boolean real = false;
        if (first == '0' && (c.peek() == 'x' || c.peek() == 'X')) {
            c.consume();
            if (!Chars.isHex(c.peek())) throw c.error(line, col, "0x nema heksadekadnu cifru");
            while (Chars.isHex(c.peek())) c.consume();
        } else {
            if (first == '.') {
                real = true;
                while (Chars.isDigit(c.peek())) c.consume();
            } else {
                while (Chars.isDigit(c.peek())) c.consume();
                if (c.peek() == '.') {
                    c.consume();
                    real = true;
                    while (Chars.isDigit(c.peek())) c.consume();
                }
            }
            if (c.peek() == 'e' || c.peek() == 'E') {
                char n = c.peek(1);
                boolean signed = n == '+' || n == '-';
                if (!Chars.isDigit(n) && !(signed && Chars.isDigit(c.peek(2)))) {
                    c.consume();
                    throw c.error(line, col, "eksponent bez cifara");
                }
                c.consume();
                if (signed) c.consume();
                real = true;
                while (Chars.isDigit(c.peek())) c.consume();
            }
        }
        // sufiksi: f/F/l/L za realne, u/U/l/L za cele
        String suffixes = real ? "fFlL" : "uUlL";
        while (suffixes.indexOf(c.peek()) >= 0 && !c.atEnd()) c.consume();
        if (!c.atEnd() && Chars.isCIdentPart(c.peek())) {
            c.consume();
            throw c.error(line, col, "neispravan sufiks broja");
        }
        add(real ? FLOAT_LITERAL : INT_LITERAL, start, line, col);
    }

    private void add(LangToken.Kind kind, int start, int line, int col) {
        lineBlank = false;
        tokens.add(new LangToken(kind, c.slice(start), line, col));
    }
}
