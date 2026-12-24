package vigie;

import com.djrapitops.plan.query.QueryService;
import vigie.Report.Load;
import vigie.Report.Visit;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/** What Plan recorded before Vigie came. Asked through Plan's query API each time the page is read, never copied. */
final class PlanHistory implements Records.Before {

    /** Plan itself allows this much between the registration of a player and the start of their first session. */
    private static final long SAME_ARRIVAL = 15_000;

    private static final String SESSIONS = """
            SELECT u.uuid, s.session_start, s.session_end, i.registered
            FROM plan_sessions s
            JOIN plan_servers v ON v.id = s.server_id
            JOIN plan_users u ON u.id = s.user_id
            LEFT JOIN plan_user_info i ON i.user_id = s.user_id AND i.server_id = s.server_id
            WHERE v.uuid = ? AND s.session_start >= ? AND s.session_end <= ?""";
    private static final String TPS = """
            SELECT t.date, t.players_online, t.mspt_average
            FROM plan_tps t
            JOIN plan_servers v ON v.id = t.server_id
            WHERE v.uuid = ? AND t.date >= ? AND t.date < ?""";

    private interface Row<T> {
        T read(ResultSet r) throws SQLException;
    }

    private final Logger log;
    private boolean failed;

    PlanHistory(Logger log) {
        this.log = log;
    }

    @Override
    public Records.Past read(long from, long to) {
        try {
            QueryService plan = QueryService.getInstance();
            UUID server = plan.getServerUUID().orElseThrow(() -> new IllegalStateException("Plan does not know this server yet"));
            List<Visit> visits = rows(plan, SESSIONS, server, from, to, r -> {
                long start = r.getLong("session_start");
                return Visit.fromPlan(r.getString("uuid"), start / 1000, r.getLong("session_end") / 1000,
                        Math.abs(start - r.getLong("registered")) < SAME_ARRIVAL);
            });
            // Plan leaves the time per tick empty when it could not measure it: 0 is never a slowdown
            List<Load> load = rows(plan, TPS, server, from, to,
                    r -> new Load(r.getLong("date") / 1000, r.getInt("players_online"), Math.round(10 * r.getDouble("mspt_average")) / 10.0));
            failed = false;
            return new Records.Past(visits, load);
        } catch (RuntimeException | LinkageError e) {
            // the page is read every minute, once is enough
            if (!failed) log.log(Level.WARNING, "Plan's history could not be read, the page does without it", e);
            failed = true;
            return Records.Past.NONE;
        }
    }

    private static <T> List<T> rows(QueryService plan, String sql, UUID server, long from, long to, Row<T> row) {
        return plan.query(sql, s -> {
            s.setString(1, server.toString());
            s.setLong(2, from * 1000);
            s.setLong(3, to * 1000);
            List<T> found = new ArrayList<>();
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) found.add(row.read(r));
            }
            return found;
        });
    }
}
