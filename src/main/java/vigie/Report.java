package vigie;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * What the page shows, worked out from the raw records. Times are in seconds.
 *
 * @param newcomers arrived in the last 30 days, but more than a day ago
 * @param recent    arrived since: some are still playing, nobody can say yet whether they left
 * @param seen      lost players whom Vigie saw leave: the reasons and the places are theirs
 * @param planUntil the visits before this time come from Plan, 0 if none does
 */
record Report(int newcomers, int recent, List<Step> steps, int lost, int seen, List<Reason> reasons, List<Spot> spots, List<Typed> typed,
              double[][] hours, List<Day> days, List<Slow> slow, long planUntil) {

    /**
     * @param away       farthest the player went from where they arrived, in blocks
     * @param sinceDeath time between their last death and the moment they left, -1 if they did not die
     * @param idle       time without moving when they left
     * @param first      their very first visit to the server
     */
    record Visit(String player, long start, long end, String world, int x, int z, int away, int sinceDeath, int idle, boolean first) {
        /** Plan knows when, not where nor what they were doing. */
        static Visit fromPlan(String player, long start, long end, boolean first) {
            return new Visit(player, start, end, null, 0, 0, 0, -1, 0, first);
        }
    }

    record Unknown(long time, String player, String command) {
    }

    record Load(long time, int players, double mspt) {
    }

    /** Of so many newcomers who got the chance, how many were still there. */
    record Step(String after, int of, int left) {
    }

    record Reason(String what, int players) {
    }

    record Spot(String world, int x, int z, int players) {
    }

    record Typed(String command, int players) {
    }

    record Day(String day, int fresh, int back) {
    }

    record Slow(long start, int minutes, double mspt, int players) {
    }

    private static final long HOUR = 3600, DAY = 24 * HOUR;
    private static final int KEPT_DAYS = 30, CELL = 32;
    private static final double SLOW = 50;

    /** A newcomer and everything they did since. */
    private record Newcomer(List<Visit> visits, ZoneId zone) {
        Visit first() {
            return visits.getFirst();
        }

        Visit last() {
            return visits.getLast();
        }

        long played() {
            return visits.stream().mapToLong(v -> v.end - v.start).sum();
        }

        boolean cameBack() {
            LocalDate day = date(first().start, zone);
            return visits.stream().anyMatch(v -> date(v.start, zone).isAfter(day));
        }

        boolean stayed() {
            return visits.stream().anyMatch(v -> v.start >= first().start + 7 * DAY);
        }
    }

    static Report of(Collection<Visit> visits, Collection<Unknown> unknown, Collection<Load> load, long planUntil, ZonedDateTime now) {
        long at = now.toEpochSecond();
        ZoneId zone = now.getZone();
        Map<String, List<Visit>> byPlayer = visits.stream().sorted(Comparator.comparingLong(Visit::start))
                .collect(Collectors.groupingBy(Visit::player, LinkedHashMap::new, Collectors.toList()));
        List<Newcomer> arrivals = byPlayer.values().stream().filter(v -> v.getFirst().first && v.getFirst().start >= at - KEPT_DAYS * DAY)
                .map(v -> new Newcomer(v, zone)).toList();
        List<Newcomer> newcomers = arrivals.stream().filter(n -> n.first().start < at - DAY).toList();

        List<Step> steps = new ArrayList<>();
        for (int minutes : new int[]{1, 5, 10, 30, 60})
            steps.add(step(newcomers, minutes + "", n -> true, n -> n.played() >= minutes * 60L || n.cameBack()));
        steps.add(step(newcomers, "day", n -> n.first().start < at - 2 * DAY, Newcomer::cameBack));
        steps.add(step(newcomers, "week", n -> n.first().start < at - 14 * DAY, Newcomer::stayed));

        List<Newcomer> lost = newcomers.stream().filter(n -> n.last().end < at - 2 * DAY && n.played() < HOUR && !n.cameBack()).toList();
        List<Newcomer> seen = lost.stream().filter(n -> n.visits.stream().allMatch(v -> v.world != null)).toList();
        return new Report(newcomers.size(), arrivals.size() - newcomers.size(), steps, lost.size(), seen.size(),
                reasons(seen, unknown), spots(seen), typed(arrivals, unknown),
                hours(load, zone, at), days(byPlayer, zone, now.toLocalDate()), slow(load), planUntil);
    }

    private static LocalDate date(long time, ZoneId zone) {
        return Instant.ofEpochSecond(time).atZone(zone).toLocalDate();
    }

    private static Step step(List<Newcomer> all, String after, Predicate<Newcomer> hadTheChance, Predicate<Newcomer> stillThere) {
        List<Newcomer> of = all.stream().filter(hadTheChance).toList();
        return new Step(after, of.size(), (int) of.stream().filter(stillThere).count());
    }

    /** What the lost newcomers have in common. One player can count for several reasons. */
    private static List<Reason> reasons(List<Newcomer> lost, Collection<Unknown> unknown) {
        Map<String, List<Unknown>> typed = unknown.stream().collect(Collectors.groupingBy(Unknown::player));
        Map<String, Predicate<Newcomer>> tests = new LinkedHashMap<>();
        tests.put("died", n -> n.last().sinceDeath >= 0 && n.last().sinceDeath <= 60);
        tests.put("near", n -> n.visits.stream().allMatch(v -> v.away < 50));
        tests.put("idle", n -> n.last().idle >= 120);
        tests.put("command", n -> typed.getOrDefault(n.last().player, List.of()).stream().anyMatch(u -> u.time >= n.last().start && u.time <= n.last().end));
        return tests.entrySet().stream()
                .map(t -> new Reason(t.getKey(), (int) lost.stream().filter(t.getValue()).count()))
                .filter(r -> r.players > 0).sorted(Comparator.comparingInt(Reason::players).reversed()).toList();
    }

    private static List<Spot> spots(List<Newcomer> lost) {
        Map<String, List<Visit>> cells = lost.stream().map(Newcomer::last)
                .collect(Collectors.groupingBy(v -> v.world + " " + Math.floorDiv(v.x, CELL) + " " + Math.floorDiv(v.z, CELL)));
        return cells.values().stream().filter(c -> c.size() > 1)
                .map(c -> new Spot(c.getFirst().world, (int) c.stream().mapToInt(Visit::x).average().orElseThrow(),
                        (int) c.stream().mapToInt(Visit::z).average().orElseThrow(), c.size()))
                .sorted(Comparator.comparingInt(Spot::players).reversed()).limit(3).toList();
    }

    /** Commands newcomers expected to find, with how many of them tried. */
    private static List<Typed> typed(List<Newcomer> newcomers, Collection<Unknown> unknown) {
        Map<String, Long> arrivals = newcomers.stream().collect(Collectors.toMap(n -> n.first().player, n -> n.first().start));
        Map<String, Set<String>> tried = new HashMap<>();
        for (Unknown u : unknown)
            if (arrivals.containsKey(u.player) && u.time <= arrivals.get(u.player) + DAY)
                tried.computeIfAbsent(u.command, c -> new HashSet<>()).add(u.player);
        return tried.entrySet().stream().map(e -> new Typed(e.getKey(), e.getValue().size()))
                .sorted(Comparator.comparingInt(Typed::players).reversed().thenComparing(Typed::command)).limit(6).toList();
    }

    /** Average players online for each hour of each day of the week, Monday first, over four weeks. */
    private static double[][] hours(Collection<Load> load, ZoneId zone, long now) {
        double[][] sum = new double[7][24];
        int[][] count = new int[7][24];
        for (Load l : load) {
            if (l.time < now - 28 * DAY) continue;
            ZonedDateTime t = Instant.ofEpochSecond(l.time).atZone(zone);
            int day = t.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
            sum[day][t.getHour()] += l.players;
            count[day][t.getHour()]++;
        }
        for (int d = 0; d < 7; d++)
            for (int h = 0; h < 24; h++) sum[d][h] = count[d][h] == 0 ? 0 : Math.round(10 * sum[d][h] / count[d][h]) / 10.0;
        return sum;
    }

    private static List<Day> days(Map<String, List<Visit>> byPlayer, ZoneId zone, LocalDate today) {
        TreeMap<LocalDate, int[]> days = new TreeMap<>();
        for (int i = KEPT_DAYS - 1; i >= 0; i--) days.put(today.minusDays(i), new int[2]);
        for (List<Visit> visits : byPlayer.values()) {
            LocalDate arrival = visits.getFirst().first ? date(visits.getFirst().start, zone) : null;
            visits.stream().map(v -> date(v.start, zone)).distinct().filter(days::containsKey)
                    .forEach(d -> days.get(d)[d.equals(arrival) ? 0 : 1]++);
        }
        return days.entrySet().stream().map(e -> new Day(e.getKey().toString(), e.getValue()[0], e.getValue()[1])).toList();
    }

    /** Stretches of at least two minutes in a row above 50 ms per tick, the worst first. */
    private static List<Slow> slow(Collection<Load> load) {
        List<Slow> found = new ArrayList<>();
        List<Load> run = new ArrayList<>();
        List<Load> sorted = new ArrayList<>(load);
        sorted.sort(Comparator.comparingLong(Load::time));
        sorted.add(new Load(Long.MAX_VALUE, 0, 0));
        for (Load l : sorted) {
            boolean follows = !run.isEmpty() && l.time - run.getLast().time <= 150;
            if (l.mspt > SLOW && (run.isEmpty() || follows)) {
                run.add(l);
                continue;
            }
            if (run.size() > 1) {
                Load worst = run.stream().max(Comparator.comparingDouble(Load::mspt)).orElseThrow();
                int minutes = Math.round((run.getLast().time - run.getFirst().time) / 60f) + 1;
                found.add(new Slow(run.getFirst().time, minutes, worst.mspt, worst.players));
            }
            run.clear();
            if (l.mspt > SLOW) run.add(l);
        }
        found.sort(Comparator.comparingDouble(Slow::mspt).reversed());
        return List.copyOf(found.subList(0, Math.min(5, found.size())));
    }
}
