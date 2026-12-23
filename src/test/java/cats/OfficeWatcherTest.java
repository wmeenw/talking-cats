package cats;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class OfficeWatcherTest {
    private final OfficeWatcher watcher = new OfficeWatcher();

    private List<String> next(String cats) throws Exception {
        String json = "{\"cats\":" + cats.replace('\'', '"') + "}";
        return watcher.next(new ObjectMapper().readTree(json)).stream().map(Line::text).toList();
    }

    @Test
    void catsAlreadyInTheOfficeStayQuiet() throws Exception {
        assertEquals(List.of(), next("[{'id':'1','kind':'po-tutor'},{'id':'2','kind':'po-tester','isDone':true}]"));
    }

    @Test
    void speaksOnceForEachChange() throws Exception {
        next("[]");
        String working = "[{'id':'1','kind':'office-java-coder'}]";
        String asking = "[{'id':'1','kind':'office-java-coder','ask':true}]";
        String done = "[{'id':'1','kind':'office-java-coder','isDone':true}]";

        assertEquals(List.of(Role.CODER.start), next(working));
        assertEquals(List.of(), next(working));
        assertEquals(List.of(Role.QUESTION), next(asking));
        assertEquals(List.of(), next(asking));
        assertEquals(List.of(Role.CODER.done), next(done));
        assertEquals(List.of(), next(done));
        assertEquals(List.of(Role.CODER.start), next(working)); // called again
        assertEquals(List.of(), next("[]"));
    }

    @Test
    void taskTextIsNeverSpoken() throws Exception {
        next("[]");
        assertEquals(List.of(Role.HELPER.start),
                next("[{'id':'1','kind':'general-purpose','desc':'secret plan','status':'edits secret.txt'}]"));
    }

    @Test
    void directorOnlyAsks() throws Exception {
        next("[]");
        assertEquals(List.of(), next("[{'id':'director','kind':'office-director'}]"));
        assertEquals(List.of(Role.QUESTION), next("[{'id':'director','kind':'office-director','ask':true}]"));
    }

    @Test
    void securityReviewerIsNotAPlainReviewer() {
        assertEquals(Role.SECURITY, Role.of("po-security-reviewer"));
        assertEquals(Role.REVIEWER, Role.of("po-assignment-reviewer"));
    }
}
