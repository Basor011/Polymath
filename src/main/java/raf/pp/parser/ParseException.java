package raf.pp.parser;

import raf.pp.lang.LangToken;

/** Sintaksna greška sa pozicijom. Nasleđuje IllegalArgumentException, pa GUI već hvata. */
public final class ParseException extends IllegalArgumentException {
    public ParseException(LangToken token, String message) {
        super("Sintaksna greška " + token.line() + ":" + token.column() + " kod '"
                + (describe(token)) + "'"
                + (token.lang() == null ? "" : " [" + token.lang().tag() + "]") + ": " + message);
    }

    private static String describe(LangToken token) {
        return switch (token.kind()) {
            case EOF, NEWLINE, INDENT, DEDENT -> token.kind().name();
            default -> token.lexeme();
        };
    }
}

