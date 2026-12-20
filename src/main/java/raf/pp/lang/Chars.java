package raf.pp.lang;

/** Klasifikacija znakova koju dele lekseri. */
final class Chars {
    private Chars() {}

    static boolean isDigit(int c) { return c >= '0' && c <= '9'; }
    static boolean isOctal(int c) { return c >= '0' && c <= '7'; }
    static boolean isBinary(int c) { return c == '0' || c == '1'; }
    static boolean isHex(int c) {
        return isDigit(c) || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F';
    }
    static boolean isJavaIdentStart(char c) { return Character.isJavaIdentifierStart(c); }
    static boolean isJavaIdentPart(char c) { return Character.isJavaIdentifierPart(c); }
    static boolean isCIdentStart(char c) { return c == '_' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }
    static boolean isCIdentPart(char c) { return isCIdentStart(c) || isDigit(c); }
    static boolean isPyIdentStart(char c) { return c == '_' || Character.isUnicodeIdentifierStart(c); }
    static boolean isPyIdentPart(char c) {
        return c == '_' || Character.isUnicodeIdentifierPart(c) && !Character.isIdentifierIgnorable(c);
    }
}
