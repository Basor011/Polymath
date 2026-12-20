package raf.pp.lang;

/** Čitanje izvornog teksta znak po znak uz praćenje reda i kolone (1-based). Novi redovi se normalizuju na '\n'. */
public final class SourceCursor {
    private final String text;
    private int pos;
    private int line = 1;
    private int column = 1;

    public SourceCursor(String source) {
        this(normalize(source), true);
    }

    private SourceCursor(String normalizedText, boolean ignored) {
        this.text = normalizedText;
    }

    /** Svi novi redovi (\r\n, \r) postaju '\n'. */
    public static String normalize(String source) {
        return source.replace("\r\n", "\n").replace('\r', '\n');
    }

    /** Kursor nad tekstom koji je već normalizovan (deli ga više lexera). */
    public static SourceCursor ofNormalized(String normalizedText) {
        return new SourceCursor(normalizedText, true);
    }

    public boolean atEnd() { return pos >= text.length(); }
    public char peek() { return peek(0); }

    /** Znak 'ahead' mesta unapred, ili '\0' posle kraja. */
    public char peek(int ahead) {
        int i = pos + ahead;
        return i < text.length() ? text.charAt(i) : '\0';
    }

    public char consume() {
        char c = text.charAt(pos++);
        if (c == '\n') { line++; column = 1; }
        else column++;
        return c;
    }

    public boolean match(char expected) {
        if (atEnd() || text.charAt(pos) != expected) return false;
        consume();
        return true;
    }

    public boolean lookingAt(String s) { return text.startsWith(s, pos); }

    public boolean matchText(String s) {
        if (!lookingAt(s)) return false;
        for (int i = 0; i < s.length(); i++) consume();
        return true;
    }

    public int pos() { return pos; }
    public int line() { return line; }
    public int column() { return column; }
    public String slice(int from) { return text.substring(from, pos); }

    public LexException error(int line, int column, String message) {
        return new LexException(line, column, message);
    }
}
