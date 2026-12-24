package vigie;

import org.junit.jupiter.api.Test;
import vigie.Report.Load;
import vigie.Report.Reason;
import vigie.Report.Slow;
import vigie.Report.Spot;
import vigie.Report.Step;
import vigie.Report.Typed;
import vigie.Report.Unknown;
import vigie.Report.Visit;

import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReportTest {

    /** A Wednesday. */
    private static final ZonedDateTime NOW = ZonedDateTime.of(2026, 12, 23, 18, 0, 0, 0, ZoneId.of("Europe/Paris"));

    private final List<Visit> visits = new ArrayList<>();
    private final List<Unknown> unknown = new ArrayList<>();
    private final List<Load> load = new ArrayList<>();

    private static long ago(double days) {
        return NOW.toEpochSecond() - (long) (days * 86_400);
    }

    private void visit(String player, double daysAgo, int seconds, boolean first) {
        visits.add(new Visit(player, ago(daysAgo), ago(daysAgo) + seconds, "world", 10, 10, 200, -1, 0, first));
    }

    private Report report() {
        return Report.of(visits, unknown, load, 0, NOW);
    }

    private static Step step(Report r, String after) {
        return r.steps().stream().filter(s -> s.after().equals(after)).findFirst().orElseThrow();
    }

    @Test
    void aMonthOnABusyServerIsWorkedOutInAMoment() {
        List<Visit> visits = new ArrayList<>();
        List<Unknown> typed = new ArrayList<>();
        for (int i = 0; i < 6000; i++) {
            String player = new UUID(3, i).toString();
            long start = ZonedDateTime.now().toEpochSecond() - 5 * 86_400 - i;
            visits.add(new Visit(player, start, start + 120, "world", 0, 0, 5, -1, 0, true));
            for (int k = 0; k < 10; k++) typed.add(new Unknown(start - 60, player, "rtp"));
        }
        // the page gives up after ten seconds
        assertTimeout(Duration.ofSeconds(1), () -> Report.of(visits, typed, List.of(), 0, ZonedDateTime.now()));
    }

    @Test
    void followsNewcomersStepByStep() {
        visit("quick", 20, 40, true);
        visit("curious", 20, 400, true);
        visit("fan", 20, 200, true);
        visit("fan", 19, 100, false);
        visit("fan", 10, 100, false);
        visit("regular", 5, 9_000, false);
        Report r = report();
        assertEquals(3, r.newcomers(), "regular was there before the plugin");
        assertEquals(new Step("1", 3, 2), step(r, "1"));
        assertEquals(new Step("5", 3, 2), step(r, "5"), "fan played less than 5 minutes on the first day, but came back");
        assertEquals(new Step("10", 3, 1), step(r, "10"));
        assertEquals(new Step("day", 3, 1), step(r, "day"));
        assertEquals(new Step("week", 3, 1), step(r, "week"));
        assertEquals(2, r.lost());
    }

    @Test
    void nobodyIsSaidToHaveLeftOnTheirFirstDay() {
        visit("stillPlaying", 0.001, 50, true);
        visit("leftThisMorning", 0.4, 30, true);
        Report r = report();
        assertEquals(0, r.newcomers());
        assertEquals(2, r.recent());
        assertEquals(0, step(r, "1").of());
        assertEquals(0, r.lost());
        assertEquals(0, step(r, "day").of());
        assertEquals(0, step(r, "week").of());
    }

    @Test
    void anOldArrivalIsOutOfThePicture() {
        visit("old", 45, 60, true);
        assertEquals(0, report().newcomers());
        assertEquals(0, report().recent());
    }

    @Test
    void tellsWhatHappenedJustBefore() {
        visits.add(new Visit("a", ago(6), ago(6) + 300, "world", 100, 40, 180, 12, 0, true));
        visits.add(new Visit("b", ago(5), ago(5) + 200, "world", 110, 44, 20, 30, 0, true));
        visits.add(new Visit("c", ago(4), ago(4) + 500, "world", -900, 0, 400, 400, 180, true));
        unknown.add(new Unknown(ago(5) + 100, "b", "rtp"));
        unknown.add(new Unknown(ago(6) + 100, "a", "rtp"));
        unknown.add(new Unknown(ago(6) + 110, "a", "rtp"));
        unknown.add(new Unknown(ago(4) + 100, "c", "home"));
        unknown.add(new Unknown(ago(3), "regular", "fly"));
        Report r = report();
        assertEquals(new Reason("command", 3), r.reasons().getFirst());
        assertTrue(r.reasons().containsAll(List.of(new Reason("died", 2), new Reason("near", 1), new Reason("idle", 1))));
        assertEquals(List.of(new Spot("world", 105, 42, 2)), r.spots());
        assertEquals(List.of(new Typed("rtp", 2), new Typed("home", 1)), r.typed());
    }

    /** Plan knows when they left, not where they were: that must not pass for "never went far". */
    @Test
    void playersLostBeforeVigieHaveNoReason() {
        visits.add(Visit.fromPlan("before", ago(10), ago(10) + 200, true));
        visits.add(Visit.fromPlan("sameDay", ago(5), ago(5) + 100, true));
        visits.add(new Visit("sameDay", ago(5) + 600, ago(5) + 700, "world", 0, 0, 3, -1, 0, false));
        visits.add(new Visit("since", ago(4), ago(4) + 200, "world", 0, 0, 3, -1, 0, true));
        Report r = report();
        assertEquals(3, r.lost());
        assertEquals(1, r.seen());
        assertEquals(List.of(new Reason("near", 1)), r.reasons());
        assertEquals(List.of(), r.spots());
    }

    @Test
    void hoursAreLocalAndAveraged() {
        long evening = NOW.withHour(20).minusDays(1).toEpochSecond();
        load.add(new Load(evening, 10, 12));
        load.add(new Load(evening + 60, 13, 12));
        load.add(new Load(evening - 40 * 86_400L, 90, 12));
        assertEquals(11.5, report().hours()[1][20], "a Tuesday, 8 pm");
    }

    @Test
    void daysSplitNewAndReturningPlayers() {
        visit("a", 2, 60, true);
        visit("a", 1, 60, false);
        visit("a", 1.01, 60, false);
        visit("b", 1, 60, false);
        List<Report.Day> days = report().days();
        assertEquals(30, days.size());
        assertEquals(new Report.Day("2026-12-21", 1, 0), days.get(27));
        assertEquals(new Report.Day("2026-12-22", 0, 2), days.get(28));
    }

    @Test
    void onlyReportsRealSlowdowns() {
        for (int i = 0; i < 10; i++) load.add(new Load(1_000_000 + i * 60, 30 + i, i >= 3 && i < 7 ? 55 + i : 20));
        load.add(new Load(2_000_000, 5, 400));
        assertEquals(List.of(new Slow(1_000_180, 4, 61, 36)), report().slow(), "a single bad minute is not a slowdown");
    }

    /** A measure comes a little late when a tick takes half a second. */
    @Test
    void aSlowdownLastsAsLongAsTheClockSays() {
        for (int i = 0; i < 9; i++) load.add(new Load(1_000_000 + i * 70, 30, 500));
        assertEquals(List.of(new Slow(1_000_000, 10, 500, 30)), report().slow());
    }
}
