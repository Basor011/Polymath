package raf.pp.lang;

/** Jezici koje višejezični lexer prepoznaje. Redosled je i prioritet kod izjednačenja. */
public enum Lang {
    C("C"), JAVA("JAVA"), PYTHON("PY");

    private final String tag;

    Lang(String tag) { this.tag = tag; }

    /** Kratka oznaka za ispis tokena. */
    public String tag() { return tag; }
}
