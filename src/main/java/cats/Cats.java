package cats;

import com.elevenlabs.api.ElevenlabsApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import javax.sound.sampled.LineUnavailableException;

/** Gives every role its own voice. Each phrase is generated once, then played from disk. */
final class Cats {
    // Premade voice from the ElevenLabs docs, used when the key may not list voices.
    private static final String DEFAULT_VOICE = "JBFqnCBsd6RMkjVDRZzb";

    private final Voice voice;
    private final List<String> voiceIds;
    private final Path cache;

    Cats(Voice voice, List<String> voiceIds, Path cache) {
        this.voice = voice;
        this.voiceIds = voiceIds;
        this.cache = cache;
    }

    static Cats connect(String apiKey, Path cache) throws InterruptedException {
        Voice voice = new Voice(ElevenlabsApiClient.builder().apiKey(apiKey).build());
        try {
            List<String> ids = premadeVoices("https://api.elevenlabs.io", apiKey);
            if (!ids.isEmpty()) return new Cats(voice, ids, cache);
            System.out.println("No premade voices found, so all cats share one voice.");
        } catch (IOException e) {
            System.out.println("Can't list voices (" + e.getMessage() + "), so all cats share one voice.");
        }
        return new Cats(voice, List.of(DEFAULT_VOICE), cache);
    }

    /**
     * Only premade voices: the free plan can't use Voice Library voices through the API.
     * Plain HTTP, because SDK 1.6.0 can't read this answer: it stores a time in milliseconds in an int.
     */
    static List<String> premadeVoices(String api, String apiKey) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(api + "/v2/voices?category=premade&page_size=100"))
                .header("xi-api-key", apiKey)
                .timeout(Duration.ofSeconds(15))
                .build();
        HttpResponse<byte[]> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
        List<String> ids = new ArrayList<>();
        for (JsonNode voice : new ObjectMapper().readTree(response.body()).path("voices")) {
            if (voice.path("category").asText().equals("premade")) ids.add(voice.path("voice_id").asText());
        }
        Collections.sort(ids); // the same role keeps the same voice between launches
        return ids;
    }

    void say(Line line) throws IOException, InterruptedException, LineUnavailableException {
        String voiceId = voiceIds.get(line.role().ordinal() % voiceIds.size());
        Path file = cacheFile(voiceId, line.text());
        try (Speaker speaker = new Speaker()) {
            if (Files.exists(file)) {
                speaker.accept(Files.readAllBytes(file));
                return;
            }
            long start = System.nanoTime();
            boolean[] first = {true};
            byte[] audio = voice.speak(voiceId, line.text(), chunk -> {
                if (first[0]) System.out.printf("   first audio in %d ms%n", (System.nanoTime() - start) / 1_000_000);
                first[0] = false;
                speaker.accept(chunk);
            });
            save(file, audio);
        }
    }

    Path cacheFile(String voiceId, String text) {
        String key = Voice.MODEL + "|" + Voice.SAMPLE_RATE + "|" + text;
        return cache.resolve(voiceId + "-" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)) + ".pcm");
    }

    /** Written next to the target and then moved, so a stopped program never leaves half a phrase. */
    private void save(Path file, byte[] audio) throws IOException {
        Files.createDirectories(cache);
        Path part = Files.createTempFile(cache, "phrase", ".part");
        Files.write(part, audio);
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
