package raf.pp.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import raf.pp.ast.Ast;
import raf.pp.ast.Ast.Op;
import raf.pp.lang.LangToken;

import static raf.pp.lang.LangToken.Kind.*;

/**
 * Izrazi za sve jezike (kompozicija). Jezik daje samo tabelu operatora;
 * tokene i dalje drži parser koji nas je napravio, pa je pozicija zajednička.
 */
final class ExpressionParser {
    private final ParserBase p;
    private final List<Map<String, Op>> levels;   // od najslabijeg ka najjačem vezivanju
    private final Map<String, Op> unary;
    private int comparisonLevel = -1;

    void pythonRules(int comparisonLevel) { this.comparisonLevel = comparisonLevel; }

    ExpressionParser(ParserBase parser, List<Map<String, Op>> levels, Map<String, Op> unary) {
        this.p = parser;
        this.levels = levels;
        this.unary = unary;
    }

    Ast.Expr parse() { return binary(0); }

    // binary(i) = binary(i+1) { op_i binary(i+1) } ;   posle poslednjeg nivoa dolazi unary
    private Ast.Expr binary(int level) {
        if (level == levels.size()) return unary();
        if (level == comparisonLevel && p.checkKeyword("not")) {
            LangToken op = p.advance();
            return new Ast.Unary(Op.NOT, op, binary(level));
        }
        Map<String, Op> operators = levels.get(level);
        Ast.Expr left = binary(level + 1);
        while (isOperator(operators)) {
            LangToken op = p.advance();
            left = new Ast.Binary(left, operators.get(op.lexeme()), op, binary(level + 1));
            if (level == comparisonLevel && isOperator(operators)) {
                throw p.error(p.peek(), "ulančana poređenja (a < b < c) nisu podržana");
            }
        }
        return left;
    }

    private Ast.Expr unary() {
        if (isOperator(unary)) {
            LangToken op = p.advance();
            return new Ast.Unary(unary.get(op.lexeme()), op, unary());
        }
        return primary();
    }

    /** KEYWORD je tu zbog Pythona (and, or). */
    private boolean isOperator(Map<String, Op> operators) {
        LangToken token = p.peek();
        return (token.kind() == OPERATOR || token.kind() == KEYWORD) && operators.containsKey(token.lexeme());
    }

    private Ast.Expr primary() {
        if (p.matchKind(INT_LITERAL)) return new Ast.IntLiteral(Literals.intValue(p.previous()));
        if (p.checkKind(STRING_LITERAL)) {
            String s = p.peek().lexeme();
            boolean prefixed = !s.startsWith("\"") && !s.startsWith("'");   // f"", r"", b""
            if (prefixed || s.startsWith("\"\"\"") || s.startsWith("'''")) {
                throw p.error(p.peek(), "podržan je samo običan string literal");
            }
            return new Ast.StringLiteral(Literals.stringValue(p.advance()));
        }
        if (p.matchKind(BOOL_LITERAL)) {
            return new Ast.BoolLiteral(p.previous().lexeme().equalsIgnoreCase("true"));   // true i True
        }
        if (p.checkKind(FLOAT_LITERAL) || p.checkKind(CHAR_LITERAL) || p.checkKind(NULL_LITERAL)) {
            throw p.error(p.peek(), "ovaj tip literala nije podržan u podskupu jezika");
        }
        if (p.checkKind(IDENT) && p.checkNextSymbol("(")) return call();
        if (p.matchKind(IDENT)) return new Ast.VarReference(p.previous());
        if (p.matchSymbol("(")) {
            Ast.Expr inner = parse();
            p.consumeSymbol(")", "očekuje se ')' posle izraza");
            return inner;
        }
        throw p.error(p.peek(), "očekuje se izraz");
    }

    // functionCall = IDENT "(" [ expression { "," expression } ] ")" ;
    Ast.FunctionCall call() {
        LangToken name = p.consumeKind(IDENT, "očekuje se ime funkcije");
        p.consumeSymbol("(", "očekuje se '(' posle imena funkcije");
        List<Ast.Expr> arguments = new ArrayList<>();
        if (!p.checkSymbol(")")) {
            do { arguments.add(parse()); }
            while (p.matchSymbol(","));
        }
        p.consumeSymbol(")", "očekuje se ')' posle argumenata");
        return new Ast.FunctionCall(name, arguments);
    }
}