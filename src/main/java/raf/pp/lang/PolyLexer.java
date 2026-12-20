package raf.pp.lang;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static raf.pp.lang.LangToken.Kind.EOF;

/**
 * Višejezični lexer: svaku liniju leksira jezikom koji prepozna LanguageDetector. Jezik se menja
 * samo na početku nove linije; linija se uvek u celosti leksira jednim jezikom, a otvorene višelinijske
 * konstrukcije (blok komentar, text block, """...""", zagrade u Pythonu) drže jezik dok se ne zatvore.
 *
 * Linija bez dokaza ("x = 5") ostaje u jeziku prethodne linije; na početku fajla uzima jezik prve
 * sledeće linije sa dokazima. Kod izjednačenja ostaje se u tekućem jeziku ako je među kandidatima,
 * inače se bira po prioritetu C, Java, Python.
 */
public final class PolyLexer {
    private static final Lang DEFAULT = Lang.C;

    private PolyLexer() {}

    /** @param forced ako nije null, preskače prepoznavanje i sve leksira tim jezikom */
    public static List<LangToken> scan(String source, boolean tolerant, boolean comments, Lang forced) {
        String text = SourceCursor.normalize(source);
        String[] lines = text.split("\n", -1);
        List<Set<Lang>> candidates = new ArrayList<>(lines.length);
        for (String line : lines) candidates.add(LanguageDetector.detect(line));

        SourceCursor cursor = SourceCursor.ofNormalized(text);
        List<LangToken> out = new ArrayList<>();
        LineLexer lexer = null;
        Lang current = null;
        int mark = 0;   // od ovog indeksa tokeni još nemaju oznaku jezika
        while (!cursor.atEnd()) {
            Lang lang = forced != null ? forced : choose(candidates, cursor.line() - 1, current);
            if (lang != current) {
                if (lexer != null) {
                    lexer.finish();
                    stamp(out, mark, current);
                }
                lexer = create(lang, cursor, tolerant, comments, out);
                current = lang;
                mark = out.size();
            }
            lexer.scanLine();
            stamp(out, mark, current);
            mark = out.size();
        }
        if (lexer != null) {
            lexer.finish();
            stamp(out, mark, current);
        }
        out.add(new LangToken(EOF, "", cursor.line(), cursor.column()));
        return List.copyOf(out);
    }

    /** Bira jezik za liniju: dokazi iz detektora, uz nasleđivanje tekućeg jezika kad nema dokaza ili je izjednačenje. */
    private static Lang choose(List<Set<Lang>> candidates, int index, Lang current) {
        Set<Lang> options = index < candidates.size() ? candidates.get(index) : Set.of();
        if (options.isEmpty()) {
            if (current != null) return current;
            for (int j = index + 1; j < candidates.size(); j++) {
                if (!candidates.get(j).isEmpty()) return pick(candidates.get(j));
            }
            return DEFAULT;
        }
        if (current != null && options.contains(current)) return current;
        return pick(options);
    }

    private static Lang pick(Set<Lang> options) {
        return EnumSet.copyOf(options).iterator().next();   // redosled enum-a = prioritet
    }

    private static LineLexer create(Lang lang, SourceCursor cursor, boolean tolerant, boolean comments,
                                    List<LangToken> out) {
        return switch (lang) {
            case C -> new CLexer(cursor, tolerant, comments, out);
            case JAVA -> new JavaLexer(cursor, tolerant, comments, out);
            case PYTHON -> new PythonLexer(cursor, tolerant, comments, out);
        };
    }

    private static void stamp(List<LangToken> out, int from, Lang lang) {
        for (int i = from; i < out.size(); i++) out.set(i, out.get(i).withLang(lang));
    }
}
