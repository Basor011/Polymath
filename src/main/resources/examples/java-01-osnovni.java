public class Hello {
    public static void main(String[] args) {
        int x = 0x1F + 0b101 + 1_000;
        long big = 123L;
        double d = 3.14e-2;
        float f = 2.5f;
        boolean ok = x >= 10 && !(big == 0);
        char c = 'a';
        String s = "Zdravo, svete";
        // komentar do kraja reda
        /* blok
           komentar */
        for (int i = 0; i < 10; i++) {
            x >>= 1;
        }
        Runnable r = () -> System.out.println(s);
    }
}
