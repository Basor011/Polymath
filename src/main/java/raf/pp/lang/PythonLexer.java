package raf.pp.lang;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntPredicate;

import static raf.pp.lang.LangToken.Kind.*;

/**
 * Leksička analiza Pythona (match/consume stil) sa NEWLINE / INDENT / DEDENT tokenima.
 * Pravila: prazne i komentarisane linije ne daju tokene; unutar (), [], {} nema NEWLINE/INDENT/DEDENT;
 * '\' na kraju reda spaja redove; tab = do sledećeg umnoška od 8, uz proveru mešanja tabova i razmaka.
 * Ne podržava: ugnežđene navodnike istog tipa unutar f-stringa (3.12+) - f-string je jedan STRING_LITERAL.
 * Meke ključne reči (match, case, type, _) ostaju IDENT; to rešava parser.
 */
public final class PythonLexer implements LineLexer {
    private static final Set<String> KEYWORDS = Set.of(
            "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del", "elif",
            "else", "except", "finally", "for", "from", "global", "if", "import", "in", "is", "lambda",
            "nonlocal", "not", "or", "pass", "raise", "return", "try", "while", "with", "yield");
    private static final Set<String> STRING_PREFIXES =
            Set.of("r", "u", "b", "f", "t", "br", "rb", "fr", "rf", "tr", "rt");
    private static final String[] SYMBOLS = {
            "**=", "//=", ">>=", "<<=", "...",
            "**", "//", "<<", ">>", "<=", ">=", "==", "!=", "->", ":=",
            "+=", "-=", "*=", "/=", "%=", "@=", "&=", "|=", "^=",
            "+", "-", "*", "/", "%", "@", "&", "|", "^", "~", "<", ">", "=",
            "(", ")", "[", "]", "{", "}", ",", ":", ".", ";"};
    private static final Set<String> SEPARATORS =
            Set.of("(", ")", "[", "]", "{", "}", ",", ":", ".", ";", "...", "->");

    private record Open(char opener, char closer, int line, int col) {}

    private final SourceCursor c;
    private final boolean tolerant;
    private final boolean comments;
    private final List<LangToken> tokens;
    private final Deque<Integer> indents = new ArrayDeque<>();     // širina uvlačenja (tab = 8)
    private final Deque<Integer> altIndents = new ArrayDeque<>();  // isto, ali tab = 1 (provera mešanja)
    private final Deque<Open> brackets = new ArrayDeque<>();
    private boolean atLineStart = true;
    private boolean lineHasTokens = false;
    private boolean continued = false;   // poslednji korak je potrošio "\\" + novi red

    PythonLexer(SourceCursor cursor, boolean tolerant, boolean comments, List<LangToken> sink) {
        this.c = cursor;
        this.tolerant = tolerant;
        this.comments = comments;
        this.tokens = sink;
        indents.push(0);
        altIndents.push(0);
    }

    public static List<LangToken> scan(String source, boolean tolerant, boolean comments) {
        List<LangToken> out = new ArrayList<>();
        PythonLexer lexer = new PythonLexer(new SourceCursor(source), tolerant, comments, out);
        while (!lexer.c.atEnd()) lexer.scanLine();
        lexer.finish();
        out.add(new LangToken(EOF, "", lexer.c.line(), lexer.c.column()));
        return List.copyOf(out);
    }

    /** Linija se ne završava dok su zagrade otvorene ili je red spojen sa '\\'. */
    @Override public void scanLine() {
        int startLine = c.line();
        while (!c.atEnd()) {
            try { step(); }
            catch (LexException ex) { if (!tolerant) throw ex; }
            if (c.line() > startLine && c.column() == 1 && brackets.isEmpty() && !continued) return;
        }
    }

    @Override public void finish() {
        if (!tolerant && !brackets.isEmpty()) {
            Open open = brackets.peek();
            throw c.error(open.line(), open.col(), "zagrada '" + open.opener() + "' nije zatvorena");
        }
        int line = c.line(), col = c.column();
        if (lineHasTokens) { tokens.add(new LangToken(NEWLINE, "", line, col)); lineHasTokens = false; }
        while (indents.size() > 1) {
            indents.pop();
            altIndents.pop();
            tokens.add(new LangToken(DEDENT, "", line, col));
        }
    }

