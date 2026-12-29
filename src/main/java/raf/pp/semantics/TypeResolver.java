package raf.pp.semantics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import raf.pp.ast.Ast;
import raf.pp.lang.LangToken;

/** Treći prolaz: tip svakog izraza, provera pravila i povratnih putanja. */
final class TypeResolver {
    record Result(Map<Ast.Expr, Type> expressions, Map<NameResolver.Variable, Type> variables,
                  Map<Ast.FunctionCall, Ast.FunctionDeclaration> calls) {}

    private final FunctionResolver.Result functions;
    private final NameResolver.Result names;
    private final Consumer<String> report;
    // IdentityHashMap: dva čvora IntLiteral(1) su "equals", ali su različita mesta u stablu.
    private final Map<Ast.Expr, Type> expressions = new IdentityHashMap<>();
    private final Map<NameResolver.Variable, Type> variables = new HashMap<>();
    private final Map<Ast.FunctionCall, Ast.FunctionDeclaration> calls = new IdentityHashMap<>();
    private FunctionResolver.Signature current;

    TypeResolver(FunctionResolver.Result functions, NameResolver.Result names, Consumer<String> report) {
        this.functions = functions;
        this.names = names;
        this.report = report;
    }

    Result analyze(Ast.Program program) {
        for (Ast.FunctionDeclaration function : program.functions()) {
            current = functions.byFunction().get(function);
            report.accept("  ▸ " + FunctionResolver.key(function.name().lexeme(), current.parameters()));
            for (int i = 0; i < function.parameters().size(); i++) {
                declare(names.references().get(function.parameters().get(i).name()), current.parameters().get(i));
            }
            statement(function.body());
            if (current.returnType() != Type.VOID && !returns(function.body())) {
                throw new SemanticException(function.name(), "ne vraćaju sve putanje vrednost");
            }
        }
        return new Result(expressions, variables, calls);
    }

    private void statement(Ast.Stmt statement) {
        switch (statement) {
            case Ast.Block block -> block.statements().forEach(this::statement);
            case Ast.VarDeclaration declaration -> {
                Type type = Type.of(declaration.type());
                require(value(declaration.initializer(), declaration.name()), type,
                        declaration.name(), "inicijalizator");
                declare(names.references().get(declaration.name()), type);
            }
            case Ast.Assign assign -> {
                Type value = value(assign.value(), assign.name());
                NameResolver.Variable declared = names.declarations().get(assign);
                if (declared != null) declare(declared, value);       // Python: tip iz prve dodele
                else require(value, variables.get(names.references().get(assign.name())), assign.name(), "dodela");
            }
            case Ast.CallStatement call -> expression(call.call());   // ovde je void dozvoljen
            case Ast.Print print -> value(print.value(), current.function().name());
            case Ast.Return returned -> {
                LangToken keyword = returned.keyword();
                if (current.returnType() == Type.VOID) {
                    if (returned.value() != null) throw new SemanticException(keyword, "void funkcija ne vraća vrednost");
                } else {
                    if (returned.value() == null) {
                        throw new SemanticException(keyword, "očekuje se vrednost tipa " + current.returnType());
                    }
                    require(value(returned.value(), keyword), current.returnType(), keyword, "povratna vrednost");
                }
            }
            case Ast.If branch -> {
                require(value(branch.condition(), branch.keyword()), Type.BOOL, branch.keyword(), "if uslov");
                statement(branch.thenBranch());
                if (branch.elseBranch() != null) statement(branch.elseBranch());
            }
            case Ast.While loop -> {
                require(value(loop.condition(), loop.keyword()), Type.BOOL, loop.keyword(), "while uslov");
                statement(loop.body());
            }
        }
    }

    /** Izraz čija se vrednost koristi, pa ne sme biti void. */
    private Type value(Ast.Expr expression, LangToken at) {
        Type type = expression(expression);
        if (type == Type.VOID) throw new SemanticException(at, "void funkcija ne daje vrednost");
        return type;
    }

    private Type expression(Ast.Expr expression) {
        Type type = switch (expression) {
            case Ast.IntLiteral ignored -> Type.INT;
            case Ast.BoolLiteral ignored -> Type.BOOL;
            case Ast.StringLiteral ignored -> Type.STRING;
            case Ast.VarReference reference -> variables.get(names.references().get(reference.token()));
            case Ast.FunctionCall call -> call(call);
            case Ast.Unary unary -> {
                Type expected = unary.op() == Ast.Op.NEG ? Type.INT : Type.BOOL;
                require(value(unary.right(), unary.token()), expected, unary.token(), "unarni operator");
                yield expected;
            }
            case Ast.Binary binary -> binary(binary);
        };
        expressions.put(expression, type);
        return type;
    }

    private Type binary(Ast.Binary binary) {
        LangToken at = binary.token();
        Type left = value(binary.left(), at);
        Type right = value(binary.right(), at);
        Type result = switch (binary.op()) {
            case ADD, SUB, MUL, DIV, FLOORDIV -> operands(left, right, Type.INT, at, Type.INT);
            case LT, LE, GT, GE -> operands(left, right, Type.INT, at, Type.BOOL);
            case AND, OR -> operands(left, right, Type.BOOL, at, Type.BOOL);
            case EQ, NE -> {
                if (left == Type.STRING) throw new SemanticException(at, "poređenje stringova nije podržano");
                yield operands(left, right, left, at, Type.BOOL);
            }
            case NOT, NEG -> throw new IllegalStateException("Nije binarni operator: " + binary.op());
        };
        report.accept("    " + left + " " + at.lexeme() + " " + right + " → " + result);
        return result;
    }

    private Type operands(Type left, Type right, Type expected, LangToken at, Type result) {
        require(left, expected, at, "levi operand");
        require(right, expected, at, "desni operand");
        return result;
    }

    private Type call(Ast.FunctionCall call) {
        List<Type> arguments = new ArrayList<>();
        for (Ast.Expr argument : call.arguments()) arguments.add(value(argument, call.name()));
        String key = FunctionResolver.key(call.name().lexeme(), arguments);
        FunctionResolver.Signature target = functions.table().get(key);
        if (target == null) throw new SemanticException(call.name(), "ne postoji funkcija " + key);
        calls.put(call, target.function());
        report.accept("    poziv " + key + " → " + target.returnType() + " [" + target.function().lang().tag() + "]");
        return target.returnType();
    }

    private void declare(NameResolver.Variable variable, Type type) {
        variables.put(variable, type);
        report.accept("    " + variable.name().lexeme() + ": " + type);
    }

    /** Petlja ne garantuje povratak jer može da se ne izvrši nijednom. */
    private static boolean returns(Ast.Stmt statement) {
        return switch (statement) {
            case Ast.Return ignored -> true;
            case Ast.Block block -> block.statements().stream().anyMatch(TypeResolver::returns);
            case Ast.If branch -> branch.elseBranch() != null
                    && returns(branch.thenBranch()) && returns(branch.elseBranch());
            default -> false;
        };
    }

    private static void require(Type actual, Type expected, LangToken at, String context) {
        if (actual != expected) {
            throw new SemanticException(at, context + ": očekuje se " + expected + ", dobijen " + actual);
        }
    }
}