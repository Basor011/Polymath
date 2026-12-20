@FunctionalInterface
interface Shape<T extends Number> {
    String NAME = "tekst sa \"navodnicima\" i \t tabom";
    char NL = '\n';
    char UNI = '\u0041';
    String block = """
        Prvi red
          "citat" unutar bloka \
        nastavak reda
        """;
    List<List<String>> nested = null;
    int shifted = 0xFF >>> 4 | 1 << 3;
    double tiny = .5e-3 + 1_0.0_1;
    Supplier<String> ref = Shape::toString;
}
