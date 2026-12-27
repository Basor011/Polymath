package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;

import raf.pp.ast.Ast;
import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.IDENT;

/** Java: klasa je samo omotač, njene statičke metode postaju obične funkcije u Ast.Program. */
public final class JavaParser extends CLikeParser {
    public JavaParser(List<LangToken> tokens) { super(tokens, Lang.JAVA); }

    // program = { ("package" | "import") ... ";" } classDecl { classDecl } EOF ;
    @Override public Ast.Program parse() {
        while (matchKeyword("package", "import")) skipToSemicolon();
        List<Ast.FunctionDeclaration> functions = new ArrayList<>();
        do { classDecl(functions); } while (!atEnd());
        return new Ast.Program(functions);
    }

    private void skipToSemicolon() {
        while (!atEnd() && !checkSymbol(";")) advance();
        consumeSymbol(";", "očekuje se ';'");
    }

    // classDecl = [ "public" ] "class" IDENT "{" { method } "}" ;
    private void classDecl(List<Ast.FunctionDeclaration> functions) {
        matchKeyword("public");
        consumeKeyword("class", "očekuje se 'class'");
        consumeKind(IDENT, "očekuje se ime klase");
        consumeSymbol("{", "očekuje se '{' posle imena klase");
        while (!checkSymbol("}") && !atEnd()) functions.add(method());
        consumeSymbol("}", "očekuje se '}' na kraju klase");
    }

    // method = [ "public" | "private" | "protected" ] "static" functionDecl ;
    private Ast.FunctionDeclaration method() {
        matchKeyword("public", "private", "protected");
        consumeKeyword("static", "podržane su samo statičke metode");
        return functionDecl();
    }

    /** String nije ključna reč u Javi, pa stiže kao IDENT. */
    @Override protected boolean checkType() {
        return checkKeyword("int", "boolean") || checkWord("String");
    }

    @Override protected boolean checkPrint() { return checkWord("System"); }

    // printName = "System" "." "out" "." ( "println" | "print" ) ;
    @Override protected void consumePrintName() {
        advance();                                       // System
        consumeSymbol(".", "očekuje se '.' posle System");
        consumeWord("očekuje se 'out'", "out");
        consumeSymbol(".", "očekuje se '.' posle out");
        consumeWord("očekuje se 'println' ili 'print'", "println", "print");
    }

    /** main(String[] args): argumenti se ne koriste, pa main nema parametre kao u C-u. */
    @Override protected boolean skipSpecialParameters(LangToken functionName) {
        if (!functionName.lexeme().equals("main") || !checkWord("String") || !checkNextSymbol("[")) return false;
        advance();                                       // String
        advance();                                       // [
        consumeSymbol("]", "očekuje se ']'");
        consumeKind(IDENT, "očekuje se ime parametra");
        return true;
    }

    private boolean checkWord(String word) { return checkKind(IDENT) && peek().lexeme().equals(word); }

    private void consumeWord(String message, String... words) {
        for (String word : words) {
            if (checkWord(word)) { advance(); return; }
        }
        throw error(peek(), message);
    }
}