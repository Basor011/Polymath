package raf.pp.parser;

import java.util.List;

import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.EOF;

/** Zajednički alati svih rekurzivnih parsera: kretanje kroz tokene, match/consume i greške. */
public abstract class ParserBase {
    protected final List<LangToken> tokens;
    private int current;

    protected ParserBase(List<LangToken> tokens) {
        if (tokens.isEmpty() || tokens.getLast().kind() != EOF) {
            throw new IllegalArgumentException("Parser očekuje listu tokena koja se završava sa EOF");
        }
        this.tokens = tokens;
    }

    protected LangToken peek() { return tokens.get(current); }
    protected LangToken peekNext() { return tokens.get(Math.min(current + 1, tokens.size() - 1)); }
    protected LangToken previous() { return tokens.get(current - 1); }
    protected boolean atEnd() { return peek().kind() == EOF; }

    /** Troši tekući token (osim EOF-a) i vraća ga. */
    protected LangToken advance() {
        LangToken token = peek();
        if (!atEnd()) current++;
        return token;
    }

    // check: pogledaj, ne troši
    protected boolean checkKind(LangToken.Kind kind) { return peek().kind() == kind; }
    protected boolean checkKeyword(String... words) {
        for (String word : words) if (peek().isKeyword(word)) return true;
        return false;
    }
    protected boolean checkSymbol(String... symbols) {
        for (String symbol : symbols) if (peek().isSymbol(symbol)) return true;
        return false;
    }
    protected boolean checkNextSymbol(String symbol) { return peekNext().isSymbol(symbol); }

    // match: ako je to što očekuješ, potroši i vrati true
    protected boolean matchKind(LangToken.Kind... kinds) {
        for (LangToken.Kind kind : kinds) {
            if (checkKind(kind)) { advance(); return true; }
        }
        return false;
    }
    protected boolean matchKeyword(String... words) {
        if (checkKeyword(words)) { advance(); return true; }
        return false;
    }
    protected boolean matchSymbol(String... symbols) {
        if (checkSymbol(symbols)) { advance(); return true; }
        return false;
    }

    // consume: mora da bude to, inače sintaksna greška
    protected LangToken consumeKind(LangToken.Kind kind, String message) {
        if (checkKind(kind)) return advance();
        throw error(peek(), message);
    }
    protected LangToken consumeKeyword(String word, String message) {
        if (checkKeyword(word)) return advance();
        throw error(peek(), message);
    }
    protected LangToken consumeSymbol(String symbol, String message) {
        if (checkSymbol(symbol)) return advance();
        throw error(peek(), message);
    }

    protected ParseException error(LangToken token, String message) {
        return new ParseException(token, message);
    }
}