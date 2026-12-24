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

    private static final Records.Before NOTHING = (from, to) -> Records.Past.NONE;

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
        Report report = again.report(now, NOTHING).get();
        assertEquals(1, report.newcomers());
        assertEquals(1, report.lost());
        assertEquals(new Report.Step("1", 1, 1), report.steps().get(0));
        assertEquals(new Report.Step("5", 1, 0), report.steps().get(1));
        assertEquals(List.of(new Report.Typed("rtp", 1)), report.typed());

        again.forgetBefore(now.toEpochSecond() - 86_400);
        assertEquals(0, again.report(now, NOTHING).get().newcomers());
        again.close();
    }

    @Test
    void theOtherPluginIsOnlyAskedAboutTheDaysBeforeVigie() throws Exception {
        ZonedDateTime now = ZonedDateTime.now();
        long at = now.toEpochSecond(), day = 86_400, began = at - 5 * day;
        Records r = open();
        r.load(new Report.Load(began + 60, 3, 12));
        r.visit(new Report.Visit("regular", began, began + 900, "world", 5, 6, 20, -1, 0, false));
        long[] asked = new long[2];
        Report report = r.report(now, (from, to) -> {
            asked[0] = from;
            asked[1] = to;
            return new Records.Past(List.of(Report.Visit.fromPlan("regular", began - 10 * day, began - 10 * day + 60, true)), List.of());
        }).get();
        assertArrayEquals(new long[]{at - 45 * day, began}, asked);
        assertEquals(began, report.planUntil());
        assertEquals(1, report.newcomers(), "Plan saw them arrive");
        assertEquals(new Report.Step("day", 1, 1), report.steps().get(5), "and Vigie saw them come back");

        r.visit(new Report.Visit("old", at - 50 * day, at - 50 * day + 60, "world", 0, 0, 0, -1, 0, true));
        assertEquals(0, r.report(now, (from, to) -> fail("Vigie has all the days the page shows")).get().planUntil());
        r.close();
    }

    @Test
    void onlyTheNameOfACommandIsKept() {
        assertEquals("login", Visits.name("login hunter2"));
        assertEquals("home", Visits.name("  HOME base"));
        assertEquals(24, Visits.name("x".repeat(300)).length());
    }
}
