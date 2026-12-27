package raf.pp.minic;


import raf.pp.ast.Ast;
import raf.pp.lang.JavaLexer;
import raf.pp.parser.JavaParser;

public final class JavaParserDemo {
    public static void main(String[] args) {
        String source = """
                public class Main {
                    static int square(int x) {
                        return x * x;
                    }
                    public static void main(String[] args) {
                        int i = 0;
                        while (i < 3) {
                            if (i != 1 && !false) System.out.println(square(i + 1) * -2);
                            else System.out.println("jedan");
                            i = i + 1;
                        }
                    }
                }
                """;
        var tokens = JavaLexer.scan(source, false, false);
        System.out.print(Ast.format(new JavaParser(tokens).parse()));
    }
}