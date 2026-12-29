package raf.pp.semantics;

import raf.pp.ast.Ast;
import raf.pp.lang.LangToken;

/** Sve što je semantika saznala o programu. Generator (Faza 8) čita samo odavde. */
public final class Analysis {
    private final Ast.Program program;
    private final FunctionResolver.Result functions;
    private final NameResolver.Result names;
    private final TypeResolver.Result types;
    private final String report;

    Analysis(Ast.Program program, FunctionResolver.Result functions, NameResolver.Result names,
             TypeResolver.Result types, String report) {
        this.program = program;
        this.functions = functions;
        this.names = names;
        this.types = types;
        this.report = report;
    }

    public Ast.Program program() { return program; }
    public Type typeOf(Ast.Expr expression) { return types.expressions().get(expression); }
    public Ast.FunctionDeclaration target(Ast.FunctionCall call) { return types.calls().get(call); }
    public Type returnType(Ast.FunctionDeclaration function) {
        return functions.byFunction().get(function).returnType();
    }
    public java.util.List<Type> parameterTypes(Ast.FunctionDeclaration function) {
        return functions.byFunction().get(function).parameters();
    }

    /** Identitet promenljive za token deklaracije ili upotrebe; generator mu dodeljuje JVM slot. */
    public Object variable(LangToken token) { return names.references().get(token); }
    public Type variableType(LangToken token) { return types.variables().get(names.references().get(token)); }

    @Override public String toString() { return report; }
}