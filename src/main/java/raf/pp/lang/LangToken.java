package raf.pp.lang;

/**
 * Zajednički token za Javu i Python (kasnije i MiniC). Pozicije su 1-based.
 * Ključne reči, operatori i separatori se razlikuju po lexeme-u, pa parser koristi
 * pomoćne metode: token.isKeyword("if"), token.isSymbol("(").
 */
public record LangToken(Kind kind, String lexeme, int line, int column, Lang lang) {
    public LangToken(Kind kind, String lexeme, int line, int column) {
        this(kind, lexeme, line, column, null);
    }

    /** Isti token sa oznakom jezika (popunjava višejezični lexer). */
    public LangToken withLang(Lang lang) {
        return new LangToken(kind, lexeme, line, column, lang);
    }

    public enum Kind {
        KEYWORD, IDENT,
        INT_LITERAL, FLOAT_LITERAL, CHAR_LITERAL, STRING_LITERAL, BOOL_LITERAL, NULL_LITERAL,
        OPERATOR, SEPARATOR,
        NEWLINE, INDENT, DEDENT,   // NEWLINE/INDENT/DEDENT se javljaju samo kod Pythona
        PREPROCESSOR,              // C: cela linija #include / #define ...
        COMMENT,                   // samo za bojenje u editoru, nikad u običnom toku tokena
        EOF
    }

    public boolean isKeyword(String word) {
        return kind == Kind.KEYWORD && lexeme.equals(word);
    }

    public boolean isSymbol(String text) {
        return (kind == Kind.OPERATOR || kind == Kind.SEPARATOR) && lexeme.equals(text);
    }
}
