package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import raf.pp.ast.Ast;
import raf.pp.ast.Ast.Op;
import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.*;

/** Rekurzivni spust za podskup C-a: svako pravilo gramatike ima svoju metodu. */
public final class CParser extends ParserBase {
    private static final Map<String, Op> OPERATORS = Map.ofEntries(
            Map.entry("||", Op.OR), Map.entry("&&", Op.AND),
            Map.entry("==", Op.EQ), Map.entry("!=", Op.NE),
            Map.entry("<", Op.LT), Map.entry("<=", Op.LE),
            Map.entry(">", Op.GT), Map.entry(">=", Op.GE),
            Map.entry("+", Op.ADD), Map.entry("-", Op.SUB),
            Map.entry("*", Op.MUL), Map.entry("/", Op.DIV));

    public CParser(List<LangToken> tokens) { super(tokens); }

    // program      = { functionDecl } EOF ;            (#direktive se preskaču)
    public Ast.Program parse() {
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

    // functionDecl = type IDENT "(" [ "void" | parameter { "," parameter } ] ")" block ;
    private Ast.FunctionDeclaration functionDecl() {
        LangToken returnType = type(true);
        LangToken name = consumeKind(IDENT, "očekuje se ime funkcije");
        consumeSymbol("(", "očekuje se '(' posle imena funkcije");
        List<Ast.Parameter> parameters = new ArrayList<>();
        if (checkKeyword("void") && checkNextSymbol(")")) {
            advance();                                   // int f(void)
        } else if (!checkSymbol(")")) {
            do { parameters.add(parameter()); }
            while (matchSymbol(","));
        }
        consumeSymbol(")", "očekuje se ')' posle parametara");
        return new Ast.FunctionDeclaration(Lang.C, returnType, name, parameters, block());
    }

    // parameter    = type IDENT ;
    private Ast.Parameter parameter() {
        LangToken type = type(false);
        LangToken name = consumeKind(IDENT, "očekuje se ime parametra");
        return new Ast.Parameter(type, name);
    }

    // type         = "int" | "bool" | "string" | "void" (void samo kao povratni tip) ;
    private LangToken type(boolean allowVoid) {
        if (matchKeyword("int", "bool", "string") || allowVoid && matchKeyword("void")) return previous();
        throw error(peek(), "očekuje se tip");
    }

    // statement    = declaration | printStmt | callStmt | assignment | returnStmt | ifStmt | whileStmt | block ;
    private Ast.Stmt statement() {
        if (checkKeyword("int", "bool", "string")) return declaration();
        if (checkKeyword("print") || checkPrintf()) return printStmt();
        if (checkKind(IDENT) && checkNextSymbol("(")) return callStmt();
        if (checkKind(IDENT)) return assignment();
        if (checkKeyword("return")) return returnStmt();
        if (checkKeyword("if")) return ifStmt();
        if (checkKeyword("while")) return whileStmt();
        if (checkSymbol("{")) return block();
        throw error(peek(), "očekuje se naredba");
    }

    private boolean checkPrintf() {
        return checkKind(IDENT) && peek().lexeme().equals("printf") && checkNextSymbol("(");
    }

    // declaration  = type IDENT "=" expression ";" ;
    private Ast.VarDeclaration declaration() {
        LangToken type = type(false);
        LangToken name = consumeKind(IDENT, "očekuje se ime promenljive");
        consumeSymbol("=", "deklaracija mora da ima početnu vrednost ('=')");
        Ast.Expr initializer = expression();
        consumeSymbol(";", "očekuje se ';' posle deklaracije");
        return new Ast.VarDeclaration(type, name, initializer);
    }

    // assignment   = IDENT "=" expression ";" ;
    private Ast.Assign assignment() {
        LangToken name = consumeKind(IDENT, "očekuje se ime promenljive");
        consumeSymbol("=", "očekuje se '=' posle imena promenljive");
        Ast.Expr value = expression();
        consumeSymbol(";", "očekuje se ';' posle dodele");
        return new Ast.Assign(name, value);
    }

    // callStmt     = functionCall ";" ;
    private Ast.CallStatement callStmt() {
        Ast.FunctionCall call = functionCall();
        consumeSymbol(";", "očekuje se ';' posle poziva funkcije");
        return new Ast.CallStatement(call);
    }

    // printStmt    = ( "print" | "printf" ) "(" expression ")" ";" ;
    private Ast.Print printStmt() {
        advance();                                       // print ili printf, već proveren u statement()
        consumeSymbol("(", "očekuje se '(' posle print");
        Ast.Expr value = expression();
        consumeSymbol(")", "očekuje se ')' posle print izraza");
        consumeSymbol(";", "očekuje se ';' posle print naredbe");
        return new Ast.Print(value);
    }

    // returnStmt   = "return" [ expression ] ";" ;
    private Ast.Return returnStmt() {
        LangToken keyword = consumeKeyword("return", "očekuje se 'return'");
        Ast.Expr value = checkSymbol(";") ? null : expression();
        consumeSymbol(";", "očekuje se ';' posle return");
        return new Ast.Return(keyword, value);
    }

    // ifStmt       = "if" "(" expression ")" statement [ "else" statement ] ;
    private Ast.If ifStmt() {
        LangToken keyword = consumeKeyword("if", "očekuje se 'if'");
        consumeSymbol("(", "očekuje se '(' posle if");
        Ast.Expr condition = expression();
        consumeSymbol(")", "očekuje se ')' posle if uslova");
        Ast.Stmt thenBranch = statement();
        Ast.Stmt elseBranch = matchKeyword("else") ? statement() : null;
        return new Ast.If(keyword, condition, thenBranch, elseBranch);
    }

    // whileStmt    = "while" "(" expression ")" statement ;   (telo bez { } se pakuje u Block)
    private Ast.While whileStmt() {
        LangToken keyword = consumeKeyword("while", "očekuje se 'while'");
        consumeSymbol("(", "očekuje se '(' posle while");
        Ast.Expr condition = expression();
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

    // functionCall = IDENT "(" [ expression { "," expression } ] ")" ;
    private Ast.FunctionCall functionCall() {
        LangToken name = consumeKind(IDENT, "očekuje se ime funkcije");
        consumeSymbol("(", "očekuje se '(' posle imena funkcije");
        List<Ast.Expr> arguments = new ArrayList<>();
        if (!checkSymbol(")")) {
            do { arguments.add(expression()); }
            while (matchSymbol(","));
        }
        consumeSymbol(")", "očekuje se ')' posle argumenata");
        return new Ast.FunctionCall(name, arguments);
    }

    // ---------------- izrazi: od najslabijeg ka najjačem vezivanju ----------------

    // expression   = or ;
    private Ast.Expr expression() { return or(); }

    // or           = and { "||" and } ;
    private Ast.Expr or() {
        Ast.Expr left = and();
        while (matchSymbol("||")) {
            LangToken op = previous();
            left = new Ast.Binary(left, OPERATORS.get(op.lexeme()), op, and());
        }
        return left;
    }

    // and          = equality { "&&" equality } ;
    private Ast.Expr and() {
        Ast.Expr left = equality();
        while (matchSymbol("&&")) {
            LangToken op = previous();
            left = new Ast.Binary(left, OPERATORS.get(op.lexeme()), op, equality());
        }
        return left;
    }

    // equality     = comparison { ("==" | "!=") comparison } ;
    private Ast.Expr equality() {
        Ast.Expr left = comparison();
        while (matchSymbol("==", "!=")) {
            LangToken op = previous();
            left = new Ast.Binary(left, OPERATORS.get(op.lexeme()), op, comparison());
        }
        return left;
    }

    // comparison   = term { ("<" | "<=" | ">" | ">=") term } ;
    private Ast.Expr comparison() {
        Ast.Expr left = term();
        while (matchSymbol("<", "<=", ">", ">=")) {
            LangToken op = previous();
            left = new Ast.Binary(left, OPERATORS.get(op.lexeme()), op, term());
        }
        return left;
    }

    // term         = factor { ("+" | "-") factor } ;
    private Ast.Expr term() {
        Ast.Expr left = factor();
        while (matchSymbol("+", "-")) {
            LangToken op = previous();
            left = new Ast.Binary(left, OPERATORS.get(op.lexeme()), op, factor());
        }
        return left;
    }

    // factor       = unary { ("*" | "/") unary } ;
    private Ast.Expr factor() {
        Ast.Expr left = unary();
        while (matchSymbol("*", "/")) {
            LangToken op = previous();
            left = new Ast.Binary(left, OPERATORS.get(op.lexeme()), op, unary());
        }
        return left;
    }

    // unary        = ("-" | "!") unary | primary ;
    private Ast.Expr unary() {
        if (matchSymbol("-", "!")) {
            LangToken op = previous();
            return new Ast.Unary(op.lexeme().equals("-") ? Op.NEG : Op.NOT, op, unary());
        }
        return primary();
    }

    // primary      = INT | STRING | "true" | "false" | functionCall | IDENT | "(" expression ")" ;
    private Ast.Expr primary() {
        if (matchKind(INT_LITERAL)) return new Ast.IntLiteral(Literals.intValue(previous()));
        if (matchKind(STRING_LITERAL)) return new Ast.StringLiteral(Literals.stringValue(previous()));
        if (matchKind(BOOL_LITERAL)) return new Ast.BoolLiteral(previous().lexeme().equals("true"));
        if (checkKind(FLOAT_LITERAL) || checkKind(CHAR_LITERAL)) {
            throw error(peek(), "ovaj tip literala nije podržan u podskupu jezika");
        }
        if (checkKind(IDENT) && checkNextSymbol("(")) return functionCall();
        if (matchKind(IDENT)) return new Ast.VarReference(previous());
        if (matchSymbol("(")) {
            Ast.Expr expr = expression();
            consumeSymbol(")", "očekuje se ')' posle izraza");
            return expr;
        }
        throw error(peek(), "očekuje se izraz");
    }
}