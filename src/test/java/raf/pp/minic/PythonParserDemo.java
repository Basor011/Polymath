package raf.pp.minic;

import raf.pp.ast.Ast;
import raf.pp.lang.PolyLang;

/** Provera Faze 5: ispravan program ispisuje AST, a neispravni ispisuju grešku. */
public final class PythonParserDemo {
    public static void main(String[] args) {
        run("""
                def sign(x, debug: bool) -> int:
                    if x < 0:
                        return -1
                    elif x == 0:
                        return 0
                    else:
                        return 1

                def show():
                    pass

                def main():
                    i = 0
                    while not i >= 3 and True:
                        print(sign(i // 2, False))
                        i = i + 1
                    show()
                """);
        run("x = 5\n");
        run("def main():\n    x = 1 / 2\n");
        run("def main():\n    x = 1 < 2 < 3\n");
        run("def main():\nprint(1)\n");
        run("def main():\n    if True: print(1)\n");
    }

    private static void run(String source) {
        PolyLang language = new PolyLang();
        try {
            var tokens = language.lex(source, "consume");
            System.out.println(Ast.format(language.parse(source, tokens, "descent").orElseThrow()));
        } catch (IllegalArgumentException ex) {
            System.out.println(ex.getMessage());
        }
    }
}