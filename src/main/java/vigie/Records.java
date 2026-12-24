package vigie;

import vigie.Report.Load;
import vigie.Report.Unknown;
import vigie.Report.Visit;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** vigie.db, read and written on a single thread of its own: the game never waits for the disk. */
final class Records {

    private static final long DAY = 86_400;
    /** Newcomers are followed over 30 days, and up to two weeks after that. */
    private static final int READ_DAYS = 45;

    /** Records of another plugin, between two times in seconds. */
    interface Before {
        Past read(long from, long to);
    }

    record Past(List<Visit> visits, List<Load> load) {
        static final Past NONE = new Past(List.of(), List.of());
    }

    private interface Work<T> {
        T run() throws SQLException;
    }

    private final Logger log;
    private final Connection db;
    private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "vigie-db");
        t.setDaemon(true);
        return t;
    });

    Records(Path file, Logger log) throws SQLException {
        this.log = log;
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("This server does not come with SQLite", e);
        }
        db = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement s = db.createStatement()) {
            s.execute("PRAGMA journal_mode = WAL");
            s.execute("PRAGMA synchronous = NORMAL");
            s.execute("""
                    CREATE TABLE IF NOT EXISTS visits(player TEXT, start INTEGER, end INTEGER, world TEXT, x INTEGER, z INTEGER,
                        away INTEGER, since_death INTEGER, idle INTEGER, first INTEGER, PRIMARY KEY(player, start)) WITHOUT ROWID""");
            s.execute("CREATE INDEX IF NOT EXISTS visits_start ON visits(start)");
            s.execute("CREATE TABLE IF NOT EXISTS unknown(time INTEGER, player TEXT, command TEXT)");
            s.execute("CREATE TABLE IF NOT EXISTS load(time INTEGER PRIMARY KEY, players INTEGER, mspt REAL)");
        }
    }

    private <T> CompletableFuture<T> run(Work<T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return work.run();
            } catch (SQLException e) {
                log.log(Level.SEVERE, "vigie.db", e);
                throw new IllegalStateException(e);
            }
        }, thread);
    }

    private int update(String sql, Object... values) throws SQLException {
        try (PreparedStatement s = db.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) s.setObject(i + 1, values[i]);
            return s.executeUpdate();
        }
    }

    /** Written on arrival, then every minute: after a crash, at most a minute of a visit is missing. */
    void visit(Visit v) {
        run(() -> update("INSERT OR REPLACE INTO visits VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", v.player(), v.start(), v.end(), v.world(),
                v.x(), v.z(), v.away(), v.sinceDeath(), v.idle(), v.first() ? 1 : 0));
    }

    void unknown(Unknown u) {
        run(() -> update("INSERT INTO unknown VALUES(?, ?, ?)", u.time(), u.player(), u.command()));
    }

    void load(Load l) {
        run(() -> update("INSERT OR REPLACE INTO load VALUES(?, ?, ?)", l.time(), l.players(), l.mspt()));
    }

    void forgetBefore(long time) {
        run(() -> {
            int n = update("DELETE FROM visits WHERE start < ?", time) + update("DELETE FROM unknown WHERE time < ?", time)
                    + update("DELETE FROM load WHERE time < ?", time);
            if (n > 0) log.info(n + " old records deleted");
            return n;
        });
    }

    /** @param before who to ask about the days when Vigie was not there */
    CompletableFuture<Report> report(ZonedDateTime now, Before before) {
        return run(() -> {
            long since = now.toEpochSecond() - READ_DAYS * DAY, began = began(now.toEpochSecond());
            Past past = began > since ? before.read(since, began) : Past.NONE;
            List<Visit> visits = visits(since);
            visits.addAll(past.visits);
            List<Load> load = load(since);
            load.addAll(past.load);
            return Report.of(visits, unknown(since), load, past.visits.isEmpty() ? 0 : began, now);
        });
    }

    /** The oldest thing Vigie remembers. */
    private long began(long now) throws SQLException {
        try (PreparedStatement s = db.prepareStatement("SELECT min(?1, ifnull((SELECT min(start) FROM visits), ?1), ifnull((SELECT min(time) FROM load), ?1))")) {
            s.setLong(1, now);
            return s.executeQuery().getLong(1);
        }
    }

    private List<Visit> visits(long since) throws SQLException {
        List<Visit> found = new ArrayList<>();
        try (PreparedStatement s = db.prepareStatement("SELECT * FROM visits WHERE start >= ?")) {
            s.setLong(1, since);
            for (ResultSet r = s.executeQuery(); r.next(); )
                found.add(new Visit(r.getString("player"), r.getLong("start"), r.getLong("end"), r.getString("world"), r.getInt("x"), r.getInt("z"),
                        r.getInt("away"), r.getInt("since_death"), r.getInt("idle"), r.getInt("first") == 1));
        }
        return found;
    }

    private List<Unknown> unknown(long since) throws SQLException {
        List<Unknown> found = new ArrayList<>();
        try (PreparedStatement s = db.prepareStatement("SELECT * FROM unknown WHERE time >= ?")) {
            s.setLong(1, since);
            for (ResultSet r = s.executeQuery(); r.next(); ) found.add(new Unknown(r.getLong("time"), r.getString("player"), r.getString("command")));
        }
        return found;
    }

    private List<Load> load(long since) throws SQLException {
        List<Load> found = new ArrayList<>();
        try (PreparedStatement s = db.prepareStatement("SELECT * FROM load WHERE time >= ?")) {
            s.setLong(1, since);
            for (ResultSet r = s.executeQuery(); r.next(); ) found.add(new Load(r.getLong("time"), r.getInt("players"), r.getDouble("mspt")));
        }
        return found;
    }

    /** Writes what is still waiting, then closes. */
    void close() {
        thread.shutdown();
        try {
            if (!thread.awaitTermination(5, TimeUnit.SECONDS)) log.warning("vigie.db: some records could not be written before the stop");
            db.close();
        } catch (InterruptedException | SQLException e) {
            log.log(Level.WARNING, "vigie.db", e);
        }
    }
}
