package raf.pp.minic;

import raf.pp.ast.Ast;
import raf.pp.lang.CLexer;
import raf.pp.lang.LangToken;
import raf.pp.parser.CParser;

import java.util.List;

public class CParserTest {

    public static void main(String[] args) {
        String source = """
                #include <stdio.h>
                int add(int a, int b) { return a + b; }
                int main() {
                    int x = add(1, 2) * 3;
                    if (x > 5) { printf(x); } else { x = 0; }
                    while (x < 10) { x = x + 1; }
                    return 0;
                }
                """;
        List<LangToken> tokens = CLexer.scan(source, false, false);
        System.out.println(Ast.format(new CParser(tokens).parse()));
    }

}
