package com.dframework.office.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.json.Json;
import com.dframework.core.login.WebLogin.Reach;
import com.dframework.dpaint.exported.WebLoginCheck;
import com.dframework.office.OfficeInfo;
import com.dframework.office.numeri.BookFile;
import com.dframework.office.numeri.Marks;
import com.dframework.office.numeri.Workbook;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DNumeri's part of Office's web server, used as its browser version uses it. */
class NumeriWebTest {

    @TempDir
    Path folder;

    private final HttpClient client = HttpClient.newHttpClient();
    private OfficeWeb web;

    @BeforeEach
    void start() throws Exception {
        web = OfficeWeb.start(new OfficeWeb.Options(0, true, Reach.LOCAL, Optional.of(folder), false), Clock.systemUTC(),
                WebLoginCheck.logins(OfficeInfo.PROGRAM, folder.resolve("logins")), WebLoginCheck.NO_OWNER);
    }

    @AfterEach
    void stop() {
        web.close();
    }

    private HttpResponse<byte[]> post(String route, byte[] body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(web.url() + "office-api/book/" + route)).header(VerbaApi.HEADER, "1")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> json(String route, byte[] body, int status) throws Exception {
        HttpResponse<byte[]> response = post(route, body);
        String words = new String(response.body(), StandardCharsets.UTF_8);
        assertThat(response.statusCode()).as(words).isEqualTo(status);
        return (Map<String, Object>) Json.parse(words);
    }

    private Map<String, Object> json(String route, Object asked) throws Exception {
        return json(route, Json.write(asked).getBytes(StandardCharsets.UTF_8), 200);
    }

    private String blank() throws Exception {
        return (String) json("start", Map.of()).get("id");
    }

    private static Map<String, Object> action(Object... all) {
        Map<String, Object> action = new LinkedHashMap<>();
        action.put("do", all[0]);
        for (int i = 1; i < all.length; i += 2) {
            action.put((String) all[i], all[i + 1]);
        }
        return action;
    }

    private Map<String, Object> act(String id, Map<?, ?>... actions) throws Exception {
        return json("do?id=" + id, Map.of("actions", Arrays.asList(actions), "rows", List.of(0, 20), "columns", List.of(0, 8)));
    }

    /** Types these down a column from the cell that's selected. */
    private Map<String, Object> down(String id, String... values) throws Exception {
        Map<String, Object> state = null;
        for (String each : values) {
            state = act(id, action("begin"), action("type", "text", each), action("next"));
        }
        return state;
    }

    private Workbook saved(String id) throws Exception {
        HttpResponse<byte[]> file = post("file?as=ODS&id=" + id, new byte[0]);
        assertThat(file.statusCode()).isEqualTo(200);
        return new Workbook(BookFile.read(file.body()).book());
    }

    private static List<?> ops(Map<?, ?> state) {
        return ((List<?>) state.get("parts")).stream().filter(part -> ((Map<?, ?>) part).containsKey("ops"))
                .flatMap(part -> ((List<?>) ((Map<?, ?>) part).get("ops")).stream()).toList();
    }

    @Test
    void whatsTypedIsWorkedOutDrawnAndSaved() throws Exception {
        String id = blank();
        Map<String, Object> state = down(id, "0.1", "0.2", "=A1+A2");
        assertThat(ops(state)).anySatisfy(op -> assertThat(op.toString()).startsWith("[w").endsWith("0.3]"));
        assertThat(state).containsEntry("unsaved", true).containsEntry("place", "A4");
        assertThat(act(id, action("goTo", "place", "a1:a3")).get("status").toString()).startsWith("Sum 0.6").contains("Count 3");
        assertThat(saved(id).shown(0, 2, 0, Marks.POINT)).isEqualTo("0.3");
        assertThat(json("saved?id=" + id, Map.of("name", "sums.ods"))).containsEntry("name", "sums.ods").containsEntry("unsaved", false);
    }

