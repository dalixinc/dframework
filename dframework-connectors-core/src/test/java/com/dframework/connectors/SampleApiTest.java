package com.dframework.connectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The sample API on a free port, and the REST client against it. Nothing leaves this computer. */
class SampleApiTest {

    private final HttpClient client = HttpClient.newHttpClient();

    private RestCall.Response get(SampleApi api, String path) throws Exception {
        return new RestCall("GET", api.base() + path, List.of(), "").send(client);
    }

    @Test
    void servesTheBookshop() throws Exception {
        try (SampleApi api = SampleApi.start(0)) {
            assertThat(api.base()).startsWith("http://127.0.0.1:");

            RestCall.Response health = get(api, "health");
            assertThat(health.status()).isEqualTo(200);
            assertThat(health.body()).isEqualTo("{\"status\":\"ok\"}");
            assertThat(health.headers()).contains(new RestCall.Header("content-type", "application/json; charset=utf-8"));
            assertThat(health.summary()).startsWith("200 OK, in ");

            RestCall.Response books = get(api, "books");
            assertThat(books.body()).startsWith("[\n  {\"id\":1,\"title\":\"Pride and Prejudice\",\"authorId\":1,"
                    + "\"author\":\"Jane Austen\",\"year\":1813,\"genre\":\"Romance\",\"price\":7.99,\"stock\":12}");
            assertThat(books.body().split("\"id\":")).hasSize(Bookshop.BOOKS.size() + 1);

            assertThat(get(api, "books/5/").body()).contains("\"title\":\"A Christmas Carol\"");
            assertThat(get(api, "authors").body()).contains("{\"id\":2,\"name\":\"Charles Dickens\",\"country\":"
                    + "\"England\",\"born\":1812,\"books\":3}");
        }
    }

    @Test
    void answersMissingThingsWithA404InJson() throws Exception {
        try (SampleApi api = SampleApi.start(0)) {
            RestCall.Response missing = get(api, "books/999");
            assertThat(missing.status()).isEqualTo(404);
            assertThat(missing.body()).isEqualTo("{\"error\":\"There's no book 999.\",\"status\":404}");
            assertThat(get(api, "books/x").status()).isEqualTo(404);
            assertThat(get(api, "nothing").body()).contains("Try /api/health");
            RestCall.Response post = new RestCall("POST", api.base() + "books", List.of(), "{\"title\":\"x\"}")
                    .send(client);
            assertThat(post.status()).isEqualTo(405);
            assertThat(post.body()).contains("only reads");
        }
    }

    @Test
    void saysPlainlyWhenThePortIsTaken() throws Exception {
        try (ServerSocket taken = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            assertThatThrownBy(() -> SampleApi.start(taken.getLocalPort()))
                    .hasMessage("Port " + taken.getLocalPort() + " is already in use, perhaps by the sample API "
                            + "started somewhere else. Stop that, or choose another port.");
        }
    }

    @Test
    void saysNothingAnsweredWhenTheApiIsntRunning() throws Exception {
        int port;
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = s.getLocalPort();
        }
        RestCall.Problem p = catchThrowableOfType(RestCall.Problem.class,
                () -> new RestCall("GET", "http://127.0.0.1:" + port + "/api/books", List.of(), "").send(client));
        assertThat(p).hasMessage("Nothing answered at http://127.0.0.1:" + port + ".");
        assertThat(RestCall.DEFAULT_ADDRESS).isEqualTo("http://127.0.0.1:8765/api/books");
    }

    @Test
    void checksTheAddressAndHeadersBeforeSending() {
        assertThatThrownBy(() -> new RestCall("GET", "ftp://x/", List.of(), "").send(client))
                .hasMessageStartingWith("The address should start with http://");
        assertThatThrownBy(() -> new RestCall("GET", "http://exa mple/", List.of(), "").send(client))
                .hasMessageStartingWith("That isn't an address");
        assertThatThrownBy(() -> RestCall.parseHeaders("Accept: text/plain\nno colon here"))
                .hasMessageStartingWith("Header line 2 should look like Name: value");
        assertThatThrownBy(() -> RestCall.parseHeaders("Host: x")).hasMessageContaining("sets the Host header itself");
    }

    @Test
    void hidesSecretsInUnderTheHoodAndTheAuditDetails() throws Exception {
        RestCall call = new RestCall("post", "https://me:pa55word@api.example/v1/x?api_key=k3y&page=2",
                RestCall.parseHeaders("Authorization: Bearer abc.def\nX-Api-Key: zzz999\nAccept: application/json"),
                "{\"a\":1}");
        String shown = call.underTheHood();
        assertThat(shown).startsWith("POST /v1/x?api_key=" + Secrets.HIDDEN + "&page=2 HTTP/1.1\nHost: api.example\n")
                .contains("Authorization: " + Secrets.HIDDEN, "X-Api-Key: " + Secrets.HIDDEN,
                        "Accept: application/json", "Content-Type: application/json", "{\"a\":1}")
                .doesNotContain("abc.def", "zzz999", "pa55word", "k3y");
        assertThat(call.details()).containsExactly(
                org.assertj.core.api.Assertions.entry("method", "POST"),
                org.assertj.core.api.Assertions.entry("address",
                        "https://me:" + Secrets.HIDDEN + "@api.example/v1/x?api_key=" + Secrets.HIDDEN + "&page=2"));
    }
}
