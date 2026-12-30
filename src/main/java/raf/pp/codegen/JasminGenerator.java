package raf.pp.codegen;

import java.util.HashMap;
import java.util.Map;

import raf.pp.ast.Ast;
import raf.pp.ast.Ast.Op;
import raf.pp.lang.LangToken;
import raf.pp.semantics.Analysis;
import raf.pp.semantics.Type;

/**
 * Od proverenog AST-a pravi Jasmin kod (tekstualni JVM bytecode). Sve funkcije iz sva tri jezika
 * postaju statičke metode jedne klase. Generator ne proverava greške: to je već uradila semantika.
 */
public final class JasminGenerator {
    public static final String CLASS_NAME = "Program";

    private final Analysis analysis;

    // Stanje metode koja se trenutno generiše.
    private final Map<Object, Integer> slots = new HashMap<>();   // promenljiva → lokalni slot
    private StringBuilder body;
    private int instructions;
    private int labels;

    public JasminGenerator(Analysis analysis) { this.analysis = analysis; }

    public String generate() {
        StringBuilder out = new StringBuilder(".class public " + CLASS_NAME + "\n.super java/lang/Object\n\n");
        Ast.FunctionDeclaration main = null;
        for (Ast.FunctionDeclaration function : analysis.program().functions()) {
            out.append(method(function));
            if (function.name().lexeme().equals("main")) main = function;
        }
        return out.append(entryPoint(main)).toString();
    }

    private String method(Ast.FunctionDeclaration function) {
        slots.clear();
        body = new StringBuilder();
        instructions = 0;
        labels = 0;
        for (Ast.Parameter parameter : function.parameters()) slot(parameter.name());   // slotovi 0..n-1
        boolean returned = statement(function.body());
        if (!returned) emit("return");            // moguće samo u void funkciji (semantika to garantuje)
        // Svaka instrukcija doda najviše jednu vrednost na stek, pa je njihov broj sigurna gornja granica.
        return ".method public static " + function.name().lexeme() + descriptor(function) + "\n"
                + "    .limit stack " + Math.min(instructions, 65535) + "\n"
                + "    .limit locals " + slots.size() + "\n"
                + body + ".end method\n\n";
    }

    /** JVM počinje od main(String[]), koji poziva našu main funkciju. */
    private String entryPoint(Ast.FunctionDeclaration main) {
        String pop = analysis.returnType(main) == Type.VOID ? "" : "    pop\n";
        return ".method public static main([Ljava/lang/String;)V\n"
                + "    .limit stack 1\n    .limit locals 1\n"
                + "    invokestatic " + CLASS_NAME + "/main" + descriptor(main) + "\n"
                + pop + "    return\n.end method\n";
    }

    // ---------- naredbe: vraćaju true ako se posle njih izvršavanje ne nastavlja (return) ----------

    private boolean statement(Ast.Stmt statement) {
        switch (statement) {
            case Ast.Block block -> {
                for (Ast.Stmt inner : block.statements()) {
                    if (statement(inner)) return true;    // kod posle return-a je nedostižan
                }
            }
            case Ast.VarDeclaration declaration -> store(declaration.name(), declaration.initializer());
            // Obuhvata i Python deklaraciju: slot se pravi pri prvom susretu sa promenljivom.
            case Ast.Assign assign -> store(assign.name(), assign.value());
            case Ast.CallStatement call -> {
                expression(call.call());
                if (analysis.typeOf(call.call()) != Type.VOID) emit("pop");   // rezultat se ne koristi
            }
            case Ast.Print print -> {
                emit("getstatic java/lang/System/out Ljava/io/PrintStream;");
                expression(print.value());
                emit("invokevirtual java/io/PrintStream/println("
                        + descriptor(analysis.typeOf(print.value())) + ")V");
            }
            case Ast.Return returned -> {
                if (returned.value() == null) {
                    emit("return");
                } else {
                    expression(returned.value());
                    emit(analysis.typeOf(returned.value()) == Type.STRING ? "areturn" : "ireturn");
                }
                return true;
            }
            case Ast.If branch -> { return ifStatement(branch); }
            case Ast.While loop -> whileStatement(loop);
        }
        return false;
    }

    private boolean ifStatement(Ast.If branch) {
        String otherwise = newLabel();
        expression(branch.condition());
        emit("ifeq " + otherwise);                   // 0 = netačno
        boolean thenReturns = statement(branch.thenBranch());
        if (branch.elseBranch() == null) {
            label(otherwise);
            return false;
        }
        String end = newLabel();
        if (!thenReturns) emit("goto " + end);
        label(otherwise);
        boolean elseReturns = statement(branch.elseBranch());
        if (!thenReturns) label(end);
        return thenReturns && elseReturns;
    }

