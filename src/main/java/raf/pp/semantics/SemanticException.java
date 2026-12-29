package raf.pp.semantics;

import raf.pp.lang.LangToken;

/** Semantička greška sa pozicijom; nasleđuje IllegalArgumentException, pa je GUI već hvata. */
public final class SemanticException extends IllegalArgumentException {
    public SemanticException(LangToken token, String message) {
        super("Semantička greška " + token.line() + ":" + token.column() + " kod '" + token.lexeme() + "'"
                + (token.lang() == null ? "" : " [" + token.lang().tag() + "]") + ": " + message);
    }

    /** Za greške koje nemaju svoje mesto u kodu (npr. nema main funkcije). */
    public SemanticException(String message) {
        super("Semantička greška: " + message);
    }
}