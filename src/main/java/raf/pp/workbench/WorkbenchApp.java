package raf.pp.workbench;

import java.util.List;

import javafx.application.Application;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;


public final class WorkbenchApp extends Application {
    private static List<LanguageSystem<?, ?, ?>> configuredLanguages;

    public static void open(List<LanguageSystem<?, ?, ?>> languages) {
        configuredLanguages = List.copyOf(languages);
        Application.launch(WorkbenchApp.class);
    }

    @Override public void start(Stage stage) {
        List<LanguageSystem<?, ?, ?>> languages = configuredLanguages;
        if (languages == null || languages.isEmpty()) throw new IllegalStateException("Nijedan jezik nije priključen");
        LanguageSystem<?, ?, ?> first = languages.getFirst();

        ComboBox<LanguageSystem<?, ?, ?>> languageBox = new ComboBox<>();
        languageBox.getItems().addAll(languages);
        languageBox.setConverter(new StringConverter<LanguageSystem<?, ?, ?>>() {
            @Override public String toString(LanguageSystem<?, ?, ?> language) {
                return language == null ? "" : language.name();
            }
            @Override public LanguageSystem<?, ?, ?> fromString(String text) { return null; }
        });
        languageBox.setValue(first);

        CodeArea source = new CodeArea();
        source.getStyleClass().add("minic-editor");
        source.replaceText(first.sample());
        source.setParagraphGraphicFactory(LineNumberFactory.get(source));
        source.replaceText(first.sample());
        TextArea tokens = outputArea();
        TextArea ast = outputArea();
        TextArea semantic = outputArea();
        TextArea generated = outputArea();
        Label status = new Label("Spremno");
        ComboBox<LanguageSystem.Choice> lexer = choices(first.lexers());

        source.textProperty().addListener((obs, oldText, newText) -> {
            if (lexer.getValue() != null) highlight(source, languageBox.getValue(), lexer.getValue().id());
        });
        lexer.valueProperty().addListener((obs, previous, chosen) -> {
            if (chosen == null) return;   // nastaje privremeno kad se lista lexera menja
            highlight(source, languageBox.getValue(), chosen.id());
            tokens.clear();
            status.setText("Podešavanja promenjena. Pokreni analize.");
        });

        Button configure = new Button("Podesi analize");
        configure.setOnAction(event -> {
            LanguageSystem<?, ?, ?> language = languageBox.getValue();
            ComboBox<LanguageSystem.Choice> selectedLexer = choices(language.lexers());
            selectedLexer.setValue(lexer.getValue());
            GridPane grid = new GridPane();
            grid.setHgap(12);
            grid.setVgap(12);
            grid.setPadding(new Insets(12));
            grid.addRow(0, new Label("Leksička analiza:"), selectedLexer);
            grid.addRow(1, new Label("Sintaksna analiza:"), choices(language.parsers()));
            grid.addRow(2, new Label("Semantička analiza:"), choices(language.semanticAnalyzers()));
            grid.addRow(3, new Label("Generisanje:"), choices(language.generators()));
            Dialog<LanguageSystem.Choice> dialog = new Dialog<>();
            dialog.initOwner(stage);
            dialog.setTitle("Podesi analize");
            dialog.getDialogPane().setContent(grid);
            ButtonType save = new ButtonType("Sačuvaj", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(save,
                    new ButtonType("Otkaži", ButtonBar.ButtonData.CANCEL_CLOSE));
            dialog.setResultConverter(button -> button == save ? selectedLexer.getValue() : null);
            dialog.showAndWait().ifPresent(lexer::setValue);
        });

        Button run = new Button("Pokreni analize");
        run.setDefaultButton(true);
        run.setOnAction(event -> {
            LanguageSystem<?, ?, ?> language = languageBox.getValue();
            tokens.clear();
            ast.clear();
            semantic.clear();
            generated.clear();
            highlight(source, language, lexer.getValue().id());
            try {
                tokens.setText(tokenText(language, source.getText(), lexer.getValue().id()));
                status.setText(lexer.getValue().id().equals("none")
                        ? "Leksička analiza je isključena." : "Leksička analiza uspešna.");
            } catch (IllegalArgumentException ex) {
                tokens.setText(ex.getMessage());
                status.setText(ex.getMessage());
            }
        });

        Button example = new Button("Učitaj primer");
        example.setOnAction(event -> {
            LanguageSystem<?, ?, ?> language = languageBox.getValue();
            ChoiceDialog<LanguageSystem.Example> dialog = new ChoiceDialog<>(
                    language.examples().getFirst(), language.examples());
            dialog.initOwner(stage);
            dialog.setTitle("Učitaj primer");
            dialog.setHeaderText("Izaberi primer iz resursa projekta");
            dialog.setContentText("Primer:");
            dialog.showAndWait().ifPresent(chosen -> {
                source.replaceText(chosen.source());
                tokens.clear();
                status.setText("Učitan: " + chosen.label() + ". Pokreni analize.");
            });
        });

        // Promena jezika: nova lista lexera, primer tog jezika, odmah pokreni analizu.
        languageBox.valueProperty().addListener((obs, previous, chosen) -> {
            if (chosen == null) return;
            lexer.getItems().setAll(chosen.lexers());
            lexer.setValue(chosen.lexers().getFirst());
            source.replaceText(chosen.sample());
            stage.setTitle(chosen.name() + " - leksička analiza");
            run.fire();
        });

        // Padajući meni jezika se vidi samo ako je priključeno više od jednog jezika.
        Node languagePicker = languages.size() > 1
                ? new HBox(6, new Label("Jezik:"), languageBox) : new Label(first.name());
        HBox toolbar = new HBox(10, languagePicker, configure, run, example);
        toolbar.setPadding(new Insets(10));
        TabPane outputs = new TabPane(tab("Tokeni", tokens), tab("AST", ast),
                tab("Semantika", semantic), tab("Generisanje", generated));
        VirtualizedScrollPane<CodeArea> sourceScroll = new VirtualizedScrollPane<>(source);
        IntegerProperty sourceSize = new SimpleIntegerProperty(14);
        IntegerProperty outputSize = new SimpleIntegerProperty(13);
        sourceSize.addListener((obs, oldSize, size) ->
                source.setStyle("-fx-font-size: " + size + "px;"));
        outputSize.addListener((obs, oldSize, size) -> {
            for (TextArea area : List.of(tokens, ast, semantic, generated)) {
                area.setStyle("-fx-font-family: Consolas; -fx-font-size: " + size + "px;");
            }
        });
        sourceScroll.addEventFilter(ScrollEvent.SCROLL, event -> zoom(event, sourceSize));
        outputs.addEventFilter(ScrollEvent.SCROLL, event -> zoom(event, outputSize));
        SplitPane split = new SplitPane(sourceScroll, outputs);
        split.setDividerPositions(0.5);
        BorderPane root = new BorderPane(split);
        root.setTop(toolbar);
        root.setBottom(status);
        BorderPane.setMargin(status, new Insets(8, 10, 10, 10));
        Scene scene = new Scene(root, 1100, 700);
        scene.getStylesheets().add(getClass().getResource("/editor.css").toExternalForm());
        stage.setTitle(first.name() + " - leksička analiza");
        stage.setScene(scene);
        stage.show();
        run.fire();
    }

    private static ComboBox<LanguageSystem.Choice> choices(List<LanguageSystem.Choice> choices) {
        ComboBox<LanguageSystem.Choice> box = new ComboBox<>();
        box.getItems().addAll(choices);
        box.setValue(choices.getFirst());
        return box;
    }

    private static TextArea outputArea() {
        TextArea area = new TextArea();
        area.setEditable(false);
        area.setStyle("-fx-font-family: Consolas; -fx-font-size: 13px;");
        return area;
    }

    private static Tab tab(String title, TextArea content) {
        Tab tab = new Tab(title, content);
        tab.setClosable(false);
        return tab;
    }

    private static void zoom(ScrollEvent event, IntegerProperty size) {
        if (event.isControlDown() && event.getDeltaY() != 0) {
            size.set(Math.clamp(size.get() + (event.getDeltaY() > 0 ? 1 : -1), 10, 32));
            event.consume();
        }
    }

    private static void highlight(CodeArea source, LanguageSystem<?, ?, ?> language, String lexer) {
        if (source.getLength() == 0) return;
        source.setStyleClass(0, source.getLength(), "plain");
        for (var range : language.highlight(source.getText(), lexer)) {
            source.setStyleClass(range.start(), range.end(), range.style());
        }
    }

    private static <T> String tokenText(LanguageSystem<T, ?, ?> language, String source, String lexer) {
        StringBuilder text = new StringBuilder();
        for (T token : language.lex(source, lexer)) {
            text.append(language.formatToken(token)).append('\n');
        }
        return text.toString();
    }
}
