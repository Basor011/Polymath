package raf.pp.lang;

import java.util.List;
import java.util.Set;

/** Java: za sada samo leksička analiza. */
public final class JavaLang extends LexOnlyLanguage {
    private static final Set<String> TYPES =
            Set.of("boolean", "byte", "char", "short", "int", "long", "float", "double", "void");
    private static final List<Example> EXAMPLES = List.of(
            example("java-01-osnovni.java", "Java: osnovni program"),
            example("java-02-literali.java", "Java: literali, text block, generics"),
            example("java-03-nezavrsen-string.java", "Java: leksička greška - nezavršen string"));

    @Override public String name() { return "Java"; }
    @Override public String sample() { return EXAMPLES.getFirst().source(); }
    @Override public List<Example> examples() { return EXAMPLES; }
    @Override protected Set<String> typeKeywords() { return TYPES; }
    @Override protected List<LangToken> scan(String source, boolean tolerant, boolean comments) {
        return JavaLexer.scan(source, tolerant, comments);
    }
}
