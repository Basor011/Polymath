package raf.pp.semantics;

import raf.pp.ast.Ast;

/** Ulaz u semantičku analizu: tri prolaza redom. Rezultat koristi generator koda. */
public final class SemanticAnalyzer {
    private SemanticAnalyzer() {}

    public static Analysis analyze(Ast.Program program) {
        StringBuilder report = new StringBuilder("1. FUNKCIJE\n");
        java.util.function.Consumer<String> line = text -> report.append(text).append('\n');

        var functions = new FunctionResolver(line).analyze(program);
        line.accept("\n2. IMENA I OPSEZI");
        var names = new NameResolver(line).analyze(program);
        line.accept("\n3. TIPOVI");
        var types = new TypeResolver(functions, names, line).analyze(program);
        line.accept("\n✓ Semantička analiza uspešna.");
        return new Analysis(program, functions, names, types, report.toString());
    }
}