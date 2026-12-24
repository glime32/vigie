package vigie;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.ZonedDateTime;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class VigiePlugin extends JavaPlugin implements Listener {

    /** What the page receives. */
    private record Figures(String version, boolean load, Report report) {
    }

    private Journal journal;
    private Records records;
    private Visits visits;
    private Web web;
    private String key;
    private double tickTime;
    private int ticks;
    private long measured = System.currentTimeMillis();
    private boolean empty;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        journal = new Journal(getDataPath().resolve("journaux"), getPluginMeta().getVersion(), getLogger());
        journal.on(getConfig().getBoolean("journal"));
        int port = getConfig().getInt("port");
        try {
            key = Files.exists(keyFile()) ? Files.readString(keyFile()).strip() : "";
            if (key.isEmpty()) key = newKey();
            records = new Records(getDataPath().resolve("vigie.db"), getLogger());
            Records.Before before = before();
            web = new Web(port, key, () -> records.report(ZonedDateTime.now(), before).thenApply(r -> new Figures(getPluginMeta().getVersion(), !isFolia(), r)));
        } catch (IOException | SQLException e) {
            getLogger().log(Level.SEVERE, "Could not start, is port " + port + " already in use?", e);
            journal.error("demarrage", e);
            journal.write();
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Messages.load(this);
        journal.note("demarrage", "serveur", Bukkit.getName() + " " + Bukkit.getMinecraftVersion(), "port", port, "jours_gardes", getConfig().getInt("keep-days"));
        Bukkit.getAsyncScheduler().runAtFixedRate(this, t -> journal.write(), 5, 5, TimeUnit.SECONDS);
        visits = new Visits(this, records, journal);
        getServer().getPluginManager().registerEvents(visits, this);
        if (!isFolia()) getServer().getPluginManager().registerEvents(this, this);
        for (Player p : Bukkit.getOnlinePlayers()) p.getScheduler().run(this, t -> visits.start(p), null);
        long keep = 86_400L * Math.max(1, getConfig().getInt("keep-days"));
        Bukkit.getAsyncScheduler().runAtFixedRate(this, t -> records.forgetBefore(System.currentTimeMillis() / 1000 - keep), 0, 1, TimeUnit.DAYS);
        Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, t -> minute(), 20, 20);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, e -> e.registrar().register(command(), "Link to the Vigie page"));
        getLogger().info("Page ready on port " + port + ", type /vigie for the link");
    }

    private Records.Before before() {
        if (!getConfig().getBoolean("plan-history")) return (from, to) -> Records.Past.NONE;
        if (getServer().getPluginManager().getPlugin("Plan") != null) return new PlanHistory(getLogger());
        getLogger().warning("plan-history is on, but Plan is not installed");
        return (from, to) -> Records.Past.NONE;
    }

    @Override
    public void onDisable() {
        if (web != null) web.stop();
        if (visits != null) for (Player p : Bukkit.getOnlinePlayers()) visits.end(p);
        if (records != null) records.close();
        journal.note("arret", "joueurs", Bukkit.getOnlinePlayers().size());
        journal.write();
        Messages.close();
    }

    /** Ticks belong to regions on Folia, there is no single figure for the whole server. */
    private static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    @EventHandler
    public void tick(ServerTickEndEvent e) {
        tickTime += e.getTickDuration();
        ticks++;
    }

    /** Watches the clock, not the ticks: the slower the server, the longer 1200 of them take. */
    private void minute() {
        long now = System.currentTimeMillis();
        // with pause-when-empty-seconds, nothing runs while the server is empty: those minutes count as well
        if (empty) for (; now - measured >= 120_000; measured += 60_000) records.load(new Report.Load(measured / 1000 + 60, 0, 0));
        empty = Bukkit.getOnlinePlayers().isEmpty();
        if (now - measured < 60_000) return;
        measured = now;
        double mspt = ticks == 0 ? 0 : Math.round(10 * tickTime / ticks) / 10.0;
        tickTime = 0;
        ticks = 0;
        records.load(new Report.Load(now / 1000, Bukkit.getOnlinePlayers().size(), mspt));
    }

    private Path keyFile() {
        return getDataPath().resolve("key.txt");
    }

    private String newKey() throws IOException {
        byte[] random = new byte[16];
        new SecureRandom().nextBytes(random);
        String fresh = HexFormat.of().formatHex(random);
        Files.createDirectories(getDataPath());
        Files.writeString(keyFile(), fresh);
        return fresh;
    }

    private LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("vigie")
                .requires(s -> s.getSender().hasPermission("vigie.admin"))
                .executes(c -> {
                    sendLink(c.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("newkey").executes(c -> {
                    try {
                        key = newKey();
                        web.key(key);
                        c.getSource().getSender().sendMessage(Messages.of("new-key"));
                        sendLink(c.getSource().getSender());
                    } catch (IOException e) {
                        getLogger().log(Level.SEVERE, "Could not write the key", e);
                    }
                    return Command.SINGLE_SUCCESS;
                }))
                .build();
    }

    /** The key comes after a #, which browsers never send: it stays out of the logs of any proxy on the way. */
    private void sendLink(CommandSender to) {
        String host = getConfig().getString("address", "");
        if (host.isBlank() && to instanceof Player p) {
            InetSocketAddress used = p.getVirtualHost();
            if (used != null) host = used.getHostString();
        }
        if (host.isBlank()) host = Bukkit.getIp().isBlank() ? "localhost" : Bukkit.getIp();
        String link = "http://" + host + ":" + getConfig().getInt("port") + "/#" + key;
        to.sendMessage(Messages.of("link"));
        to.sendMessage(Component.text(link, NamedTextColor.GOLD).clickEvent(ClickEvent.openUrl(link)));
    }
}
