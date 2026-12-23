package cats;

import com.elevenlabs.api.ElevenlabsApiClient;
import com.elevenlabs.api.core.ReconnectingWebSocketListener.ReconnectOptions;
import com.elevenlabs.api.resources.texttospeech.websocket.TextToSpeechConnectOptions;
import com.elevenlabs.api.resources.texttospeech.websocket.TextToSpeechWebSocketClient;
import com.elevenlabs.api.types.CloseConnection;
import com.elevenlabs.api.types.InitializeConnection;
import com.elevenlabs.api.types.SendMessage;
import com.elevenlabs.api.types.SendText;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Text to speech over the ElevenLabs WebSocket: audio is handed over chunk by chunk, as it is generated. */
final class Voice {
    static final int SAMPLE_RATE = 22050;
    static final String MODEL = "eleven_flash_v2_5";
    private static final long SILENCE_LIMIT_SEC = 15;

    private final ElevenlabsApiClient client;

    Voice(ElevenlabsApiClient client) {
        this.client = client;
    }

    /** What arrives from the socket thread: audio, or the end of the stream (error is null if it went well). */
    private record Chunk(byte[] audio, String error) {}

    /** Blocks until the phrase is complete. Returns all of its audio: 16-bit mono PCM. */
    byte[] speak(String voiceId, String text, Consumer<byte[]> onAudio) throws IOException, InterruptedException {
        // Handlers run on the socket thread and must stay fast, so they only fill this queue.
        BlockingQueue<Chunk> chunks = new LinkedBlockingQueue<>();
        ByteArrayOutputStream all = new ByteArrayOutputStream();

        TextToSpeechWebSocketClient socket = client.textToSpeech().textToSpeechWebSocket(voiceId);
        // A phrase is short: if the connection drops, skip it rather than resend half of it.
        socket.reconnectOptions(ReconnectOptions.builder().maxRetries(0).build());
        // The last message may be {"audio":null,"isFinal":true}, and the SDK reads it as an AudioOutput too.
        socket.onSubscribe(message -> message.getAudioOutput()
                .filter(out -> out.getAudio() != null)
                .ifPresent(out -> chunks.add(new Chunk(Base64.getDecoder().decode(out.getAudio()), null))));
        socket.onError(e -> chunks.add(new Chunk(null, String.valueOf(e.getMessage()))));
        socket.onDisconnected(reason -> chunks.add(new Chunk(null,
                reason.getCode() == 1000 ? null : "closed with code " + reason.getCode() + " " + reason.getReason())));
        try {
            socket.realtime(TextToSpeechConnectOptions.builder()
                    .modelId(MODEL)
                    .outputFormat("pcm_" + SAMPLE_RATE)
                    .build()).join();
            socket.sendPublish(SendMessage.of(InitializeConnection.builder().build())).join();
            // The trailing space tells the server that the last word is complete.
            socket.sendPublish(SendMessage.of(SendText.builder().text(text + " ").build())).join();
            socket.sendPublish(SendMessage.of(CloseConnection.builder().build())).join();

            while (true) {
                Chunk chunk = chunks.poll(SILENCE_LIMIT_SEC, TimeUnit.SECONDS);
                if (chunk == null) throw new IOException("no answer for " + SILENCE_LIMIT_SEC + " seconds");
                if (chunk.error != null) throw new IOException(chunk.error);
                if (chunk.audio == null) break;
                all.write(chunk.audio);
                onAudio.accept(chunk.audio);
            }
        } catch (CompletionException e) {
            // "Socket is not open" says little: the reason the server gave is in the queue.
            Chunk reason = chunks.poll(1, TimeUnit.SECONDS);
            throw new IOException(reason != null && reason.error != null ? reason.error : e.getCause().getMessage(), e);
        } finally {
            socket.close();
        }
        if (all.size() == 0) throw new IOException("the server sent no audio");
        return all.toByteArray();
    }
}
