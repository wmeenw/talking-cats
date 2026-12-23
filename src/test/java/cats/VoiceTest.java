package cats;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.elevenlabs.api.ElevenlabsApiClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Talks to a local stand-in for the ElevenLabs WebSocket, so no key or credits are needed. */
class VoiceTest {
    private final List<String> texts = new CopyOnWriteArrayList<>();
    private final CountDownLatch started = new CountDownLatch(1);
    private volatile String path;
    private volatile String key;
    private volatile boolean refuse;
    private WebSocketServer server;
    private Voice voice;

    @BeforeEach
    void startServer() throws Exception {
        server = new WebSocketServer(new InetSocketAddress("127.0.0.1", 0)) {
            @Override
            public void onOpen(WebSocket socket, ClientHandshake handshake) {
                path = handshake.getResourceDescriptor();
                key = handshake.getFieldValue("xi-api-key");
                if (refuse) socket.close(1008, "quota_exceeded");
            }

            @Override
            public void onMessage(WebSocket socket, String message) {
                String text;
                try {
                    text = new ObjectMapper().readTree(message).path("text").asText();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                texts.add(text);
                if (!text.isEmpty()) return;
                socket.send(audio(1, 2, 3));
                socket.send(audio(4));
                socket.send("{\"audio\":null,\"isFinal\":true}");
                socket.close(1000);
            }

            @Override public void onClose(WebSocket socket, int code, String reason, boolean remote) {}
            @Override public void onError(WebSocket socket, Exception e) {}
            @Override public void onStart() { started.countDown(); }
        };
        server.start();
        assertTrue(started.await(5, TimeUnit.SECONDS));
        voice = new Voice(ElevenlabsApiClient.builder()
                .apiKey("test-key")
                .url("http://127.0.0.1:" + server.getPort())
                .build());
    }

    @AfterEach
    void stopServer() throws Exception {
        server.stop(1000);
    }

    private static String audio(int... bytes) {
        byte[] data = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++) data[i] = (byte) bytes[i];
        return "{\"audio\":\"" + Base64.getEncoder().encodeToString(data) + "\"}";
    }

    @Test
    void streamsAudioChunkByChunk() throws Exception {
        List<byte[]> chunks = new ArrayList<>();

        byte[] all = voice.speak("cat-voice", "Meow.", chunks::add);

        assertArrayEquals(new byte[] {1, 2, 3, 4}, all);
        assertEquals(2, chunks.size());
        assertEquals(List.of(" ", "Meow. ", ""), texts);
        assertEquals("test-key", key);
        assertTrue(path.startsWith("/v1/text-to-speech/cat-voice/stream-input?"), path);
        assertTrue(path.contains("model_id=" + Voice.MODEL) && path.contains("output_format=pcm_22050"), path);
    }

    @Test
    void reportsWhyTheServerRefused() {
        refuse = true;
        IOException e = assertThrows(IOException.class, () -> voice.speak("cat-voice", "Meow.", chunk -> {}));
        assertTrue(e.getMessage().contains("quota_exceeded"), e.getMessage());
    }
}
