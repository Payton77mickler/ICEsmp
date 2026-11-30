package com.icesmp;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

import static com.icesmp.ICEsmp.LS;

/** Leaderboard holograms (TextDisplay) + data helpers used by the /top GUI. */
public class Boards {
    public static final LinkedHashMap<String, String> TITLES = new LinkedHashMap<>();
    static {
        TITLES.put("kills", "&c&lMOST KILLS");
        TITLES.put("deaths", "&7&lMOST DEATHS");
        TITLES.put("money", "&a&lRICHEST PLAYERS");
        TITLES.put("gems", "&d&lMOST GEMS");
        TITLES.put("playtime", "&e&lMOST PLAYTIME");
    }

    private final ICEsmp pl;

    public Boards(ICEsmp pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskTimer(pl, this::update, 100L, 600L);
    }

    public static double value(Data.PD p, String stat) {
        return switch (stat) {
            case "kills" -> p.kills;
            case "deaths" -> p.deaths;
            case "money" -> p.money;
            case "gems" -> p.gems;
            default -> p.playtime;
        };
    }

    public static String show(Data.PD p, String stat) {
        return switch (stat) {
            case "kills" -> "&c" + p.kills;
            case "deaths" -> "&7" + p.deaths;
            case "money" -> "&a$" + ICEsmp.fmt(p.money);
            case "gems" -> "&d" + p.gems;
            default -> "&e" + ICEsmp.time(p.playtime);
        };
    }

    public List<Map.Entry<UUID, Data.PD>> top(String stat, int n) {
        List<Map.Entry<UUID, Data.PD>> l = new ArrayList<>();
        for (Map.Entry<UUID, Data.PD> e : pl.data.players.entrySet()) if (value(e.getValue(), stat) > 0) l.add(e);
        l.sort((a, b) -> Double.compare(value(b.getValue(), stat), value(a.getValue(), stat)));
        return l.size() > n ? new ArrayList<>(l.subList(0, n)) : l;
    }

    public String nameOf(UUID id, Data.PD p) {
        if (p.name != null && !p.name.isEmpty()) return p.name;
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? "Unknown" : n;
    }

    public String text(String stat) {
        StringBuilder sb = new StringBuilder(TITLES.getOrDefault(stat, stat)).append("\n&7&m--------------");
        List<Map.Entry<UUID, Data.PD>> top = top(stat, 10);
        if (top.isEmpty()) sb.append("\n&7No data yet");
        int i = 1;
        for (Map.Entry<UUID, Data.PD> e : top)
            sb.append("\n").append(i == 1 ? "&6" : i == 2 ? "&f" : i == 3 ? "&c" : "&7").append("#").append(i++)
              .append(" &f").append(nameOf(e.getKey(), e.getValue())).append(" &8- ").append(show(e.getValue(), stat));
        return sb.toString();
    }

    public TextDisplay spawn(Location loc) {
        return loc.getWorld().spawn(loc, TextDisplay.class, t -> {
            t.setBillboard(Display.Billboard.CENTER);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setBackgroundColor(Color.fromARGB(110, 0, 0, 0));
            t.setPersistent(true);
            t.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.6f, 1.6f, 1.6f), new AxisAngle4f()));
        });
    }

    public void update() {
        for (Data.Board b : pl.data.boards) {
            World w = b.loc.getWorld();
            if (w == null || !w.isChunkLoaded(b.loc.getBlockX() >> 4, b.loc.getBlockZ() >> 4)) continue;
            TextDisplay td = null;
            if (b.entity != null) { Entity e = Bukkit.getEntity(b.entity); if (e instanceof TextDisplay t && t.isValid()) td = t; }
            if (td == null) { td = spawn(b.loc); b.entity = td.getUniqueId(); }
            td.text(LS.deserialize(text(b.stat)));
        }
    }

    public void removeEntity(Data.Board b) {
        if (b.entity == null) return;
        Entity e = Bukkit.getEntity(b.entity);
        if (e != null) e.remove();
    }
}
