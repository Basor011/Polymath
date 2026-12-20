package raf.pp.lang;

import java.util.List;

/** Python: za sada samo leksička analiza. */
public final class PythonLang extends LexOnlyLanguage {
    private static final List<Example> EXAMPLES = List.of(
            example("py-01-osnovni.py", "Python: funkcije, klasa, uvlačenje"),
            example("py-02-stringovi-brojevi.py", "Python: stringovi, brojevi, nastavak reda"),
            example("py-03-greska-uvlacenja.py", "Python: leksička greška - uvlačenje"));

    @Override public String name() { return "Python"; }
    @Override public String sample() { return EXAMPLES.getFirst().source(); }
    @Override public List<Example> examples() { return EXAMPLES; }
    @Override protected List<LangToken> scan(String source, boolean tolerant, boolean comments) {
        return PythonLexer.scan(source, tolerant, comments);
    }
}
