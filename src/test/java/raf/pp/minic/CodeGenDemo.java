package raf.pp.minic;

import raf.pp.lang.PolyLang;

/** Provera Faze 8: programi se prevode u Jasmin, izvršavaju i ispisuju očekivane vrednosti. */
public final class CodeGenDemo {
    public static void main(String[] args) {
        // Zajednički program: očekuje se 18.
        run(new PolyLang().examples().getFirst().source());

        // Očekuje se: -4, -3, 120, false, done, 0, 1, 2
        run("""
                def fact(n):
                    if n <= 1:
                        return 1
                    else:
                        return n * fact(n - 1)

                def halves():
                    x = -7
                    print(x // 2)

                int main() {
                    halves();
                    print(-7 / 2);
                    print(fact(5));
                    print(false && 1 / 0 == 0);
                    string s = "done";
                    print(s);
                    int i = 0;
                    while (i < 3) { print(i); i = i + 1; }
                    return 0;
                }
                """);
    }

    private static void run(String source) {
        PolyLang language = new PolyLang();
        try {
            var tokens = language.lex(source, "consume");
            var tree = language.parse(source, tokens, "descent").orElseThrow();
            var analysis = language.analyzeSemantic(tree, "full").orElseThrow();
            String code = language.generate(analysis, "jasmin").orElseThrow();
            System.out.print(language.execute(code));
        } catch (RuntimeException ex) {
            System.out.println(ex.getMessage());
        }
    }
}