    /** Svaki korak potroši bar jedan znak pre bacanja greške, pa petlja uvek napreduje. */
    private void step() {
        continued = false;
        if (atLineStart && brackets.isEmpty()) { lineStart(); return; }
        int start = c.pos(), line = c.line(), col = c.column();
        char ch = c.peek();
        if (ch == ' ' || ch == '\t' || ch == '\f') { c.consume(); return; }
        if (ch == '\n') {
            c.consume();
            if (brackets.isEmpty()) {
                if (lineHasTokens) tokens.add(new LangToken(NEWLINE, "\n", line, col));
                lineHasTokens = false;
                atLineStart = true;
            }
            return;
        }
        if (ch == '#') { comment(); return; }
        if (ch == '\\') {
            c.consume();
            if (c.peek() == '\n' && !c.atEnd()) { c.consume(); continued = true; return; }   // nastavak reda
            throw c.error(line, col, "'\\' mora da bude poslednji znak u redu");
        }
        if (Chars.isDigit(ch) || ch == '.' && Chars.isDigit(c.peek(1))) { number(start, line, col); return; }
        if (ch == '"' || ch == '\'') { stringLiteral(start, line, col); return; }
        if (Chars.isPyIdentStart(ch)) { identifier(start, line, col); return; }
        for (String symbol : SYMBOLS) {
            if (c.matchText(symbol)) { symbol(symbol, start, line, col); return; }
        }
        c.consume();
        throw c.error(line, col, "neočekivan znak '" + ch + "'");
    }

    /** Početak logičke linije: meri uvlačenje i emituje INDENT/DEDENT. Prazne i komentarisane linije se preskaču. */
    private void lineStart() {
        int from = c.pos();
        int width = 0, alt = 0;
        while (!c.atEnd()) {
            char ch = c.peek();
            if (ch == ' ') { width++; alt++; }
            else if (ch == '\t') { width = (width / 8 + 1) * 8; alt++; }
            else if (ch == '\f') { width = 0; alt = 0; }
            else break;
            c.consume();
        }
        atLineStart = false;   // postavljeno pre bilo kakvog bacanja greške
        if (c.atEnd()) return;
        char ch = c.peek();
        if (ch == '\n') { c.consume(); atLineStart = true; return; }
        if (ch == '#') {
            comment();
            if (!c.atEnd()) c.consume();
            atLineStart = true;
            return;
        }
        int line = c.line(), col = c.column();
        if (width == indents.peek()) {
            if (alt != altIndents.peek()) throw inconsistent(line, col);
        } else if (width > indents.peek()) {
            if (alt <= altIndents.peek()) throw inconsistent(line, col);
            indents.push(width);
            altIndents.push(alt);
            tokens.add(new LangToken(INDENT, c.slice(from), line, 1));
        } else {
            while (width < indents.peek()) {
                indents.pop();
                altIndents.pop();
                tokens.add(new LangToken(DEDENT, "", line, col));
            }
            if (width != indents.peek()) {
                throw c.error(line, col, "uvlačenje se ne poklapa ni sa jednim spoljnim nivoom");
            }
            if (alt != altIndents.peek()) throw inconsistent(line, col);
        }
    }

    private LexException inconsistent(int line, int col) {
        return c.error(line, col, "nedosledno mešanje tabova i razmaka u uvlačenju");
    }

    private void comment() {
        int start = c.pos(), line = c.line(), col = c.column();
        while (!c.atEnd() && c.peek() != '\n') c.consume();
        if (comments) tokens.add(new LangToken(COMMENT, c.slice(start), line, col));
    }

    private void identifier(int start, int line, int col) {
        c.consume();
        while (!c.atEnd() && Chars.isPyIdentPart(c.peek())) c.consume();
        String text = c.slice(start);
        char next = c.peek();
        if ((next == '"' || next == '\'') && text.length() <= 2
                && STRING_PREFIXES.contains(text.toLowerCase(Locale.ROOT))) {
            stringLiteral(start, line, col);
            return;
        }
        LangToken.Kind kind = switch (text) {
            case "True", "False" -> BOOL_LITERAL;
            case "None" -> NULL_LITERAL;
            default -> KEYWORDS.contains(text) ? KEYWORD : IDENT;
        };
        add(kind, start, line, col);
    }

