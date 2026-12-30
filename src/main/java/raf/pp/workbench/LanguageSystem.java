package raf.pp.workbench;

import java.util.List;
import java.util.Optional;

/** Ugovor između GUI-ja i jezika: T je token, A stablo, S rezultat semantike. */
public interface LanguageSystem<T, A, S> {
    record Choice(String id, String label) {
        @Override public String toString() { return label; }
    }
    record Example(String id, String label, String source) {
        @Override public String toString() { return label; }
    }
    record StyleRange(int start, int end, String style) {}

    String name();
    String sample();
    List<Example> examples();
    List<Choice> lexers();
    List<T> lex(String source, String lexerId);
    String formatToken(T token);
    default List<StyleRange> highlight(String source, String lexerId) { return List.of(); }

    // Kasnije faze su za sada prazne.
    default List<Choice> parsers() {
        return List.of(new Choice("none", "bez sintaksne analize"));
    }
    default List<Choice> semanticAnalyzers() {
        return List.of(new Choice("none", "bez semantičke analize"));
    }
    default List<Choice> generators() {
        return List.of(new Choice("none", "bez generisanja"));
    }
    default Optional<A> parse(String source, List<T> tokens, String parserId) {
        return Optional.empty();
    }
    default Optional<S> analyzeSemantic(A ast, String analyzerId) {
        return Optional.empty();
    }
    default Optional<String> generate(S analysis, String generatorId) {
        return Optional.empty();
    }
    /** Pokreće generisani kod i vraća ono što program ispiše. */
    default String execute(String generatedCode) {
        throw new IllegalArgumentException("Ovaj jezik nema izvršavanje.");
    }
    default String formatAst(A ast) { return String.valueOf(ast); }
}