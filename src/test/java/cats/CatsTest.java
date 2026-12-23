package cats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CatsTest {
    private HttpServer server;
    private String api;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v2/voices", exchange -> {
            boolean known = "test-key".equals(exchange.getRequestHeaders().getFirst("xi-api-key"));
            // The big number is what SDK 1.6.0 fails on.
            byte[] body = """
                    {"voices":[
                      {"voice_id":"b","category":"premade","fine_tuning":{"next_max_verification_attempts_reset_unix_ms":1700000000000}},
                      {"voice_id":"x","category":"professional"},
                      {"voice_id":"a","category":"premade"}]}""".getBytes();
            exchange.sendResponseHeaders(known ? 200 : 401, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        api = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void listsOnlyPremadeVoices() throws Exception {
        assertEquals(List.of("a", "b"), Cats.premadeVoices(api, "test-key"));
    }

    @Test
    void reportsRefusedKey() {
        assertEquals("HTTP 401", assertThrows(IOException.class, () -> Cats.premadeVoices(api, "wrong")).getMessage());
    }
}
