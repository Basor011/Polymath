package raf.pp.ast;
import java.util.List;

import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

public final class Ast {
    private Ast() {}

    public enum Op { ADD, SUB, MUL, DIV, FLOORDIV, LT, LE, GT, GE, EQ, NE, AND, OR, NOT, NEG }

    public record Program(List<FunctionDeclaration> functions) {
        public Program { functions = List.copyOf(functions); }
    }
    public record FunctionDeclaration(Lang lang, LangToken returnType, LangToken name,
                                      List<Parameter> parameters, Block body) {
        public FunctionDeclaration { parameters = List.copyOf(parameters); }
    }
    public record Parameter(LangToken type, LangToken name) {}

    public sealed interface Stmt permits Block, VarDeclaration, Assign, CallStatement,
            Print, Return, If, While {}
    public record Block(List<Stmt> statements) implements Stmt {
        public Block { statements = List.copyOf(statements); }
    }
    public record VarDeclaration(LangToken type, LangToken name, Expr initializer) implements Stmt {}
    public record Assign(LangToken name, Expr value) implements Stmt {}
    public record CallStatement(FunctionCall call) implements Stmt {}
    public record Print(Expr value) implements Stmt {}
    public record Return(LangToken keyword, Expr value) implements Stmt {}
    public record If(LangToken keyword, Expr condition, Stmt thenBranch, Stmt elseBranch) implements Stmt {}
    public record While(LangToken keyword, Expr condition, Block body) implements Stmt {}

    public sealed interface Expr permits IntLiteral, BoolLiteral, StringLiteral, VarReference,
            FunctionCall, Unary, Binary {}
    public record IntLiteral(int value) implements Expr {}
    public record BoolLiteral(boolean value) implements Expr {}
    public record StringLiteral(String value) implements Expr {}
    public record VarReference(LangToken token) implements Expr {}
    public record FunctionCall(LangToken name, List<Expr> arguments) implements Expr {
        public FunctionCall { arguments = List.copyOf(arguments); }
    }
    public record Unary(Op op, LangToken token, Expr right) implements Expr {}
    public record Binary(Expr left, Op op, LangToken token, Expr right) implements Expr {}

    private static String typeName(LangToken type) { return type == null ? "?" : type.lexeme(); }
    public static String format(Program program) {
        StringBuilder out = new StringBuilder("Program\n");
        for (FunctionDeclaration function : program.functions()) {
            StringBuilder header = new StringBuilder("Function [")
                    .append(function.lang().tag()).append("] ")
                    .append(typeName(function.returnType())).append(' ')
                    .append(function.name().lexeme()).append('(');
            for (int i = 0; i < function.parameters().size(); i++) {
                if (i > 0) header.append(", ");
                Parameter parameter = function.parameters().get(i);
                header.append(typeName(parameter.type())).append(' ')
                        .append(parameter.name().lexeme());
            }
            line(out, 1, header.append(')').toString());
            formatBlock(function.body(), out, 2);
        }
        return out.toString();
    }

    private static void formatBlock(Block block, StringBuilder out, int depth) {
        line(out, depth, "Block");
        for (Stmt stmt : block.statements()) formatStmt(stmt, out, depth + 1);
    }

    private static void formatStmt(Stmt stmt, StringBuilder out, int depth) {
        switch (stmt) {
            case Block block -> formatBlock(block, out, depth);
            case VarDeclaration decl -> {
                line(out, depth, "VarDeclaration " + decl.type().lexeme() + " " + decl.name().lexeme());
                formatExpr(decl.initializer(), out, depth + 1);
            }
            case Assign assign -> {
                line(out, depth, "Assign " + assign.name().lexeme());
                formatExpr(assign.value(), out, depth + 1);
            }
            case CallStatement call -> {
                line(out, depth, "CallStatement");
                formatExpr(call.call(), out, depth + 1);
            }
            case Print print -> {
                line(out, depth, "Print");
                formatExpr(print.value(), out, depth + 1);
            }
            case Return returned -> {
                line(out, depth, "Return");
                if (returned.value() != null) formatExpr(returned.value(), out, depth + 1);
            }
            case If branch -> {
                line(out, depth, "If");
                formatExpr(branch.condition(), out, depth + 1);
                line(out, depth + 1, "Then");
                formatStmt(branch.thenBranch(), out, depth + 2);
                if (branch.elseBranch() != null) {
                    line(out, depth + 1, "Else");
                    formatStmt(branch.elseBranch(), out, depth + 2);
                }
            }
            case While loop -> {
                line(out, depth, "While");
                formatExpr(loop.condition(), out, depth + 1);
                formatBlock(loop.body(), out, depth + 1);
            }
        }
    }

    private static void formatExpr(Expr expr, StringBuilder out, int depth) {
        switch (expr) {
            case IntLiteral number -> line(out, depth, "IntLiteral " + number.value());
            case BoolLiteral bool -> line(out, depth, "BoolLiteral " + bool.value());
            case StringLiteral string -> line(out, depth, "StringLiteral \"" + string.value() + "\"");
            case VarReference variable -> line(out, depth, "VarReference " + variable.token().lexeme());
            case FunctionCall call -> {
                line(out, depth, "FunctionCall " + call.name().lexeme());
                for (Expr argument : call.arguments()) formatExpr(argument, out, depth + 1);
            }
            case Unary unary -> {
                line(out, depth, "Unary " + unary.op);
                formatExpr(unary.right(), out, depth + 1);
            }
            case Binary binary -> {
                line(out, depth, "Binary " + binary.op);
                formatExpr(binary.left(), out, depth + 1);
                formatExpr(binary.right(), out, depth + 1);
            }
        }
    }

    private static void line(StringBuilder out, int depth, String text) {
        out.append("  ".repeat(depth)).append(text).append('\n');
    }
}
