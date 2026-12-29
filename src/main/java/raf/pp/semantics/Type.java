package raf.pp.semantics;

import raf.pp.lang.LangToken;

/** Zajednički tipovi: imena iz sva tri jezika svode se na ova četiri. */
public enum Type {
    INT("int"), BOOL("bool"), STRING("string"), VOID("void");

    private final String label;

    Type(String label) { this.label = label; }

    static Type of(LangToken token) {
        return switch (token.lexeme()) {
            case "int" -> INT;
            case "bool", "boolean" -> BOOL;
            case "string", "String", "str" -> STRING;
            case "void", "None" -> VOID;
            default -> throw new SemanticException(token, "nepoznat tip");
        };
    }

    @Override public String toString() { return label; }
}