    /** The parts that are drawn already aren't sent again, and the lines between cells are few enough to send. */
    @Test
    void onlyWhatChangedIsSent() throws Exception {
        String id = blank();
        Map<String, Object> state = down(id, "one");
        Map<String, Object> have = new LinkedHashMap<>();
        ((List<?>) state.get("parts")).forEach(part -> have.put((String) ((Map<?, ?>) part).get("name"), ((Map<?, ?>) part).get("key")));
        assertThat(have).hasSizeGreaterThan(1);
        assertThat(ops(state)).hasSizeLessThan(200);
        Map<String, Object> asked = Map.of("rows", List.of(0, 20), "columns", List.of(0, 8), "have", have, "version", state.get("version"));
        Map<String, Object> moved = new LinkedHashMap<>(asked);
        moved.put("actions", List.of(action("move", "to", "DOWN")));
        Map<String, Object> after = json("do?id=" + id, moved);
        assertThat(ops(after)).isEmpty();
        assertThat(after).doesNotContainKey("widths").containsEntry("version", state.get("version"));
        moved.put("actions", List.of(action("type", "text", "two")));
        after = json("do?id=" + id, moved);
        assertThat(((List<?>) after.get("parts")).stream().filter(part -> ((Map<?, ?>) part).containsKey("ops"))).as("only the part it's in").hasSize(1);
    }

    @Test
    void asksOnceWhatADateMeans() throws Exception {
        String id = blank();
        Map<String, Object> state = act(id, action("begin"), action("type", "text", "3/4/2026"), action("next"));
        Map<?, ?> asked = (Map<?, ?>) ((List<?>) state.get("asked")).get(0);
        assertThat(asked.get("title")).isEqualTo("Which Date Is It?");
        assertThat((List<?>) asked.get("choices")).hasSize(3);
        Map<String, Object> answer = action("means", "ask", asked.get("ask"), "text", asked.get("text"), "sheet", asked.get("sheet"), "row", asked.get("row"),
                "column", asked.get("column"), "chosen", 0);
        state = act(id, answer);
        assertThat((List<?>) state.get("asked")).isEmpty();
        assertThat(state).as("the next cell is still the one that's selected").containsEntry("place", "A2");
        assertThat(act(id, action("type", "text", "=MONTH(A1)"))).as("the 3rd of April").containsEntry("cell", "4");
        String other = blank();
        assertThat((List<?>) down(other, "5/6/2026").get("asked")).as("it's known in the next workbook too").isEmpty();
    }

    /** What can't be typed is still there to be put right, and what came after it isn't put in the wrong cell. */
    @Test
    void whatCantBeTypedIsGivenBack() throws Exception {
        String id = blank();
        Map<String, Object> state = act(id, action("begin"), action("type", "text", "=1+"), action("next"), action("begin"), action("type", "text", "5"));
        assertThat(state).containsEntry("refused", "=1+").containsEntry("place", "A1").containsEntry("unsaved", false).containsKey("home");
        assertThat(state.get("problem").toString()).isNotEmpty();
        assertThat(act(id, action("cancel"))).containsEntry("problem", "").doesNotContainKey("home");
    }

    /** Another sheet can be looked at in the middle of a formula. */
    @Test
    void aFormulaGoesWhereItWasStarted() throws Exception {
        String id = blank();
        act(id, action("addSheet"), action("select", "row", 0, "column", 0), action("type", "text", "7"), action("sheet", "sheet", 0), action("select", "row", 4, "column", 1), action("begin"));
        Map<String, Object> state = act(id, action("sheet", "sheet", 1));
        assertThat(state.get("home")).isEqualTo(Map.of("sheet", 0L, "row", 4L, "column", 1L));
        assertThat(((Map<?, ?>) ((List<?>) state.get("sheets")).get(1)).get("quoted")).isEqualTo("Sheet2");
        state = act(id, action("type", "text", "=Sheet2!A1*2"));
        assertThat(state).containsEntry("sheet", 0L).containsEntry("place", "B5").containsEntry("cell", "14").containsEntry("editing", "=Sheet2!A1*2");
    }

    @Test
    void copyingAndPastingKeepsFormulas() throws Exception {
        String id = blank();
        act(id, action("type", "text", "2"), action("move", "to", "RIGHT"), action("type", "text", "=A1*10"));
        String text = (String) json("copied?id=" + id, Map.of()).get("text");
        assertThat(text.strip()).isEqualTo("20");
        act(id, action("move", "to", "DOWN"), action("select", "row", 1, "column", 0), action("type", "text", "3"), action("move", "to", "RIGHT"));
        assertThat(json("paste?id=" + id, Map.of("text", text))).containsEntry("editing", "=A2*10").containsEntry("cell", "30");
        json("copied?id=" + id, Map.of());
        assertThat(json("paste?id=" + id, Map.of("text", "x\ty\n3/4/2026\t1")).get("note").toString()).contains("read in two ways");
        assertThat(json("paste?id=" + id, Map.of("text", "")).get("note").toString()).contains("nothing on the clipboard");
    }

