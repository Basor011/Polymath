package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;

import raf.pp.ast.Ast;
import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.*;

/** C: program na vrhu fajla i sitne razlike; ostalo je u CLikeParser. */
public final class CParser extends CLikeParser {
    public CParser(List<LangToken> tokens) { super(tokens, Lang.C); }

    // program = { functionDecl } EOF ;   (#direktive se preskaču)
    @Override public Ast.Program parse() {
        List<Ast.FunctionDeclaration> functions = new ArrayList<>();
        skipDirectives();
        if (atEnd()) throw error(peek(), "očekuje se funkcija");
        do {
            functions.add(functionDecl());
            skipDirectives();
        } while (!atEnd());
        return new Ast.Program(functions);
    }

    private void skipDirectives() { while (matchKind(PREPROCESSOR)) { } }

    @Override protected boolean checkType() { return checkKeyword("int", "bool", "string"); }

    @Override protected boolean checkPrint() {
        return checkKeyword("print")
                || checkKind(IDENT) && peek().lexeme().equals("printf") && checkNextSymbol("(");
    }

    @Override protected void consumePrintName() { advance(); }

    @Override protected boolean skipSpecialParameters(LangToken functionName) {
        if (!checkKeyword("void") || !checkNextSymbol(")")) return false;
        advance();                                       // int f(void)
        return true;
    }
}