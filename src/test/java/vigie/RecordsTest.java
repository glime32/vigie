package vigie;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class RecordsTest {

    @TempDir
    Path folder;

    private Records open() throws Exception {
        return new Records(folder.resolve("vigie.db"), Logger.getAnonymousLogger());
    }

    @Test
    void aVisitIsWrittenOnceHoweverOftenItIsUpdated() throws Exception {
        ZonedDateTime now = ZonedDateTime.now();
        long start = now.toEpochSecond() - 5 * 86_400;
        Records r = open();
        for (int minute = 0; minute <= 3; minute++)
            r.visit(new Report.Visit("a", start, start + minute * 60, "world", 5, 6, 20, 15, 0, true));
        r.unknown(new Report.Unknown(start + 30, "a", "rtp"));
        r.close();

        Records again = open();
        Report report = again.report(now).get();
        assertEquals(1, report.newcomers());
        assertEquals(1, report.lost());
        assertEquals(new Report.Step("1", 1, 1), report.steps().get(0));
        assertEquals(new Report.Step("5", 1, 0), report.steps().get(1));
        assertEquals(List.of(new Report.Typed("rtp", 1)), report.typed());

        again.forgetBefore(now.toEpochSecond() - 86_400);
        assertEquals(0, again.report(now).get().newcomers());
        again.close();
    }

    @Test
    void onlyTheNameOfACommandIsKept() {
        assertEquals("login", Visits.name("login hunter2"));
        assertEquals("home", Visits.name("  HOME base"));
        assertEquals(24, Visits.name("x".repeat(300)).length());
    }
}
