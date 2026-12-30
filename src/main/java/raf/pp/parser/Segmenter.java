package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;

import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.*;

/**
 * Deli tok tokena na segmente jednog jezika. Granicu Pythona određuje oznaka tokena (PY).
 * C i Java dele sintaksu, pa se ne razlikuju po liniji nego po prvom tokenu svake celine
 * na najvišem nivou: import/package/public/class je Java, sve ostalo je C.
 */
final class Segmenter {
    record Segment(Lang lang, List<LangToken> tokens) {}

    private final List<LangToken> tokens;
    private final List<Segment> segments = new ArrayList<>();
    private List<LangToken> current = new ArrayList<>();
    private Lang lang;

    private Segmenter(List<LangToken> tokens) { this.tokens = tokens; }

    static List<Segment> split(List<LangToken> tokens) { return new Segmenter(tokens).run(); }

    private List<Segment> run() {
        int depth = 0;                // dubina { } u C/Java kodu
        boolean unitStart = true;     // da li sledeci token pocinje novu celinu
        for (LangToken token : tokens) {
            if (token.kind() == EOF) break;
            if (token.lang() == Lang.PYTHON) {
                add(Lang.PYTHON, token);
                depth = 0;
                unitStart = true;
                continue;
            }
            if (token.kind() == PREPROCESSOR) continue;          // #include nema znacenje, brise se
            Lang unit = unitStart || lang == Lang.PYTHON ? languageOf(token) : lang;
            add(unit, token);
            unitStart = false;
            if (token.isSymbol("{")) depth++;
            else if (token.isSymbol("}") && --depth <= 0) { depth = 0; unitStart = true; }
            else if (depth == 0 && token.isSymbol(";")) unitStart = true;
        }
        close(tokens.getLast());
        return segments;
    }

    private Lang languageOf(LangToken token) {
        return switch (token.lexeme()) {
            case "import", "package", "public", "class" -> Lang.JAVA;
            default -> Lang.C;
        };
    }

    private void add(Lang next, LangToken token) {
        if (next != lang) {
            close(token);
            lang = next;
        }
        current.add(token);
    }

    /** Svaki segment dobija svoj EOF na mestu gde počinje sledeći. */
    private void close(LangToken at) {
        if (current.stream().anyMatch(t -> t.kind() != NEWLINE)) {
            current.add(new LangToken(EOF, "", at.line(), at.column(), lang));
            segments.add(new Segment(lang, List.copyOf(current)));
        }
        current = new ArrayList<>();
    }
}