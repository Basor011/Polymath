package raf.pp.semantics;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

import raf.pp.ast.Ast;
import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

/** Drugi prolaz: svaku upotrebu imena vezuje za deklaraciju, uz opsege po blokovima. */
final class NameResolver {
    /** declaredType je null kada tip tek treba zaključiti (Python). */
    record Variable(LangToken name, LangToken declaredType) {}

    /**
     * @param references   token upotrebe (ili deklaracije) → promenljiva
     * @param declarations Python dodele koje su ujedno i deklaracije
     */
    record Result(Map<LangToken, Variable> references, Map<Ast.Assign, Variable> declarations) {}

    private final Deque<Map<String, Variable>> scopes = new ArrayDeque<>();
    private final Map<LangToken, Variable> references = new HashMap<>();
    private final Map<Ast.Assign, Variable> declarations = new IdentityHashMap<>();
    private final Consumer<String> report;
    private Lang lang;

    NameResolver(Consumer<String> report) { this.report = report; }

    Result analyze(Ast.Program program) {
        for (Ast.FunctionDeclaration function : program.functions()) {
            lang = function.lang();
            report.accept("  ▸ " + function.name().lexeme() + " [" + lang.tag() + "]");
            scopes.push(new HashMap<>());
            for (Ast.Parameter parameter : function.parameters()) {
                declare(parameter.name(), parameter.type());
            }
            // Parametri i telo funkcije su isti opseg, pa se ne otvara novi.
            for (Ast.Stmt statement : function.body().statements()) statement(statement);
            scopes.pop();
        }
        return new Result(references, declarations);
    }

    /** Svaki blok i svaka grana if/else dobijaju svoj opseg. */
    private void scoped(Ast.Stmt statement) {
        scopes.push(new HashMap<>());
        if (statement instanceof Ast.Block block) block.statements().forEach(this::statement);
        else statement(statement);
        scopes.pop();
    }

    private void statement(Ast.Stmt statement) {
        switch (statement) {
            case Ast.Block block -> scoped(block);
            case Ast.VarDeclaration declaration -> {
                expression(declaration.initializer());      // ime još nije vidljivo: int x = x; je greška
                declare(declaration.name(), declaration.type());
            }
            case Ast.Assign assign -> {
                expression(assign.value());
                Variable variable = lookup(assign.name().lexeme());
                if (variable != null) use(assign.name(), variable);
                else if (lang == Lang.PYTHON) declarations.put(assign, declare(assign.name(), null));
                else throw undeclared(assign.name());
            }
            case Ast.CallStatement call -> expression(call.call());
            case Ast.Print print -> expression(print.value());
            case Ast.Return returned -> {
                if (returned.value() != null) expression(returned.value());
            }
            case Ast.If branch -> {
                expression(branch.condition());
                scoped(branch.thenBranch());
                if (branch.elseBranch() != null) scoped(branch.elseBranch());
            }
            case Ast.While loop -> {
                expression(loop.condition());
                scoped(loop.body());
            }
        }
    }

    private void expression(Ast.Expr expression) {
        switch (expression) {
            case Ast.IntLiteral ignored -> { }
            case Ast.BoolLiteral ignored -> { }
            case Ast.StringLiteral ignored -> { }
            case Ast.VarReference reference -> {
                Variable variable = lookup(reference.token().lexeme());
                if (variable == null) throw undeclared(reference.token());
                use(reference.token(), variable);
            }
            case Ast.FunctionCall call -> call.arguments().forEach(this::expression);
            case Ast.Unary unary -> expression(unary.right());
            case Ast.Binary binary -> {
                expression(binary.left());
                expression(binary.right());
            }
        }
    }

    private Variable declare(LangToken name, LangToken type) {
        // Java, za razliku od C-a, ne dozvoljava da unutrašnji blok zakloni lokalnu promenljivu.
        Variable previous = lang == Lang.JAVA ? lookup(name.lexeme()) : scopes.peek().get(name.lexeme());
        if (previous != null) {
            throw new SemanticException(name, "ime je već deklarisano (prvi put "
                    + previous.name().line() + ":" + previous.name().column() + ")");
        }
        Variable variable = new Variable(name, type);
        scopes.peek().put(name.lexeme(), variable);
        references.put(name, variable);
        report.accept("    deklaracija " + name.lexeme() + " @" + name.line() + ":" + name.column());
        return variable;
    }

    /** Od unutrašnjeg ka spoljašnjem opsegu. */
    private Variable lookup(String name) {
        for (Map<String, Variable> scope : scopes) {
            Variable variable = scope.get(name);
            if (variable != null) return variable;
        }
        return null;
    }

    private void use(LangToken token, Variable variable) {
        references.put(token, variable);
        report.accept("    upotreba " + token.lexeme() + " @" + token.line() + ":" + token.column()
                + " → " + variable.name().line() + ":" + variable.name().column());
    }

    private static SemanticException undeclared(LangToken name) {
        return new SemanticException(name, "ime nije deklarisano u vidljivom opsegu");
    }
}