    private void whileStatement(Ast.While loop) {
        String start = newLabel();
        String end = newLabel();
        label(start);
        expression(loop.condition());
        emit("ifeq " + end);
        if (!statement(loop.body())) emit("goto " + start);
        label(end);
    }

    // ---------- izrazi: svaki ostavlja tačno jednu vrednost na steku (osim void poziva) ----------

    private void expression(Ast.Expr expression) {
        switch (expression) {
            case Ast.IntLiteral number -> emit("ldc " + number.value());
            case Ast.BoolLiteral bool -> emit(bool.value() ? "iconst_1" : "iconst_0");
            case Ast.StringLiteral string -> emit("ldc " + quote(string.value()));
            case Ast.VarReference reference -> {
                Type type = analysis.variableType(reference.token());
                emit((type == Type.STRING ? "aload " : "iload ") + slot(reference.token()));
            }
            case Ast.FunctionCall call -> {
                call.arguments().forEach(this::expression);
                Ast.FunctionDeclaration target = analysis.target(call);
                emit("invokestatic " + CLASS_NAME + "/" + target.name().lexeme() + descriptor(target));
            }
            case Ast.Unary unary -> {
                expression(unary.right());
                if (unary.op() == Op.NEG) {
                    emit("ineg");
                } else {
                    emit("iconst_1");
                    emit("ixor");                    // 0↔1
                }
            }
            case Ast.Binary binary -> binary(binary);
        }
    }

    private void binary(Ast.Binary binary) {
        if (binary.op() == Op.AND || binary.op() == Op.OR) {
            shortCircuit(binary);
            return;
        }
        expression(binary.left());
        expression(binary.right());
        switch (binary.op()) {
            case ADD -> emit("iadd");
            case SUB -> emit("isub");
            case MUL -> emit("imul");
            case DIV -> emit("idiv");
            // Python // zaokružuje naniže (-7 // 2 = -4), a idiv ka nuli (-3).
            case FLOORDIV -> emit("invokestatic java/lang/Math/floorDiv(II)I");
            case LT -> comparison("if_icmplt");
            case LE -> comparison("if_icmple");
            case GT -> comparison("if_icmpgt");
            case GE -> comparison("if_icmpge");
            case EQ -> comparison("if_icmpeq");
            case NE -> comparison("if_icmpne");
            case AND, OR, NOT, NEG -> throw new IllegalStateException("Neočekivan operator: " + binary.op());
        }
    }

    /** Dve vrednosti sa steka pretvara u 1 ili 0. */
    private void comparison(String jump) {
        String yes = newLabel();
        String end = newLabel();
        emit(jump + " " + yes);
        emit("iconst_0");
        emit("goto " + end);
        label(yes);
        emit("iconst_1");
        label(end);
    }

    /** Desni operand se ne računa ako levi već određuje rezultat. */
    private void shortCircuit(Ast.Binary binary) {
        String end = newLabel();
        expression(binary.left());
        emit("dup");                                 // kopija ostaje kao rezultat ako preskočimo
        emit((binary.op() == Op.AND ? "ifeq " : "ifne ") + end);
        emit("pop");
        expression(binary.right());
        label(end);
    }

    // ---------- pomoćne metode ----------

    private void store(LangToken name, Ast.Expr value) {
        expression(value);                           // prvo vrednost, pa upis u slot
        Type type = analysis.variableType(name);
        emit((type == Type.STRING ? "astore " : "istore ") + slot(name));
    }

    private int slot(LangToken token) {
        return slots.computeIfAbsent(analysis.variable(token), key -> slots.size());
    }

    private String descriptor(Ast.FunctionDeclaration function) {
        StringBuilder out = new StringBuilder("(");
        for (Type type : analysis.parameterTypes(function)) out.append(descriptor(type));
        return out.append(')').append(descriptor(analysis.returnType(function))).toString();
    }

    private static String descriptor(Type type) {
        return switch (type) {
            case INT -> "I";
            case BOOL -> "Z";
            case STRING -> "Ljava/lang/String;";
            case VOID -> "V";
        };
    }

    private static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\t' -> out.append("\\t");
                case '\r' -> out.append("\\r");
                default -> {
                    if (c >= 32 && c < 127) out.append(c);
                    else out.append(String.format("\\u%04x", (int) c));
                }
            }
        }
        return out.append('"').toString();
    }

    private String newLabel() { return "L" + labels++; }

    private void emit(String instruction) {
        body.append("    ").append(instruction).append('\n');
        instructions++;
    }

    private void label(String name) { body.append(name).append(":\n"); }
}