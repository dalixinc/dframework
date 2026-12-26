package com.dframework.builder;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class DesignCheckTest {

    private static CartridgeDesign page(List<Widget> widgets, List<Connector> connectors) {
        return CartridgeDesign.blank().withWidgets(widgets).withConnectors(connectors);
    }

    @Test
    void theExamplesAreReadyToRun() {
        for (CartridgeDesign example : Examples.all()) {
            assertThat(DesignCheck.problems(example)).as(example.id()).isEmpty();
        }
        assertThat(DesignCheck.problems(CartridgeDesign.blank())).isEmpty();
    }

    @Test
    void theIconIsOneOfDFrameworks() {
        assertThat(CartridgeDesign.ICONS).first().isEqualTo(CartridgeDesign.DEFAULT_ICON);
        assertThat(CartridgeDesign.ICONS).contains("search", "database", "network").doesNotHaveDuplicates();
        assertThat(DesignCheck.problems(CartridgeDesign.blank().with("icon", "search"))).isEmpty();
        assertThat(DesignCheck.problems(CartridgeDesign.blank().with("icon", "unicorn"))).containsExactly(
                "The Cartridge's icon, unicorn, isn't one of DFramework's. Pick one under Cartridge.");
    }

    @Test
    void namesMustBeUsableAndTheirOwn() {
        assertThat(DesignCheck.problems(CartridgeDesign.blank().with("id", "Book Finder").with("name", " ")))
                .containsExactly("The Cartridge's id should be small letters, digits and hyphens, starting with a "
                        + "letter, such as book-finder.", "The Cartridge needs a name.");
        assertThat(DesignCheck.problems(page(List.of(new Widget("a", WidgetKind.TEXT), new Widget("a",
                WidgetKind.HEADING), new Widget("1st", WidgetKind.TEXT)), List.of(new Connector("a",
                ConnectorKind.SQL))))).containsExactly(
                "Two widgets are called a. Each needs its own name.",
                "The widget called \"1st\" needs a name that starts with a letter, then letters, digits, hyphens or "
                        + "underscores, such as title.",
                "Two things are called a. Each widget and connector needs its own name.");
    }

    @Test
    void aButtonMustSayWhatItDoes() {
        List<String> problems = DesignCheck.problems(page(List.of(
                new Widget("b1", WidgetKind.BUTTON),
                new Widget("b2", WidgetKind.BUTTON, Map.of("connector", "nope", "show", "t")),
                new Widget("b3", WidgetKind.BUTTON, Map.of("connector", "q", "show", "f")),
                new Widget("b4", WidgetKind.BUTTON, Map.of("action", "message")),
                new Widget("b5", WidgetKind.BUTTON, Map.of("action", "open")),
                new Widget("b6", WidgetKind.BUTTON, Map.of("action", "clear")),
                new Widget("f", WidgetKind.FIELD)), List.of(new Connector("q", ConnectorKind.SQL))));
        assertThat(problems).containsExactly(
                "The button b1 runs a connector, but doesn't say which. Choose one under Connector.",
                "The button b1 doesn't say where to show what comes back. Choose a table or output under Show in.",
                "The button b2 runs nope, and there's no connector called that.",
                "The button b2 shows what comes back in t, and there's no widget called that.",
                "The button b3 shows what comes back in f, which is a field. Choose a table or output.",
                "The button b4 shows a message, but there are no words in it yet.",
                "The button b5 opens a Cartridge, but doesn't say which, such as com.dframework.dig.");
    }

    @Test
    void aConnectorMayUseOnlyWidgetsWithValues() {
        List<String> problems = DesignCheck.problems(page(List.of(new Widget("t", WidgetKind.TABLE),
                new Widget("c", WidgetKind.CHOICE, Map.of("options", " , "))), List.of(
                new Connector("q", ConnectorKind.SQL, Map.of("sql", "SELECT * FROM books WHERE title = '{c}' "
                        + "OR title = {t} OR {gone}")))));
        assertThat(problems).containsExactly(
                "The choice c has no options. Write them with commas between.",
                "The connector q has {c} inside quotes, where it can't go. Write it outside them, such as "
                        + "'%' || {c} || '%'.",
                "The connector q uses {t}, which is a table. Only fields, choices and switches have values.",
                "The connector q uses {gone}, and there's no widget called gone.");
    }

    @Test
    void oneUnderTheHoodIsEnough() {
        assertThat(DesignCheck.problems(page(List.of(new Widget("h1", WidgetKind.UNDER_THE_HOOD),
                new Widget("h2", WidgetKind.UNDER_THE_HOOD)), List.of()))).containsExactly(
                "There's more than one Under the hood. One is enough: it shows what every button runs.");
    }

    @Test
    void aKeyMustNotBeInTheFile() {
        Connector written = new Connector("r", ConnectorKind.REST, Map.of("headers",
                "Accept: application/json\nAuthorization: Bearer abc123"));
        assertThat(DesignCheck.problems(page(List.of(), List.of(written)))).containsExactly(
                "The connector r has a key in its Authorization header. Write {env:NAME} instead, and set the "
                        + "environment variable NAME, so the key isn't in the file.");
        Connector fromEnvironment = written.with("headers", "Authorization: Bearer {env:SHOP_TOKEN}");
        assertThat(DesignCheck.problems(page(List.of(), List.of(fromEnvironment)))).isEmpty();
        assertThat(DesignCheck.problems(page(List.of(), List.of(written.with("headers", "no colon")
                .with("address", "ftp://x"))))).containsExactly(
                "The connector r needs an address that starts with http:// or https://.",
                "The connector r: Header line 1 should look like Name: value, such as Accept: application/json.");
    }

    @Test
    void aFieldsCheckIsTheSameInEitherToolkit() {
        var required = DesignCheck.validator("required", "Title").orElseThrow();
        assertThat(required.validate("  ")).contains("Title needs something in it.");
        assertThat(required.validate("Emma")).isEmpty();
        var number = DesignCheck.validator("number", "").orElseThrow();
        assertThat(number.validate("3.5")).isEmpty();
        assertThat(number.validate("two")).contains("This should be a number, such as 12 or 3.5.");
        assertThat(DesignCheck.validator("email", "Email")).isPresent();
        assertThat(DesignCheck.validator("", "Title")).isEmpty();
    }

    @Test
    void aConnectorReadsTheWidgetsItNames() {
        Connector sql = new Connector("books", ConnectorKind.SQL).with("sql",
                "SELECT * FROM books WHERE title LIKE {title} AND stock > {min}");
        assertThat(DesignCheck.reads(sql)).containsExactly("title", "min");
        Connector rest = new Connector("api", ConnectorKind.REST).with("address", "http://localhost/books/{book}")
                .with("headers", "X-Who: {who}").with("body", "");
        assertThat(DesignCheck.reads(rest)).containsExactly("book", "who");
    }

    @Test
    void aButtonShowsOnlyWhatItsActionUses() {
        Widget run = new Widget("go", WidgetKind.BUTTON, Map.of("action", "run"));
        Widget say = new Widget("say", WidgetKind.BUTTON, Map.of("action", "message"));
        java.util.function.BiFunction<Widget, String, Boolean> shows = (w, name) -> DesignCheck.shows(w,
                WidgetKind.BUTTON.properties().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow());
        assertThat(shows.apply(run, "connector")).isTrue();
        assertThat(shows.apply(run, "message")).isFalse();
        assertThat(shows.apply(say, "message")).isTrue();
        assertThat(shows.apply(say, "connector")).isFalse();
        assertThat(shows.apply(say, "label")).isTrue();
        Widget field = new Widget("title", WidgetKind.FIELD);
        assertThat(field.kind().properties()).allMatch(p -> DesignCheck.shows(field, p));
    }
}
