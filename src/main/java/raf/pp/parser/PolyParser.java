package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;

import raf.pp.ast.Ast;
import raf.pp.lang.LangToken;

/** Svaki segment parsira parser njegovog jezika, a funkcije se spajaju u jedan program. */
public final class PolyParser {
    private final List<LangToken> tokens;

    public PolyParser(List<LangToken> tokens) { this.tokens = tokens; }

    public Ast.Program parse() {
        List<Ast.FunctionDeclaration> functions = new ArrayList<>();
        for (Segmenter.Segment segment : Segmenter.split(tokens)) {
            Ast.Program part = switch (segment.lang()) {
                case C -> new CParser(segment.tokens()).parse();
                case JAVA -> new JavaParser(segment.tokens()).parse();
                case PYTHON -> new PythonParser(segment.tokens()).parse();
            };
            functions.addAll(part.functions());
        }
        if (functions.isEmpty()) throw new ParseException(tokens.getLast(), "očekuje se funkcija");
        return new Ast.Program(functions);
    }
}