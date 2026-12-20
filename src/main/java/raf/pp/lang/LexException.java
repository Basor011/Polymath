package raf.pp.lang;

/** Leksička greška sa pozicijom. Nasleđuje IllegalArgumentException, pa postojeći catch u GUI-ju radi. */
public final class LexException extends IllegalArgumentException {
    private final int line;
    private final int column;

    public LexException(int line, int column, String message) {
        super("Leksička greška " + line + ":" + column + ": " + message);
        this.line = line;
        this.column = column;
    }

    public int line() { return line; }
    public int column() { return column; }
}
