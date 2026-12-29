package raf.pp.semantics;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import raf.pp.ast.Ast;
import raf.pp.lang.Lang;

/** Prvi prolaz: jedna globalna tabela funkcija za sva tri jezika. */
final class FunctionResolver {
    record Signature(Ast.FunctionDeclaration function, List<Type> parameters, Type returnType) {}

    record Result(Map<String, Signature> table, Map<Ast.FunctionDeclaration, Signature> byFunction) {}

    private final Consumer<String> report;

    FunctionResolver(Consumer<String> report) { this.report = report; }

    /** Ključ tabele, npr. "add(int, int)". Povratni tip nije deo potpisa. */
    static String key(String name, List<Type> parameters) {
        return name + "(" + String.join(", ", parameters.stream().map(Type::toString).toList()) + ")";
    }

    Result analyze(Ast.Program program) {
        Map<String, Signature> table = new LinkedHashMap<>();
        Map<Ast.FunctionDeclaration, Signature> byFunction = new IdentityHashMap<>();
        Signature main = null;
        for (Ast.FunctionDeclaration function : program.functions()) {
            List<Type> parameters = new ArrayList<>();
            for (Ast.Parameter parameter : function.parameters()) {
                // Python parametar bez anotacije je int.
                Type type = parameter.type() == null ? Type.INT : Type.of(parameter.type());
                if (type == Type.VOID) throw new SemanticException(parameter.name(), "parametar ne može biti void");
                parameters.add(type);
            }
            Signature signature = new Signature(function, List.copyOf(parameters), returnType(function));
            String name = function.name().lexeme();
            String key = key(name, parameters);
            Signature previous = table.putIfAbsent(key, signature);
            if (previous != null) {
                throw new SemanticException(function.name(), "funkcija " + key + " je već definisana (prvi put "
                        + previous.function().name().line() + ":" + previous.function().name().column() + ")");
            }
            byFunction.put(function, signature);
            report.accept("  " + key + " → " + signature.returnType() + " [" + function.lang().tag() + "]");

            if (name.equals("main")) {
                if (main != null) throw new SemanticException(function.name(), "program sme da ima samo jednu main funkciju");
                main = signature;
            }
        }
        if (main == null) throw new SemanticException("nedostaje main funkcija");
        if (!main.parameters().isEmpty() || main.returnType() != Type.INT && main.returnType() != Type.VOID) {
            throw new SemanticException(main.function().name(), "main nema parametre i vraća int ili ništa");
        }
        return new Result(table, byFunction);
    }

    /** Python bez "->": int ako negde postoji "return izraz", inače void. */
    private static Type returnType(Ast.FunctionDeclaration function) {
        if (function.returnType() != null) return Type.of(function.returnType());
        if (function.lang() != Lang.PYTHON) throw new SemanticException(function.name(), "nedostaje povratni tip");
        return returnsValue(function.body()) ? Type.INT : Type.VOID;
    }

    private static boolean returnsValue(Ast.Stmt statement) {
        return switch (statement) {
            case Ast.Return returned -> returned.value() != null;
            case Ast.Block block -> block.statements().stream().anyMatch(FunctionResolver::returnsValue);
            case Ast.If branch -> returnsValue(branch.thenBranch())
                    || branch.elseBranch() != null && returnsValue(branch.elseBranch());
            case Ast.While loop -> returnsValue(loop.body());
            default -> false;
        };
    }
}