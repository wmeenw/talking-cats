package cats;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class Main {
    private static final int MAX_WAITING = 5; // in a busy office, late phrases are dropped, not piled up

    private static final List<String> DEMO = List.of(
            "[]",
            "[{'id':'1','kind':'po-java-coder'}]",
            "[{'id':'1','kind':'po-java-coder'},{'id':'2','kind':'po-debugger'}]",
            "[{'id':'1','kind':'po-java-coder','ask':true},{'id':'2','kind':'po-debugger'}]",
            "[{'id':'1','kind':'po-java-coder'},{'id':'2','kind':'po-debugger','isDone':true}]",
            "[{'id':'1','kind':'po-java-coder','isDone':true},{'id':'3','kind':'po-reviewer'}]",
            "[{'id':'3','kind':'po-reviewer','isDone':true}]");

    public static void main(String[] args) throws Exception {
        boolean demo = args.length == 1 && args[0].equals("--demo");
        if (args.length > 0 && !demo) {
            System.out.println("Usage: java -jar talking-cats.jar [--demo]");
            System.exit(2);
        }

        Cats cats = null;
        String key = System.getenv("ELEVENLABS_API_KEY");
        if (key == null || key.isBlank()) {
            System.out.println("ELEVENLABS_API_KEY is not set: the cats will only write, not talk.");
        } else {
            Path cache = Path.of(System.getProperty("user.home"), ".cache", "talking-cats");
            cats = Cats.connect(key, cache);
        }

        // One thread, so cats never talk over each other.
        ThreadPoolExecutor mouth = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(demo ? 100 : MAX_WAITING), new ThreadPoolExecutor.DiscardPolicy());
        OfficeWatcher watcher = new OfficeWatcher();

        if (demo) {
            ObjectMapper json = new ObjectMapper();
            for (String step : DEMO) {
                JsonNode snapshot = json.readTree("{\"cats\":" + step.replace('\'', '"') + "}");
                for (Line line : watcher.next(snapshot)) say(line, cats, mouth);
            }
            mouth.shutdown();
            mouth.awaitTermination(2, TimeUnit.MINUTES);
            System.exit(0); // the SDK's HTTP threads would keep the program alive
        }

        Cats speakers = cats;
        String port = System.getenv().getOrDefault("PINK_OFFICE_PORT", "4747");
        new OfficeFeed(Integer.parseInt(port)).listen(s -> watcher.next(s).forEach(line -> say(line, speakers, mouth)));
    }

    private static void say(Line line, Cats cats, ThreadPoolExecutor mouth) {
        mouth.execute(() -> {
            System.out.println("🐱 " + line.role().name().toLowerCase() + ": " + line.text());
            if (cats == null) return;
            try {
                cats.say(line);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                System.out.println("   (lost its voice: " + e.getMessage() + ")");
            }
        });
    }
}
