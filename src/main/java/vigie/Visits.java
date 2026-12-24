package vigie;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.command.UnknownCommandEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Follows each visit. Keeps no address and no message, only the name of commands that do not exist. */
final class Visits implements Listener {

    /** Seconds between two looks at where a player is, and between two writes. */
    private static final int LOOK = 5, WRITE = 60;

    /** A Location is of no use once its world is closed, and a visit can outlive the world it began in. */
    private record Place(UUID world, String name, double x, double y, double z, float yaw) {
        static Place of(Location l) {
            return new Place(l.getWorld().getUID(), l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw());
        }

        /** Another world counts as far away. */
        double distance(Place p) {
            return world.equals(p.world) ? Math.sqrt((x - p.x) * (x - p.x) + (y - p.y) * (y - p.y) + (z - p.z) * (z - p.z)) : 1000;
        }
    }

    /** Only touched from the thread of its player. */
    private static final class Current {
        final long start = now();
        final Place arrival;
        final boolean first;
        Place last;
        double away;
        long moved = start, died = -1, written = start;

        Current(Player p) {
            arrival = Place.of(p.getLocation());
            last = arrival;
            first = !p.hasPlayedBefore();
        }

        void look(Location now) {
            Place at = Place.of(now);
            if (at.distance(last) > 0.5 || at.yaw != last.yaw) moved = now();
            last = at;
            away = Math.max(away, at.distance(arrival));
        }

        Report.Visit record(UUID player) {
            long end = now();
            return new Report.Visit(player.toString(), start, end, last.name, (int) Math.floor(last.x), (int) Math.floor(last.z),
                    (int) away, died < 0 ? -1 : (int) (end - died), (int) (end - moved), first);
        }
    }

    private final Plugin plugin;
    private final Records records;
    private final Journal journal;
    private final Map<UUID, Current> visits = new ConcurrentHashMap<>();
    /** The commands each player can use, as the server tells their client. */
    private final Map<UUID, Set<String>> offered = new ConcurrentHashMap<>();

    Visits(Plugin plugin, Records records, Journal journal) {
        this.plugin = plugin;
        this.records = records;
        this.journal = journal;
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent e) {
        start(e.getPlayer());
    }

    void start(Player p) {
        Current c = new Current(p);
        visits.put(p.getUniqueId(), c);
        records.visit(c.record(p.getUniqueId()));
        p.getScheduler().runAtFixedRate(plugin, t -> {
            c.look(p.getLocation());
            if (now() - c.written < WRITE) return;
            c.written = now();
            records.visit(c.record(p.getUniqueId()));
        }, null, LOOK * 20, LOOK * 20);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent e) {
        end(e.getPlayer());
        offered.remove(e.getPlayer().getUniqueId());
    }

    void end(Player p) {
        Current c = visits.remove(p.getUniqueId());
        if (c == null) return;
        c.look(p.getLocation());
        Report.Visit v = c.record(p.getUniqueId());
        records.visit(v);
        journal.note("visite", "duree_s", v.end() - v.start(), "premiere", v.first(), "eloignement", v.away(),
                "mort_depuis_s", v.sinceDeath(), "immobile_s", v.idle());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void death(PlayerDeathEvent e) {
        Current c = visits.get(e.getPlayer().getUniqueId());
        if (c != null) c.died = now();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void unknown(UnknownCommandEvent e) {
        if (!(e.getSender() instanceof Player p)) return;
        String name = name(e.getCommandLine());
        // the server says the same for "/msg" with nobody after it, and that command does exist
        if (!offered.getOrDefault(p.getUniqueId(), Set.of()).contains(name)) records.unknown(new Report.Unknown(now(), p.getUniqueId().toString(), name));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void offered(PlayerCommandSendEvent e) {
        offered.put(e.getPlayer().getUniqueId(), Set.copyOf(e.getCommands()));
    }

    /** What was typed after the name may be private, so it is dropped. */
    static String name(String line) {
        String name = line.strip().split("\\s", 2)[0].toLowerCase();
        return name.substring(0, Math.min(name.length(), 24));
    }
}
