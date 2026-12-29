package raf.pp.lang;

//  Redosled je i prioritet kod izjednacenja.
public enum Lang {
    C("C"), JAVA("JAVA"), PYTHON("PY");

    private final String tag;

    Lang(String tag) { this.tag = tag; }

    /** Kratka oznaka za ispis tokena. */
    public String tag() { return tag; }
}
