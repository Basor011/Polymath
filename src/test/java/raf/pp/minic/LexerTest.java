package raf.pp.minic;

import java.util.List;
import org.junit.jupiter.api.Test;
import raf.pp.minic.lexer.Lexers;
import raf.pp.minic.lexer.Token;
import raf.pp.workbench.LanguageSystem;

import static org.junit.jupiter.api.Assertions.*;
import static raf.pp.minic.lexer.Token.Kind.*;

final class LexerTest {
    private final MiniC language = new MiniC();

    @Test void obaLexeraDajuOcekivaneTokeneBezSintaksneProvere() {
        // Namerno nedostaje tačka i zarez posle 2.
        String source = "int main() { int x = 2 return x; }";
        var expected = List.of(INT, IDENT, LPAREN, RPAREN, LBRACE, INT, IDENT,
                ASSIGN, NUMBER, RETURN, IDENT, SEMICOLON, RBRACE, EOF);
        for (String lexer : List.of("consume", "regex")) {
            var tokens = language.lex(source, lexer);
            assertEquals(expected, tokens.stream().map(Token::kind).toList());
            assertTrue(language.parse(source, tokens, "none").isEmpty());
        }
        assertEquals(Lexers.consume(source), Lexers.regex(source));
    }

    @Test void dugiOperatoriImajuPrednostANazivNijeUvekKljucnaRec() {
        String source = "== != <= >= = ! < > + - * / int integer bool true false";
        var expected = List.of(EQUAL_EQUAL, BANG_EQUAL, LESS_EQUAL, GREATER_EQUAL,
                ASSIGN, BANG, LESS, GREATER, PLUS, MINUS, STAR, SLASH,
                INT, IDENT, BOOL, TRUE, FALSE, EOF);
        for (String lexer : List.of("consume", "regex")) {
            assertEquals(expected, language.lex(source, lexer).stream().map(Token::kind).toList());
        }
    }

    @Test void komentariINoviRedoviCuvajuPozicije() {
        String source = "// komentar\r\nint x = 1;\rreturn x;";
        var expected = List.of(new Token(INT, "int", 2, 1), new Token(IDENT, "x", 2, 5),
                new Token(ASSIGN, "=", 2, 7), new Token(NUMBER, "1", 2, 9),
                new Token(SEMICOLON, ";", 2, 10), new Token(RETURN, "return", 3, 1),
                new Token(IDENT, "x", 3, 8), new Token(SEMICOLON, ";", 3, 9),
                new Token(EOF, "", 3, 10));
        assertEquals(expected, Lexers.consume(source));
        assertEquals(expected, Lexers.regex(source));
    }

    @Test void stringMozeDaSadrziZnaceKomentara() {
        String source = "\"tekst // nije komentar\"";
        for (String lexer : List.of("consume", "regex")) {
            assertEquals(STRING_LITERAL, language.lex(source, lexer).getFirst().kind());
            assertEquals(List.of(new LanguageSystem.StyleRange(0, source.length(), "string")),
                    language.highlight(source, lexer));
        }
    }

    @Test void greskaJeStrogaAliBojenjeNastavljaPosleNepoznatogZnaka() {
        String source = "int x = 1; @ return 0;";
        for (String lexer : List.of("consume", "regex")) {
            String error = assertThrows(IllegalArgumentException.class,
                    () -> language.lex(source, lexer)).getMessage();
            assertTrue(error.contains("1:12"));
            int start = source.indexOf("return");
            assertTrue(language.highlight(source, lexer).contains(
                    new LanguageSystem.StyleRange(start, start + 6, "keyword")));
        }
    }

    @Test void consumePrepoznajeDodatneLiteraleICuvaCeoTekst() {
        var tokens = Lexers.consume("0xAb19 'a' '\\n' '\\\\' '\\\'' 2.4444 1e7 1e+7 1e-7 2.5E-3");
        assertEquals(List.of(HEX_LITERAL, CHAR_LITERAL, CHAR_LITERAL, CHAR_LITERAL, CHAR_LITERAL,
                REAL_LITERAL, REAL_LITERAL, REAL_LITERAL, REAL_LITERAL, REAL_LITERAL, EOF),
                tokens.stream().map(Token::kind).toList());
        assertEquals("2.4444", tokens.get(5).lexeme());
        assertEquals("2.5E-3", tokens.get(9).lexeme());
    }

    @Test void consumeOdbijaNedovrseneLiterale() {
        for (String source : List.of("0x", "0xG", "''", "'ab'", "'\\q'", "'", "12e+", "5.")) {
            assertThrows(IllegalArgumentException.class, () -> Lexers.consume(source), source);
        }
        for (String lexer : List.of("consume", "regex")) {
            assertThrows(IllegalArgumentException.class, () -> language.lex("\"nezavrsen", lexer));
        }
    }

    @Test void viselinijskiStringCuvaPozicijeIBojenjeOriginalnogCrLfTeksta() {
        String source = "\"prvi\r\n// tekst\"\r\nreturn";
        var tokens = Lexers.consume(source);
        assertEquals(new Token(STRING_LITERAL, "\"prvi\n// tekst\"", 1, 1), tokens.getFirst());
        assertEquals(new Token(RETURN, "return", 3, 1), tokens.get(1));
        var styles = language.highlight(source, "consume");
        assertTrue(styles.contains(new LanguageSystem.StyleRange(0, source.indexOf('"', 1) + 1, "string")));
        assertFalse(styles.stream().anyMatch(range -> range.style().equals("comment")));
    }

    @Test void kasnijeFazeSuPrazneASviPrimeriSuDostupni() {
        assertEquals(List.of("consume", "regex", "none"),
                language.lexers().stream().map(LanguageSystem.Choice::id).toList());
        for (var choices : List.of(language.parsers(), language.semanticAnalyzers(), language.generators())) {
            assertEquals(List.of("none"), choices.stream().map(LanguageSystem.Choice::id).toList());
        }
        assertTrue(language.lex("@", "none").isEmpty());
        assertTrue(language.highlight("@", "none").isEmpty());
        assertTrue(language.parse("@", List.of(), "none").isEmpty());
        assertTrue(language.analyzeSemantic(null, "none").isEmpty());
        assertTrue(language.generate(null, "none").isEmpty());
        assertEquals(5, language.examples().size());
        for (var example : language.examples()) {
            if (example.id().equals("03-nepoznat-znak.mc")) continue;
            assertFalse(language.lex(example.source(), "consume").isEmpty());
            if (!example.id().equals("05-literali.mc")) {
                assertEquals(language.lex(example.source(), "consume"), language.lex(example.source(), "regex"));
            }
        }
    }

    @Test void regexProveravaOpsegBrojaARezultatLexeraJeNepromenljiv() {
        assertThrows(IllegalArgumentException.class, () -> Lexers.regex("2147483648"));
        for (String lexer : List.of("consume", "regex")) {
            assertThrows(UnsupportedOperationException.class,
                    () -> language.lex("1", lexer).clear());
        }
    }
}
