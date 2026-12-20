package raf.pp.minic.lexer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


import static raf.pp.minic.lexer.Token.Kind.*;

/** Dve implementacije leksičke analize: match/consume i regex. */
public final class Lexers {
    private Lexers() {}

    public static List<Token> consume(String source) {
        return new Consume(source, false).scan();
    }

    public static List<Token> regex(String source) {
        return new Regex(source, false).scan();
    }

    /** Ista leksička pravila, ali tokom kucanja preskoči nedovršen ili nepoznat deo. */
    public static List<Token> forHighlight(String source, String lexerId) {
        return switch (lexerId) {
            case "consume" -> new Consume(source, true).scan();
            case "regex" -> new Regex(source, true).scan();
            default -> throw new IllegalArgumentException("Nepoznat lexer: " + lexerId);
        };
    }

    private static String normalize(String source) {
        return source.replace("\r\n", "\n").replace('\r', '\n');
    }

    private static Token.Kind keywordOrIdent(String text) {
        return switch (text) {
            case "int" -> INT;
            case "bool" -> BOOL;
            case "string" -> STRING;
            case "true" -> TRUE;
            case "false" -> FALSE;
            case "if" -> IF;
            case "else" -> ELSE;
            case "while" -> WHILE;
            case "print" -> PRINT;
            case "return" -> RETURN;
            default -> IDENT;
        };
    }

    private static Token.Kind symbol(String text) {
        return switch (text) {
            case "(" -> LPAREN;
            case ")" -> RPAREN;
            case "{" -> LBRACE;
            case "}" -> RBRACE;
            case "," -> COMMA;
            case ";" -> SEMICOLON;
            case "=" -> ASSIGN;
            case "==" -> EQUAL_EQUAL;
            case "!" -> BANG;
            case "!=" -> BANG_EQUAL;
            case "<" -> LESS;
            case "<=" -> LESS_EQUAL;
            case ">" -> GREATER;
            case ">=" -> GREATER_EQUAL;
            case "+" -> PLUS;
            case "-" -> MINUS;
            case "*" -> STAR;
            case "/" -> SLASH;
            default -> throw new IllegalArgumentException("Nepoznat simbol: " + text);
        };
    }