    @Test
    void aCsvFileIsLookedAtBeforeItsOpened() throws Exception {
        byte[] file = "Item;Price\nCaf\u00e9;1,5\n00123;2,50\n".getBytes(Charset.forName("windows-1252"));
        Map<String, Object> look = json("look?name=list.csv", file, 200);
        assertThat(look).containsEntry("kind", "CSV").containsEntry("separator", "SEMICOLON").containsEntry("damaged", false);
        assertThat(look.get("rows").toString()).contains("[Caf\u00e9, 1,5]");
        assertThat(json("look?name=list.csv&separator=COMMA&encoding=0", file, 200)).containsEntry("damaged", true);
        Map<String, Object> opened = json("open?name=list.csv&separator=SEMICOLON&encoding=" + look.get("encoding") + "&decimal=COMMA", file, 200);
        String id = (String) opened.get("id");
        assertThat(opened).containsEntry("kind", "CSV").containsEntry("message", "");
        Workbook book = saved(id);
        assertThat(book.shown(0, 2, 0, Marks.POINT)).isEqualTo("00123");
        assertThat(book.shown(0, 2, 1, Marks.POINT)).isEqualTo("2.50");
        // Cut short in the middle of a letter, it doesn't look like the wrong encoding.
        byte[] cut = Arrays.copyOf("a,b\nna\u00efve,\u00e9".getBytes(StandardCharsets.UTF_8), 12);
        assertThat(json("look?name=x.csv&more=yes", cut, 200)).containsEntry("damaged", false).containsEntry("encoding", 0L);
    }

    @Test
    void savingAsCsvAsksWhatHasToBeAsked() throws Exception {
        String id = blank();
        act(id, action("bold"), action("type", "text", "'+44 20 7946 0000"), action("next"), action("type", "text", "=1+1"));
        List<?> asked = (List<?>) json("questions?as=CSV&id=" + id, Map.of()).get("questions");
        assertThat(asked).extracting(each -> ((Map<?, ?>) each).get("id").toString()).containsExactly("values", "risky");
        assertThat(((Map<?, ?>) asked.get(1)).get("words").toString()).contains("A1").doesNotContain("A2");
        assertThat(new String(post("file?as=CSV&guard=AS_IS&id=" + id, new byte[0]).body(), StandardCharsets.UTF_8)).isEqualTo("+44 20 7946 0000\r\n2\r\n");
        assertThat(new String(post("file?as=CSV&guard=QUOTE&id=" + id, new byte[0]).body(), StandardCharsets.UTF_8)).isEqualTo("'+44 20 7946 0000\r\n2\r\n");
        json("saved?id=" + id, Map.of("name", "phones.csv"));
        assertThat((List<?>) json("questions?as=CSV&over=yes&id=" + id, Map.of()).get("questions")).as("only once for the same file").isEmpty();
        assertThat(new String(post("file?as=CSV&id=" + id, new byte[0]).body(), StandardCharsets.UTF_8)).as("and it's saved the same way").startsWith("'+44");
        assertThat((List<?>) json("questions?as=ODS&id=" + id, Map.of()).get("questions")).isEmpty();
    }

    @Test
    void sortsFreezesAndSetsSizes() throws Exception {
        String id = blank();
        assertThat(json("sortable?id=" + id, Map.of())).containsKey("note");
        down(id, "Name", "pear", "apple");
        Map<String, Object> sortable = json("sortable?id=" + id, Map.of());
        assertThat(sortable).containsEntry("name", "A1:A3").containsEntry("headings", List.of("Name"));
        act(id, action("sort", "by", List.of(Map.of("column", 0, "down", false)), "heading", true));
        assertThat(saved(id).shown(0, 1, 0, Marks.POINT)).isEqualTo("apple");
        Map<String, Object> state = act(id, action("select", "row", 1, "column", 1), action("freeze"), action("width", "column", 2, "points", 100), action("height", "row", 3, "points", 40));
        assertThat(state.get("frozen")).hasToString("[1, 1]");
        assertThat(state.get("widths")).hasToString("[[2, 1, 100.0]]");
        assertThat(state.get("heights")).hasToString("[[3, 1, 40.0]]");
        assertThat((List<?>) state.get("across")).as("what stays, and what scrolls").hasSize(2);
        assertThat(((List<?>) state.get("parts")).stream().map(part -> ((Map<?, ?>) part).get("name").toString())).contains("0,0,0,0", "1,1,39,19");
    }

