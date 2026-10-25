package raf.pp.minic.lexer;

/** Zajednički oblik tokena oba lexera. Pozicije su 1-based. */
public record Token(Kind kind, String lexeme, int line, int column) {
    public enum Kind {
        INT, BOOL, STRING, TRUE, FALSE, IF, ELSE, WHILE, PRINT, RETURN,
        IDENT, NUMBER, STRING_LITERAL,
        LPAREN, RPAREN, LBRACE, RBRACE, COMMA, SEMICOLON,
        ASSIGN, EQUAL_EQUAL, BANG, BANG_EQUAL,
        LESS, LESS_EQUAL, GREATER, GREATER_EQUAL,
        PLUS, MINUS, STAR, SLASH,
        EOF,
        HEX_LITERAL, CHAR_LITERAL, REAL_LITERAL
    }
}
