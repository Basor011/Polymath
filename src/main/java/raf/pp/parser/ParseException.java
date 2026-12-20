package raf.pp.parser;

import raf.pp.lang.LangToken;

/** Sintaksna greška sa pozicijom. Nasleđuje IllegalArgumentException, pa GUI već hvata. */
public final class ParseException extends IllegalArgumentException {
    public ParseException(LangToken token, String message) {
        super("Sintaksna greška " + token.line() + ":" + token.column() + " kod '"
                + (token.kind() == LangToken.Kind.EOF ? "EOF" : token.lexeme()) + "'"
                + (token.lang() == null ? "" : " [" + token.lang().tag() + "]") + ": " + message);
    }
}