    /** The last cell there is, which would be a long way to draw from the first. */
    @Test
    void theEndOfTheSheetIsDrawnFromItsOwnCorner() throws Exception {
        String id = blank();
        Map<String, Object> state = json("do?id=" + id, Map.of("actions", List.of(action("goTo", "place", "XFD1048576"), action("type", "text", "end")),
                "rows", List.of(1048550, 1048575), "columns", List.of(16370, 16383)));
        assertThat(ops(state)).filteredOn(op -> op.toString().endsWith("end]")).singleElement()
                .satisfies(op -> assertThat(((Number) ((List<?>) op).get(4)).doubleValue()).isLessThan(700));
        assertThat(json("do?id=" + id, Map.of("actions", List.of(), "rows", List.of(0, 1e300), "columns", List.of(-5, 1e300)))).containsKey("parts");
    }

    @Test
    void theSampleComesBackAndPrints() throws Exception {
        byte[] sample = Files.readAllBytes(Path.of("../docs/office/dnumeri-sample.ods"));
        Map<String, Object> opened = json("open?name=dnumeri-sample.ods", sample, 200);
        String id = (String) opened.get("id");
        assertThat(opened).containsEntry("message", "").containsEntry("manySheets", true).containsEntry("unsaved", false);
        assertThat(saved(id).book()).isEqualTo(BookFile.read(sample).book());
        for (String all : List.of("", "&all=yes")) {
            HttpResponse<byte[]> pdf = post("pdf?id=" + id + all, new byte[0]);
            assertThat(new String(pdf.body(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
            // A Mac's own emoji can't go in a PDF, and then DNumeri says so.
            assertThat(URLDecoder.decode(pdf.headers().firstValue("X-Notes").orElseThrow(), StandardCharsets.UTF_8))
                    .isIn("", "No font on this computer has these, so there's a question mark for each:\n\uD83D\uDE00");
        }
        assertThat(act(id, action("page", "paper", "A3", "sideways", true, "margins", List.of(1, 1, 1, 1), "fit", false, "lines", true)).get("page").toString())
                .contains("paper=A3", "sideways=true", "lines=true", "fit=false");
    }

    @Test
    void nonsenseIsRefusedAndTheWorkbookStays() throws Exception {
        String id = blank();
        act(id, action("type", "text", "still here"));
        assertThat(json("open?name=x.xlsx", "PK\u0003\u0004".getBytes(StandardCharsets.ISO_8859_1), 422).get("error").toString()).contains("Excel");
        assertThat(json("look?name=x.pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII), 422).get("error").toString()).contains("PDF");
        assertThat(json("do?id=" + id, "{\"actions\":[{\"do\":\"dance\"}]}".getBytes(StandardCharsets.UTF_8), 400)).containsKey("error");
        assertThat(json("do?id=" + id, "{\"actions\":[{\"do\":\"select\",\"row\":1e300,\"column\":-1e300}]}".getBytes(StandardCharsets.UTF_8), 200)).containsEntry("place", "A1048576");
        assertThat(post("do?id=nobody", new byte[0]).statusCode()).isEqualTo(410);
        assertThat(json("pdf?id=" + blank(), new byte[0], 422).get("error").toString()).contains("nothing to print");
        assertThat(saved(id).shown(0, 0, 0, Marks.POINT)).isEqualTo("still here");
    }

    @Test
    void eachPersonHasTheirOwnWorkbooks() throws Exception {
        String before = blank();
        WebLoginCheck.Browser owner = new WebLoginCheck.Browser(web.url(), "office-api/", VerbaApi.HEADER);
        owner.turnOn("Dana");
        assertThat(owner.post("book/here?id=" + before, Map.of()).statusCode()).as("it's still there").isEqualTo(200);
        owner.press("add", "added", "Sam", "level", "User", "first", WebLoginCheck.PASSWORD, "firstAgain", WebLoginCheck.PASSWORD);
        WebLoginCheck.Browser sam = new WebLoginCheck.Browser(web.url(), "office-api/", VerbaApi.HEADER);
        assertThat(sam.post("book/start", Map.of()).statusCode()).as("not without logging in").isEqualTo(401);
        sam.logIn("Sam");
        for (String route : List.of("here?", "file?as=ODS&", "pdf?", "copied?", "sortable?", "questions?as=CSV&", "do?", "saved?", "paste?", "close?")) {
            assertThat(sam.post("book/" + route + "id=" + before, Map.of("actions", List.of(), "name", "mine.ods", "text", "x")).statusCode()).as(route)
                    .isEqualTo(route.equals("close?") ? 200 : 410);
        }
        assertThat(owner.post("book/here?id=" + before, Map.of()).statusCode()).as("Sam couldn't close it").isEqualTo(200);
    }
}
