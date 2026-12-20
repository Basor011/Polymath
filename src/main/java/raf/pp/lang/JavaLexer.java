package raf.pp.lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

import static raf.pp.lang.LangToken.Kind.*;

/**
 * Leksička analiza Jave (match/consume stil).
 * Ne podržava: \\uXXXX van literala (javac ih prepisuje pre leksiranja) i heksadekadne realne literale.
 * Kontekstualne ključne reči (var, record, sealed, permits, yield...) ostaju IDENT; to rešava parser.
 * Operatori '>>' i '>>>' se leksiraju kao jedan token (kao javac); parser ih deli kod generika.
 */
public final class JavaLexer implements LineLexer {
    private static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
            "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
            "volatile", "while", "_");

    /** Od najdužeg ka najkraćem, da bi se birao najduži poklapajući simbol. */
    private static final String[] SYMBOLS = {
            ">>>=", "<<=", ">>=", ">>>", "...",
            "->", "::", "++", "--", "&&", "||", "==", "!=", "<=", ">=",
            "+=", "-=", "*=", "/=", "&=", "|=", "^=", "%=", "<<", ">>",
            "(", ")", "{", "}", "[", "]", ";", ",", ".", "@", "=", ">", "<", "!", "~", "?", ":",
            "+", "-", "*", "/", "&", "|", "^", "%"};
    private static final Set<String> SEPARATORS =
            Set.of("(", ")", "{", "}", "[", "]", ";", ",", ".", "...", "@", "::");

    private final SourceCursor c;
    private final boolean tolerant;
    private final boolean comments;
    private final List<LangToken> tokens;

    JavaLexer(SourceCursor cursor, boolean tolerant, boolean comments, List<LangToken> sink) {
        this.c = cursor;
        this.tolerant = tolerant;
        this.comments = comments;
        this.tokens = sink;
    }

    /**
     * @param tolerant  preskače greške umesto da ih baci (za bojenje tokom kucanja)
     * @param comments  vraća i COMMENT tokene (za bojenje)
     */
    public static List<LangToken> scan(String source, boolean tolerant, boolean comments) {
        List<LangToken> out = new ArrayList<>();
        JavaLexer lexer = new JavaLexer(new SourceCursor(source), tolerant, comments, out);
        while (!lexer.c.atEnd()) lexer.scanLine();
        lexer.finish();
        out.add(new LangToken(EOF, "", lexer.c.line(), lexer.c.column()));
        return List.copyOf(out);
    }

    @Override public void scanLine() {
        int startLine = c.line();
        while (!c.atEnd()) {
            try { scanOne(); }
            catch (LexException ex) { if (!tolerant) throw ex; }
            if (c.line() > startLine && c.column() == 1) return;   // potrošen je novi red
        }
    }

    @Override public void finish() { }

    /** Svaki poziv potroši bar jedan znak pre nego što baci grešku, pa petlja uvek napreduje. */
    private void scanOne() {
        int start = c.pos(), line = c.line(), col = c.column();
        char ch = c.peek();
        if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\f') { c.consume(); return; }
        if (c.lookingAt("//")) {
            while (!c.atEnd() && c.peek() != '\n') c.consume();
            if (comments) add(COMMENT, start, line, col);
            return;
        }
        if (c.lookingAt("/*")) { blockComment(start, line, col); return; }
        if (ch == '\'') { c.consume(); charLiteral(start, line, col); return; }
        if (ch == '"') { c.consume(); stringLiteral(start, line, col); return; }
        if (Chars.isDigit(ch) || ch == '.' && Chars.isDigit(c.peek(1))) {
            c.consume();
            number(start, line, col, ch);
            return;
        }
        if (Chars.isJavaIdentStart(ch)) {
            c.consume();
            while (!c.atEnd() && Chars.isJavaIdentPart(c.peek())) c.consume();
            String text = c.slice(start);
            LangToken.Kind kind = switch (text) {
                case "true", "false" -> BOOL_LITERAL;
                case "null" -> NULL_LITERAL;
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

    private void blockComment(int start, int line, int col) {
        c.consume();
        c.consume();
        while (!c.atEnd() && !c.lookingAt("*/")) c.consume();
        if (c.atEnd()) throw c.error(line, col, "nezavršen komentar /* ... */");
        c.consume();
        c.consume();
        if (comments) add(COMMENT, start, line, col);
    }

    private void charLiteral(int start, int line, int col) {
        if (c.atEnd() || c.peek() == '\n') throw c.error(line, col, "nedovršen karakter literal");
        if (c.peek() == '\'') {
            c.consume();
            throw c.error(line, col, "prazan karakter literal");
        }
        if (c.consume() == '\\') escape(false);
        if (!c.match('\'')) throw c.error(line, col, "karakter literal nije zatvoren");
        add(CHAR_LITERAL, start, line, col);
    }

    private void stringLiteral(int start, int line, int col) {
        if (c.peek() == '"' && c.peek(1) == '"') {
            textBlock(start, line, col);
            return;
        }
        while (true) {
            if (c.atEnd() || c.peek() == '\n') throw c.error(line, col, "nezavršen string literal");
            char d = c.consume();
            if (d == '"') break;
            if (d == '\\') escape(false);
        }
        add(STRING_LITERAL, start, line, col);
    }

    /** Text block: """ + (razmaci) + novi red ... """. Prvi navodnik je već potrošen. */
    private void textBlock(int start, int line, int col) {
        c.consume();
        c.consume();
        while (c.peek() == ' ' || c.peek() == '\t' || c.peek() == '\f') c.consume();
        if (c.peek() != '\n') throw c.error(line, col, "posle otvarajućeg \"\"\" mora da sledi novi red");
        while (true) {
            if (c.atEnd()) throw c.error(line, col, "nezavršen text block");
            if (c.matchText("\"\"\"")) break;
            if (c.consume() == '\\') escape(true);
        }
        add(STRING_LITERAL, start, line, col);
    }

    /** Backslash je već potrošen. */
    private void escape(boolean textBlock) {
        int line = c.line(), col = c.column() - 1;
        if (c.atEnd()) throw c.error(line, col, "nezavršen escape niz");
        char e = c.peek();
        if ("btnfrs\"'\\".indexOf(e) >= 0) { c.consume(); return; }
        if (textBlock && e == '\n') { c.consume(); return; }   // \ + novi red: nastavak reda
        if (Chars.isOctal(e)) {
            c.consume();
            int more = e <= '3' ? 2 : 1;
            for (int i = 0; i < more && Chars.isOctal(c.peek()); i++) c.consume();
            return;
        }
        if (e == 'u') {
            while (c.peek() == 'u') c.consume();
            for (int i = 0; i < 4; i++) {
                if (!Chars.isHex(c.peek())) throw c.error(line, col, "\\u escape traži 4 heksadekadne cifre");
                c.consume();
            }
            return;
        }
        c.consume();
        throw c.error(line, col, "neispravan escape niz '\\" + e + "'");
    }

    /** Prvi znak broja je već potrošen. */
    private void number(int start, int line, int col, char first) {
        boolean real = false;
        char p = c.peek();
        if (first == '0' && (p == 'x' || p == 'X')) {
            c.consume();
            if (digits(Chars::isHex, 0, line, col) == 0) throw c.error(line, col, "0x bez heksadekadnih cifara");
            if (c.peek() == '.' || c.peek() == 'p' || c.peek() == 'P') {
                c.consume();
                throw c.error(line, col, "heksadekadni realni literali nisu podržani");
            }
            if (c.peek() == 'l' || c.peek() == 'L') c.consume();
        } else if (first == '0' && (p == 'b' || p == 'B')) {
            c.consume();
            if (digits(Chars::isBinary, 0, line, col) == 0) throw c.error(line, col, "0b bez binarnih cifara");
            if (c.peek() == 'l' || c.peek() == 'L') c.consume();
        } else {
            if (first == '.') {
                real = true;
                digits(Chars::isDigit, 0, line, col);
            } else {
                digits(Chars::isDigit, 1, line, col);
                char n = c.peek(1);
                if (c.peek() == '.' && n != '.') {
                    if (Chars.isDigit(n)) {
                        c.consume();
                        real = true;
                        digits(Chars::isDigit, 0, line, col);
                    } else if (!Chars.isJavaIdentStart(n) || "eEfFdD".indexOf(n) >= 0) {
                        c.consume();   // "1." je validan double
                        real = true;
                    }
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
                digits(Chars::isDigit, 0, line, col);
            }
            char s = c.peek();
            if (s == 'f' || s == 'F' || s == 'd' || s == 'D') { c.consume(); real = true; }
            else if (!real && (s == 'l' || s == 'L')) c.consume();
        }
        if (!c.atEnd() && Chars.isJavaIdentPart(c.peek())) {
            c.consume();
            throw c.error(line, col, "neispravan sufiks broja");
        }
        add(real ? FLOAT_LITERAL : INT_LITERAL, start, line, col);
    }

    /**
     * Cifre sa '_' između cifara (Java dozvoljava više uzastopnih '_').
     * @param prior 1 ako je neposredno pre ovoga već potrošena cifra, inače 0
     * @return broj potrošenih cifara
     */
    private int digits(IntPredicate digit, int prior, int line, int col) {
        int count = 0;
        boolean afterDigit = prior > 0;
        while (!c.atEnd()) {
            char ch = c.peek();
            if (digit.test(ch)) {
                c.consume();
                count++;
                afterDigit = true;
            } else if (ch == '_') {
                if (!afterDigit) {
                    c.consume();
                    throw c.error(line, col, "'_' mora da stoji između cifara");
                }
                while (c.peek() == '_') c.consume();
                if (!digit.test(c.peek())) throw c.error(line, col, "'_' mora da stoji između cifara");
            } else {
                break;
            }
        }
        return count;
    }

    private void add(LangToken.Kind kind, int start, int line, int col) {
        tokens.add(new LangToken(kind, c.slice(start), line, col));
    }
}
