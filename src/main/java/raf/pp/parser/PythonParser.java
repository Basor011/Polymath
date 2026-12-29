package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import raf.pp.ast.Ast;
import raf.pp.ast.Ast.Op;
import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.*;

/**
 * Parser za podskup Pythona. Blokove ne određuju { } nego NEWLINE, INDENT i DEDENT tokeni.
 * Izrazi se dele sa C-om i Javom (ExpressionParser), a naredbe su posebne.
 */
public final class PythonParser extends ParserBase {
    private final ExpressionParser expressions;

    public PythonParser(List<LangToken> tokens) {
        super(tokens);
        this.expressions = new ExpressionParser(this, List.of(
                Map.of("or", Op.OR),
                Map.of("and", Op.AND),
                Map.of("==", Op.EQ, "!=", Op.NE, "<", Op.LT, "<=", Op.LE, ">", Op.GT, ">=", Op.GE),
                Map.of("+", Op.ADD, "-", Op.SUB),
                Map.of("*", Op.MUL, "//", Op.FLOORDIV)),
                Map.of("-", Op.NEG));
        expressions.pythonRules(2);   // nivo 2 su poređenja
    }

    // program = { NEWLINE | functionDef } EOF ;
    public Ast.Program parse() {
        List<Ast.FunctionDeclaration> functions = new ArrayList<>();
        while (!atEnd()) {
            if (matchKind(NEWLINE)) continue;
            if (!checkKeyword("def")) throw error(peek(), "van funkcije je dozvoljen samo 'def'");
            functions.add(functionDef());
        }
        if (functions.isEmpty()) throw error(peek(), "očekuje se funkcija");
        return new Ast.Program(functions);
    }

    // functionDef = "def" IDENT "(" [ parameter { "," parameter } ] ")" [ "->" type ] block ;
    private Ast.FunctionDeclaration functionDef() {
        consumeKeyword("def", "očekuje se 'def'");
        LangToken name = consumeKind(IDENT, "očekuje se ime funkcije");
        consumeSymbol("(", "očekuje se '(' posle imena funkcije");
        List<Ast.Parameter> parameters = new ArrayList<>();
        if (!checkSymbol(")")) {
            do { parameters.add(parameter()); }
            while (matchSymbol(","));
        }
        consumeSymbol(")", "očekuje se ')' posle parametara");
        LangToken returnType = matchSymbol("->") ? type(true) : null;
        return new Ast.FunctionDeclaration(Lang.PYTHON, returnType, name, parameters, block());
    }

    // parameter = IDENT [ ":" type ] ;
    private Ast.Parameter parameter() {
        LangToken name = consumeKind(IDENT, "očekuje se ime parametra");
        LangToken type = matchSymbol(":") ? type(false) : null;
        return new Ast.Parameter(type, name);
    }

    // type = "int" | "bool" | "str" | "None" (None samo kao povratni tip) ;
    private LangToken type(boolean allowNone) {
        if (checkKind(IDENT) && List.of("int", "bool", "str").contains(peek().lexeme())) return advance();
        if (allowNone && checkKind(NULL_LITERAL)) return advance();
        throw error(peek(), "očekuje se tip: int, bool ili str");
    }

    // block = ":" NEWLINE INDENT statement { statement } DEDENT ;
    private Ast.Block block() {
        consumeSymbol(":", "očekuje se ':'");
        consumeKind(NEWLINE, "posle ':' mora da sledi novi red");
        consumeKind(INDENT, "očekuje se uvučen blok");
        List<Ast.Stmt> statements = new ArrayList<>();
        do {
            if (matchKeyword("pass")) endOfLine();      // pass ne pravi čvor
            else statements.add(statement());
        } while (!matchKind(DEDENT) && !atEnd());
        return new Ast.Block(statements);
    }

    // statement = ifStmt | whileStmt | returnStmt | printStmt | callStmt | assignment ;
    private Ast.Stmt statement() {
        if (checkKeyword("if")) return ifStmt();
        if (checkKeyword("while")) return whileStmt();
        if (checkKeyword("return")) return returnStmt();
        if (checkKind(IDENT) && checkNextSymbol("(")) {
            return peek().lexeme().equals("print") ? printStmt() : callStmt();
        }
        if (checkKind(IDENT)) return assignment();
        if (checkKind(INDENT)) throw error(peek(), "neočekivano uvlačenje");
        throw error(peek(), "očekuje se naredba");
    }

    // ifStmt = ("if" | "elif") expression block [ elifStmt | "else" block ] ;
    private Ast.If ifStmt() {
        LangToken keyword = advance();                  // if ili elif
        Ast.Expr condition = expressions.parse();
        Ast.Block thenBranch = block();
        Ast.Stmt elseBranch = null;
        if (checkKeyword("elif")) elseBranch = ifStmt();    // elif = ugnežđeni if u else grani
        else if (matchKeyword("else")) elseBranch = block();
        return new Ast.If(keyword, condition, thenBranch, elseBranch);
    }

    // whileStmt = "while" expression block ;
    private Ast.While whileStmt() {
        LangToken keyword = advance();
        Ast.Expr condition = expressions.parse();
        return new Ast.While(keyword, condition, block());
    }

    // returnStmt = "return" [ expression ] NEWLINE ;
    private Ast.Return returnStmt() {
        LangToken keyword = advance();
        Ast.Expr value = checkKind(NEWLINE) ? null : expressions.parse();
        endOfLine();
        return new Ast.Return(keyword, value);
    }

    // printStmt = "print" "(" expression ")" NEWLINE ;
    private Ast.Print printStmt() {
        advance();                                      // print
        consumeSymbol("(", "očekuje se '(' posle print");
        Ast.Expr value = expressions.parse();
        consumeSymbol(")", "očekuje se ')' (print prima tačno jedan izraz)");
        endOfLine();
        return new Ast.Print(value);
    }

    // callStmt = functionCall NEWLINE ;
    private Ast.CallStatement callStmt() {
        Ast.FunctionCall call = expressions.call();
        endOfLine();
        return new Ast.CallStatement(call);
    }

    // assignment = IDENT "=" expression NEWLINE ;
    private Ast.Assign assignment() {
        LangToken name = advance();
        consumeSymbol("=", "očekuje se '=' posle imena promenljive");
        Ast.Expr value = expressions.parse();
        endOfLine();
        return new Ast.Assign(name, value);
    }

    private void endOfLine() {
        if (checkSymbol("/")) throw error(peek(), "'/' nije podržan, koristi '//'");
        consumeKind(NEWLINE, "očekuje se kraj reda");
    }
}