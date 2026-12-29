package raf.pp.minic;

import raf.pp.ast.Ast;
import raf.pp.lang.PolyLang;

/** Provera Faze 6: tri jezika u jednom izvoru daju jedan Program. */
public final class PolyParserDemo {
    public static void main(String[] args) {
        PolyLang language = new PolyLang();
        for (var example : language.examples()) {
            System.out.println("=== " + example.id());
            try {
                var tokens = language.lex(example.source(), "consume");
                System.out.println(Ast.format(language.parse(example.source(), tokens, "descent").orElseThrow()));
            } catch (IllegalArgumentException ex) {
                System.out.println(ex.getMessage());
            }
        }
    }
}