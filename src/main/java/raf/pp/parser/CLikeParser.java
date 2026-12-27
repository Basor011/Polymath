package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import raf.pp.ast.Ast;
import raf.pp.ast.Ast.Op;
import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.*;

/** Zajedničko za C i Javu (nasleđivanje): funkcije, naredbe i blokovi. Razlike su apstraktne metode. */
abstract class CLikeParser extends ParserBase {
    private final Lang lang;
    private final ExpressionParser expressions;

    protected CLikeParser(List<LangToken> tokens, Lang lang) {
        super(tokens);
        this.lang = lang;
        this.expressions = new ExpressionParser(this, List.of(
                Map.of("||", Op.OR),
                Map.of("&&", Op.AND),
                Map.of("==", Op.EQ, "!=", Op.NE),
                Map.of("<", Op.LT, "<=", Op.LE, ">", Op.GT, ">=", Op.GE),
                Map.of("+", Op.ADD, "-", Op.SUB),
                Map.of("*", Op.MUL, "/", Op.DIV)),
                Map.of("-", Op.NEG, "!", Op.NOT));
    }

    public abstract Ast.Program parse();

    /** Da li tekući token počinje tip (bez void)? */
    protected abstract boolean checkType();
    protected abstract boolean checkPrint();
    protected abstract void consumePrintName();
    /** Potroši posebnu listu parametara (C: "void", Java: "String[] args"); false ako je nema. */
    protected abstract boolean skipSpecialParameters(LangToken functionName);

    // functionDecl = type IDENT "(" [ "void" | parameter { "," parameter } ] ")" block ;
    protected Ast.FunctionDeclaration functionDecl() {
        LangToken returnType = type(true);
        LangToken name = consumeKind(IDENT, "očekuje se ime funkcije");
        consumeSymbol("(", "očekuje se '(' posle imena funkcije");
        List<Ast.Parameter> parameters = new ArrayList<>();
        if (!skipSpecialParameters(name) && !checkSymbol(")")) {
            do { parameters.add(parameter()); }
            while (matchSymbol(","));
        }
        consumeSymbol(")", "očekuje se ')' posle parametara");
        return new Ast.FunctionDeclaration(lang, returnType, name, parameters, block());
    }

    // parameter    = type IDENT ;
    private Ast.Parameter parameter() {
        LangToken type = type(false);
        LangToken name = consumeKind(IDENT, "očekuje se ime parametra");
        return new Ast.Parameter(type, name);
    }

    // type         = tip jezika | "void" (void samo kao povratni tip) ;
    private LangToken type(boolean allowVoid) {
        if (checkType() || allowVoid && checkKeyword("void")) return advance();
        throw error(peek(), "očekuje se tip");
    }

    // statement    = declaration | printStmt | callStmt | assignment | returnStmt | ifStmt | whileStmt | block ;
    private Ast.Stmt statement() {
        if (checkType()) return declaration();
        if (checkPrint()) return printStmt();
        if (checkKind(IDENT) && checkNextSymbol("(")) return callStmt();
        if (checkKind(IDENT)) return assignment();
        if (checkKeyword("return")) return returnStmt();
        if (checkKeyword("if")) return ifStmt();
        if (checkKeyword("while")) return whileStmt();
        if (checkSymbol("{")) return block();
        throw error(peek(), "očekuje se naredba");
    }

    // declaration  = type IDENT "=" expression ";" ;
    private Ast.VarDeclaration declaration() {
        LangToken type = type(false);
        LangToken name = consumeKind(IDENT, "očekuje se ime promenljive");
        consumeSymbol("=", "deklaracija mora da ima početnu vrednost ('=')");
        Ast.Expr initializer = expressions.parse();
        consumeSymbol(";", "očekuje se ';' posle deklaracije");
        return new Ast.VarDeclaration(type, name, initializer);
    }

    // assignment   = IDENT "=" expression ";" ;
    private Ast.Assign assignment() {
        LangToken name = consumeKind(IDENT, "očekuje se ime promenljive");
        consumeSymbol("=", "očekuje se '=' posle imena promenljive");
        Ast.Expr value = expressions.parse();
        consumeSymbol(";", "očekuje se ';' posle dodele");
        return new Ast.Assign(name, value);
    }

    // callStmt     = functionCall ";" ;
    private Ast.CallStatement callStmt() {
        Ast.FunctionCall call = expressions.call();
        consumeSymbol(";", "očekuje se ';' posle poziva funkcije");
        return new Ast.CallStatement(call);
    }

    // printStmt    = printName "(" expression ")" ";" ;
    private Ast.Print printStmt() {
        consumePrintName();
        consumeSymbol("(", "očekuje se '(' posle print");
        Ast.Expr value = expressions.parse();
        consumeSymbol(")", "očekuje se ')' posle print izraza");
        consumeSymbol(";", "očekuje se ';' posle print naredbe");
        return new Ast.Print(value);
    }

    // returnStmt   = "return" [ expression ] ";" ;
    private Ast.Return returnStmt() {
        LangToken keyword = consumeKeyword("return", "očekuje se 'return'");
        Ast.Expr value = checkSymbol(";") ? null : expressions.parse();
        consumeSymbol(";", "očekuje se ';' posle return");
        return new Ast.Return(keyword, value);
    }

    // ifStmt       = "if" "(" expression ")" statement [ "else" statement ] ;
    private Ast.If ifStmt() {
        LangToken keyword = consumeKeyword("if", "očekuje se 'if'");
        consumeSymbol("(", "očekuje se '(' posle if");
        Ast.Expr condition = expressions.parse();
        consumeSymbol(")", "očekuje se ')' posle if uslova");
        Ast.Stmt thenBranch = statement();
        Ast.Stmt elseBranch = matchKeyword("else") ? statement() : null;
        return new Ast.If(keyword, condition, thenBranch, elseBranch);
    }

    // whileStmt    = "while" "(" expression ")" statement ;   (telo bez { } se pakuje u Block)
    private Ast.While whileStmt() {
        LangToken keyword = consumeKeyword("while", "očekuje se 'while'");
        consumeSymbol("(", "očekuje se '(' posle while");
        Ast.Expr condition = expressions.parse();
        consumeSymbol(")", "očekuje se ')' posle while uslova");
        Ast.Stmt body = statement();
        Ast.Block block = body instanceof Ast.Block b ? b : new Ast.Block(List.of(body));
        return new Ast.While(keyword, condition, block);
    }

    // block        = "{" { statement } "}" ;
    private Ast.Block block() {
        consumeSymbol("{", "očekuje se '{' na početku bloka");
        List<Ast.Stmt> statements = new ArrayList<>();
        while (!checkSymbol("}") && !atEnd()) statements.add(statement());
        consumeSymbol("}", "očekuje se '}' na kraju bloka");
        return new Ast.Block(statements);
    }
}