    private static void checkNumber(String text, int line, int column) {
        try {
            Integer.parseInt(text);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Leksička greška " + line + ":" + column
                    + ": ceo broj je van opsega int: " + text);
        }
    }

    /** Regex verzija proverava da string sadrži samo vidljive ASCII znakove. */
    private static void checkString(String text, int line, int column) {
        for (int i = 1; i < text.length() - 1; i++) {
            char c = text.charAt(i);
            if (c < 32 || c > 126) {
                throw new IllegalArgumentException("Leksička greška " + line + ":"
                        + (column + i) + ": string literal podržava samo vidljive ASCII znakove");
            }
        }
    }

    /** Prvi način: čitaj znak, pogledaj sledeći, po potrebi ga potroši. */
    private static final class Consume {
        private final String source;
        private final boolean tolerant;
        private final List<Token> tokens = new ArrayList<>();
        private int current;
        private int line = 1;
        private int column = 1;

        private Consume(String source, boolean tolerant) {
            this.source = normalize(source);
            this.tolerant = tolerant;
        }

        private List<Token> scan() {
            while (!atEnd()) {
                try { scanOne(); }
                catch (IllegalArgumentException ex) {
                    if (!tolerant) throw ex;
                }
            }
            tokens.add(new Token(EOF, "", line, column));
            return List.copyOf(tokens);
        }

        private void scanOne() {
            int start = current;
            int startLine = line;
            int startColumn = column;
            char c = consume();

            if (c == ' ' || c == '\t' || c == '\n') return;
            if (c == '/' && match('/')) {
                while (!atEnd() && peek() != '\n') consume();
                return;
            }

            if (c=='\''){
                if(atEnd() || peek()=='\'' || peek()=='\n'){
                    throw new IllegalArgumentException("Nedovrseni karakter");
                }
                if (match('\\')){
                    if(!isEscapeChar(peek())) throw new IllegalArgumentException("Escape bez karaktera koji moze biti u escape");
                    consume();
                }
                else{
                    consume();
                }
                if(!match('\'')){
                    throw new IllegalArgumentException("Karakter nije zatvoren");
                }
                add(CHAR_LITERAL, source.substring(start, current), startLine, startColumn);
                return;
            }
            if (c=='0' && match('x')){
                if(!isHexDigit(peek())){
                    throw new IllegalArgumentException("0x nema hex nastavak" + startLine + ":" + startColumn);
                }
                while(isHexDigit(peek())) consume();

                add(HEX_LITERAL, source.substring(start, current), startLine, startColumn);
                return;
            }
            if (isDigit(c)) {
                while (isDigit(peek())) consume();

                boolean real = false;
                if (match('.')){
                    if (!isDigit(peek())) throw new IllegalArgumentException("Nema deo posle decimalnog zareza");
                    while (isDigit(peek())) consume();
                    real = true;
                }

                if (match('e') || match('E')){
                    real = true;

                    if (!match('+')) match('-');
                    if (!isDigit(peek())) throw new IllegalArgumentException("Nema deo E+-");
                    while (isDigit(peek())) consume();
                }


                String text = source.substring(start, current);
                // if (!tolerant) checkNumber(text, startLine, startColumn);
                if(real){
                    add(REAL_LITERAL, text, startLine, startColumn);
                } else {
                    add(NUMBER, text, startLine, startColumn);
                }
                return;
            }
            if (isIdentStart(c)) {
                while (isIdentPart(peek())) consume();
                String text = source.substring(start, current);
                add(keywordOrIdent(text), text, startLine, startColumn);
                return;
            }
            if (c == '"') {
                while (!atEnd() && peek() != '"' && peek() != '\\') consume();
                if (atEnd() || peek() != '"') {
                    throw new IllegalArgumentException("Leksička greška " + startLine + ":"
                            + startColumn + ": nezavršen ili neispravan string literal");
                }
                consume();
                String text = source.substring(start, current);
                //if (!tolerant) checkString(text, startLine, startColumn);
                add(STRING_LITERAL, text, startLine, startColumn);
                return;
            }

            Token.Kind kind = switch (c) {
                case '(', ')', '{', '}', ',', ';', '+', '-', '*', '/' -> symbol(String.valueOf(c));
                case '=' -> match('=') ? EQUAL_EQUAL : ASSIGN;
                case '!' -> match('=') ? BANG_EQUAL : BANG;
                case '<' -> match('=') ? LESS_EQUAL : LESS;
                case '>' -> match('=') ? GREATER_EQUAL : GREATER;
                default -> throw new IllegalArgumentException("Leksička greška " + startLine
                        + ":" + startColumn + ": neočekivan znak '" + c + "'");
            };
            add(kind, source.substring(start, current), startLine, startColumn);
        }

        private void add(Token.Kind kind, String text, int startLine, int startColumn) {
            tokens.add(new Token(kind, text, startLine, startColumn));
        }

        private boolean atEnd() { return current >= source.length(); }
        private char peek() { return atEnd() ? '\0' : source.charAt(current); }

        private char consume() {
            char c = source.charAt(current++);
            if (c == '\n') { line++; column = 1; }
            else column++;
            return c;
        }

        private boolean match(char expected) {
            if (atEnd() || source.charAt(current) != expected) return false;
            consume();
            return true;
        }
    }

    /** Drugi način: jedna šema i uzastopni Matcher.lookingAt() pozivi. */
    private static final class Regex {
        private static final Pattern TOKEN = Pattern.compile(
                "(?<SPACE>[ \\t\\n]+)"
                + "|(?<COMMENT>//[^\\n]*)"
                + "|(?<NUMBER>[0-9]+)"
                + "|(?<TEXT>\"[^\"\\\\\n]*\")"
                + "|(?<IDENT>[A-Za-z_][A-Za-z_0-9]*)"
                + "|(?<SYMBOL>==|!=|<=|>=|[{}(),;=+*/!<>-])");

        private final String source;
        private final boolean tolerant;
        private final List<Token> tokens = new ArrayList<>();
        private int current;
        private int line = 1;
        private int column = 1;

        private Regex(String source, boolean tolerant) {
            this.source = normalize(source);
            this.tolerant = tolerant;
        }

        private List<Token> scan() {
            Matcher matcher = TOKEN.matcher(source);
            while (current < source.length()) {
                matcher.region(current, source.length());
                if (!matcher.lookingAt()) {
                    if (tolerant) {
                        char c = source.charAt(current++);
                        if (c == '\n') { line++; column = 1; }
                        else column++;
                        continue;
                    }
                    throw new IllegalArgumentException("Leksička greška " + line + ":" + column
                            + ": neočekivan znak '" + source.charAt(current) + "'");
                }
                String text = matcher.group();
                if (matcher.group("NUMBER") != null) {
                    if (!tolerant) checkNumber(text, line, column);
                    tokens.add(new Token(NUMBER, text, line, column));
                } else if (matcher.group("TEXT") != null) {
                    if (!tolerant) checkString(text, line, column);
                    tokens.add(new Token(STRING_LITERAL, text, line, column));
                } else if (matcher.group("IDENT") != null) {
                    tokens.add(new Token(keywordOrIdent(text), text, line, column));
                } else if (matcher.group("SYMBOL") != null) {
                    tokens.add(new Token(symbol(text), text, line, column));
                }
                current += text.length();
                for (int i = 0; i < text.length(); i++) {
                    if (text.charAt(i) == '\n') { line++; column = 1; }
                    else column++;
                }
            }
            tokens.add(new Token(EOF, "", line, column));
            return List.copyOf(tokens);
        }
    }

    private static boolean isEscapeChar(char c) {
        return c == 'n' || c == 't' || c == 'r' || c == '0'
                || c == '\\' || c == '\'' || c == '"';
    }
    private static boolean isHexDigit(char c) {return '0' <= c && c <= '9' || 'A' <= c && c <= 'F' || 'a' <= c && c <= 'f'; }
    private static boolean isDigit(char c) { return c >= '0' && c <= '9'; }
    private static boolean isIdentStart(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
    }
    private static boolean isIdentPart(char c) { return isIdentStart(c) || isDigit(c); }
}