    /** Kursor je na otvarajućem navodniku (prefiks, ako ga ima, je već potrošen). */
    private void stringLiteral(int start, int line, int col) {
        char quote = c.consume();
        boolean triple = c.peek() == quote && c.peek(1) == quote;
        if (triple) { c.consume(); c.consume(); }
        while (true) {
            if (c.atEnd()) {
                throw c.error(line, col, triple ? "nezavršen string sa tri navodnika" : "nezavršen string literal");
            }
            char d = c.peek();
            if (d == '\\') {   // backslash štiti sledeći znak, i u raw stringovima
                c.consume();
                if (!c.atEnd()) c.consume();
                continue;
            }
            if (!triple && d == '\n') throw c.error(line, col, "nezavršen string literal (novi red u stringu)");
            if (d == quote) {
                if (!triple) { c.consume(); break; }
                if (c.peek(1) == quote && c.peek(2) == quote) {
                    c.consume();
                    c.consume();
                    c.consume();
                    break;
                }
            }
            c.consume();
        }
        add(STRING_LITERAL, start, line, col);
    }

    private void number(int start, int line, int col) {
        char first = c.consume();
        boolean real = false;
        char p = Character.toLowerCase(c.peek());
        if (first == '0' && (p == 'x' || p == 'o' || p == 'b')) {
            c.consume();
            IntPredicate digit = p == 'x' ? Chars::isHex : p == 'o' ? Chars::isOctal : Chars::isBinary;
            if (digits(digit, line, col) == 0) throw c.error(line, col, "'0" + p + "' bez cifara");
        } else {
            if (first == '.') {
                real = true;
                digits(Chars::isDigit, line, col);
            } else {
                digits(Chars::isDigit, line, col);
                if (c.peek() == '.') {
                    c.consume();
                    real = true;
                    if (Chars.isDigit(c.peek())) digits(Chars::isDigit, line, col);
                }
            }
            if (c.peek() == 'e' || c.peek() == 'E') {
                char n = c.peek(1);
                boolean signed = n == '+' || n == '-';
                if (Chars.isDigit(n) || signed && Chars.isDigit(c.peek(2))) {
                    c.consume();
                    if (signed) c.consume();
                    real = true;
                    digits(Chars::isDigit, line, col);
                }
            }
            if (c.peek() == 'j' || c.peek() == 'J') { c.consume(); real = true; }   // kompleksan broj
            String text = c.slice(start);
            if (!real && text.length() > 1 && text.charAt(0) == '0'
                    && !text.chars().allMatch(x -> x == '0' || x == '_')) {
                throw c.error(line, col, "dekadni ceo broj ne sme da počinje nulom");
            }
        }
        if (!c.atEnd() && Chars.isPyIdentPart(c.peek())) {
            c.consume();
            throw c.error(line, col, "neispravan sufiks broja");
        }
        add(real ? FLOAT_LITERAL : INT_LITERAL, start, line, col);
    }

    /** Cifre sa najviše jednim '_' između cifara; vraća broj potrošenih cifara. */
    private int digits(IntPredicate digit, int line, int col) {
        int count = 0;
        while (!c.atEnd()) {
            char ch = c.peek();
            if (digit.test(ch)) {
                c.consume();
                count++;
            } else if (ch == '_') {
                c.consume();
                if (!digit.test(c.peek())) throw c.error(line, col, "'_' mora da stoji između cifara");
            } else {
                break;
            }
        }
        return count;
    }

    private void symbol(String symbol, int start, int line, int col) {
        add(SEPARATORS.contains(symbol) ? SEPARATOR : OPERATOR, start, line, col);
        switch (symbol) {
            case "(" -> brackets.push(new Open('(', ')', line, col));
            case "[" -> brackets.push(new Open('[', ']', line, col));
            case "{" -> brackets.push(new Open('{', '}', line, col));
            case ")", "]", "}" -> {
                Open open = brackets.peek();
                if (open == null) throw c.error(line, col, "zatvorena zagrada '" + symbol + "' bez otvorene");
                if (open.closer() != symbol.charAt(0)) {
                    throw c.error(line, col, "očekivano '" + open.closer() + "' (otvorena na "
                            + open.line() + ":" + open.col() + "), a nađeno '" + symbol + "'");
                }
                brackets.pop();
            }
            default -> { }
        }
    }

    private void add(LangToken.Kind kind, int start, int line, int col) {
        lineHasTokens = true;
        tokens.add(new LangToken(kind, c.slice(start), line, col));
    }
}
