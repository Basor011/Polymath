package raf.pp.parser;


import raf.pp.lang.LangToken;

/** Pretvaranje lexema literala u vrednosti: 0x1F, 10L, 1_000, "a\n" ... */
final class Literals {
    private Literals() {}

    static int intValue(LangToken token) {
        String text = token.lexeme().replace("_", "");
        int end = text.length();
        while (end > 0 && "uUlL".indexOf(text.charAt(end - 1)) >= 0) end--;   // sufiksi 10L, 5u
        text = text.substring(0, end);
        int radix = 10;
        if (text.startsWith("0x") || text.startsWith("0X")) { radix = 16; text = text.substring(2); }
        else if (text.startsWith("0b") || text.startsWith("0B")) { radix = 2; text = text.substring(2); }
        else if (text.startsWith("0o") || text.startsWith("0O")) { radix = 8; text = text.substring(2); }
        else if (text.length() > 1 && text.charAt(0) == '0') { radix = 8; text = text.substring(1); }   // C: 017
        try {
            return Integer.parseInt(text, radix);
        } catch (NumberFormatException ex) {
            throw new ParseException(token, "ceo broj je van opsega int");
        }
    }

    /** Skida navodnike i prevodi najčešće escape nizove. */
    static String stringValue(LangToken token) {
        String text = token.lexeme();
        return unescape(text.substring(1, text.length() - 1));
    }

    private static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) { out.append(c); continue; }
            char next = s.charAt(++i);
            switch (next) {
                case 'n' -> out.append('\n');
                case 't' -> out.append('\t');
                case 'r' -> out.append('\r');
                case '0' -> out.append('\0');
                case '\\', '"', '\'' -> out.append(next);
                default -> out.append('\\').append(next);   // nepoznat escape ostaje kakav jeste
            }
        }
        return out.toString();
    }
}