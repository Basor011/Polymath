package raf.pp.minic;

import raf.pp.lang.PolyLang;

/** Provera Faze 7: zajednički program prolazi, a svaki neispravan daje svoju grešku. */
public final class SemanticDemo {
    public static void main(String[] args) {
        PolyLang language = new PolyLang();
        run("""
                def square(x):
                    return x * x

                int twice(int a) {
                    return square(a) + square(a);
                }

                public class Helper {
                    static boolean big(int n) {
                        return n > 10;
                    }
                }

                int main() {
                    int y = twice(3);
                    if (big(y)) {
                        print(y);
                    }
                    return 0;
                }
                """);
        run("int f() { return 1; }\n");                                   // nema main
        run("int main() { return y; }\n");                                // nedeklarisano ime
        run("int main() { int x = 1; int x = 2; return x; }\n");          // dupla deklaracija
        run("int main() { if (1) return 0; return 1; }\n");               // uslov nije bool
        run("int main() { while (true) { return 0; } }\n");               // ne vraćaju sve putanje
        run("def main():\n    x = 1\n    x = True\n");                    // promena tipa
        run("def main():\n    if True:\n        x = 1\n    print(x)\n");  // van opsega
        run("def f(a):\n    print(a)\n\ndef main():\n    x = f(1)\n");    // void kao vrednost
        run("def f(a):\n    print(a)\n\ndef main():\n    f(True)\n");     // pogrešan tip argumenta
    }

    private static void run(String source) {
        PolyLang language = new PolyLang();
        try {
            var tokens = language.lex(source, "consume");
            var tree = language.parse(source, tokens, "descent").orElseThrow();
            System.out.println(language.analyzeSemantic(tree, "full").orElseThrow());
        } catch (IllegalArgumentException ex) {
            System.out.println(ex.getMessage());
        }
    }
}