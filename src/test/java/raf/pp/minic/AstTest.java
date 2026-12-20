package raf.pp.minic;

import java.util.List;

import raf.pp.ast.Ast;
import raf.pp.lang.Lang;
import raf.pp.lang.LangToken;

import static raf.pp.ast.Ast.*;
import static raf.pp.lang.LangToken.Kind.*;

public class AstTest {
    public static void main(String[] args) {
        LangToken type = new LangToken(KEYWORD, "int", 1, 1);
        LangToken name = new LangToken(IDENT, "main", 1, 5);
        LangToken ret = new LangToken(KEYWORD, "return", 1, 14);
        LangToken plus = new LangToken(OPERATOR, "+", 1, 23);
        Ast.Expr sum = new Binary(new Ast.IntLiteral(1), Op.ADD, plus, new IntLiteral(2));
        Block body = new Block(List.of(new Return(ret, sum)));
        Program program = new Program(List.of(
                new FunctionDeclaration(Lang.C, type, name, List.of(), body)));
        System.out.println(Ast.format(program));
    }
}
