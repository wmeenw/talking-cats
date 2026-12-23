package cats;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Compares each office snapshot with the previous one and turns the changes into phrases. */
final class OfficeWatcher {
    private record Seen(boolean done, boolean asking) {}

    private Map<String, Seen> last; // null until the first snapshot

    List<Line> next(JsonNode snapshot) {
        Map<String, Seen> now = new HashMap<>();
        List<Line> lines = new ArrayList<>();
        for (JsonNode cat : snapshot.path("cats")) {
            String id = cat.path("id").asText();
            Role role = Role.of(cat.path("kind").asText());
            Seen seen = new Seen(cat.path("isDone").asBoolean(), cat.path("ask").asBoolean());
            now.put(id, seen);
            if (last == null) continue; // cats already in the office at launch stay quiet

            Seen before = last.get(id);
            boolean started = !seen.done && (before == null || before.done);
            if (started && role != Role.DIRECTOR) lines.add(new Line(role, role.start));
            if (seen.asking && (before == null || !before.asking)) lines.add(new Line(role, Role.QUESTION));
            if (seen.done && before != null && !before.done) lines.add(new Line(role, role.done));
        }
        last = now;
        return lines;
    }
}
