package cats;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Iterator;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Reads the live state of Pink Office from its local server (server-sent events). */
final class OfficeFeed {
    private static final long RETRY_MS = 3000;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ObjectMapper json = new ObjectMapper();
    private final URI events;

    OfficeFeed(int port) {
        events = URI.create("http://localhost:" + port + "/events");
    }

    /** Never returns on its own: when the office closes, waits for it to come back. */
    void listen(Consumer<JsonNode> onSnapshot) throws InterruptedException {
        boolean waiting = false;
        while (true) {
            try {
                readOnce(onSnapshot, () -> System.out.println("Connected to the office. Listening for cats..."));
                waiting = false;
            } catch (IOException e) {
                if (!waiting) System.out.println("The office is closed (" + events + "). Waiting for it to open...");
                waiting = true;
            }
            Thread.sleep(RETRY_MS);
        }
    }

    void readOnce(Consumer<JsonNode> onSnapshot, Runnable onOpen) throws IOException, InterruptedException {
        HttpResponse<Stream<String>> response =
                http.send(HttpRequest.newBuilder(events).build(), HttpResponse.BodyHandlers.ofLines());
        try (Stream<String> body = response.body()) {
            if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
            onOpen.run();
            String event = "";
            for (Iterator<String> lines = body.iterator(); lines.hasNext(); ) {
                String line = lines.next();
                if (line.startsWith("event: ")) event = line.substring(7);
                if (line.startsWith("data: ") && event.equals("state")) onSnapshot.accept(json.readTree(line.substring(6)));
            }
        } catch (java.io.UncheckedIOException e) {
            throw e.getCause();
        }
    }
}
