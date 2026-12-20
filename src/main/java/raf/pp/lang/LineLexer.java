package raf.pp.lang;

/** Lexer koji radi liniju po liniju nad zajedničkim SourceCursor-om, da bi višejezični lexer mogao da menja jezik na granici linije. */
public interface LineLexer {
    /**
     * Potroši tekuću liniju. Višelinijske konstrukcije koje se u njoj otvore (blok komentar, text block,
     * trostruki string, otvorene zagrade i '\\' u Pythonu) se dovršavaju, pa se jezik ne menja usred njih.
     */
    void scanLine();

    /** Kraj segmenta jednog jezika: Python tu zatvara logičku liniju i uvlačenja (NEWLINE, DEDENT). */
    void finish();
}
