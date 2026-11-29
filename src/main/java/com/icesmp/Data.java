package com.icesmp;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class Data {
    public static class PD {
        public double money = 1000;
        public long gems, kills, deaths, playtime;
        public String rank = "default";
        public boolean tpaAuto, scoreboard = true;
        public Map<String, Location> homes = new LinkedHashMap<>();
        public ItemStack[] chest = new ItemStack[54];
        public ItemStack[] ender = new ItemStack[54];
        public boolean enderMigrated;
    }

    public static class Listing {
        public int id; public UUID seller; public String sellerName; public ItemStack item; public double price;
    }

    public static class Order {
        public int id; public UUID owner; public String ownerName; public Material mat;
        public int remaining, delivered; public double each;
    }

    public final Map<UUID, PD> players = new HashMap<>();
    public final Map<Integer, Listing> ah = new LinkedHashMap<>();
    public final Map<Integer, Order> orders = new LinkedHashMap<>();
    public final List<Location> crates = new ArrayList<>();
    public final List<ItemStack> crateLoot = new ArrayList<>();
    public Location spawn;
    public boolean mobs = true;
    public int nextId = 1;
    private final File file;

    public Data(File folder) { file = new File(folder, "data.yml"); }

    public PD get(UUID id) { return players.computeIfAbsent(id, k -> new PD()); }

    public void load() {
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        mobs = c.getBoolean("mobs", true);
        spawn = c.getLocation("spawn");
        nextId = c.getInt("nextId", 1);
        ConfigurationSection ps = c.getConfigurationSection("players");
        if (ps != null) for (String k : ps.getKeys(false)) {
            ConfigurationSection s = ps.getConfigurationSection(k);
            if (s == null) continue;
            PD p = new PD();
            p.money = s.getDouble("money", 1000);
            p.gems = s.getLong("gems");
            p.kills = s.getLong("kills");
            p.deaths = s.getLong("deaths");
            p.playtime = s.getLong("playtime");
            p.rank = s.getString("rank", "default");
            p.tpaAuto = s.getBoolean("tpaAuto");
            p.scoreboard = s.getBoolean("scoreboard", true);
            ConfigurationSection h = s.getConfigurationSection("homes");
            if (h != null) for (String n : h.getKeys(false)) { Location l = h.getLocation(n); if (l != null) p.homes.put(n, l); }
            p.enderMigrated = s.getBoolean("enderMigrated");
            ConfigurationSection en = s.getConfigurationSection("ender");
            if (en != null) for (String n : en.getKeys(false)) {
                try { int slot = Integer.parseInt(n); ItemStack it = en.getItemStack(n); if (it != null && slot >= 0 && slot < 54) p.ender[slot] = it; } catch (NumberFormatException ignored) {}
            }
            ConfigurationSection ch = s.getConfigurationSection("chest");
            if (ch != null) for (String n : ch.getKeys(false)) {
                try { int slot = Integer.parseInt(n); ItemStack it = ch.getItemStack(n); if (it != null && slot >= 0 && slot < 54) p.chest[slot] = it; } catch (NumberFormatException ignored) {}
            }
            try { players.put(UUID.fromString(k), p); } catch (IllegalArgumentException ignored) {}
        }
        ConfigurationSection a = c.getConfigurationSection("ah");
        if (a != null) for (String k : a.getKeys(false)) {
            ConfigurationSection s = a.getConfigurationSection(k);
            if (s == null) continue;
            Listing l = new Listing();
            l.id = Integer.parseInt(k);
            l.seller = UUID.fromString(Objects.requireNonNull(s.getString("seller")));
            l.sellerName = s.getString("sellerName", "?");
            l.item = s.getItemStack("item");
            l.price = s.getDouble("price");
            if (l.item != null) ah.put(l.id, l);
        }
        ConfigurationSection o = c.getConfigurationSection("orders");
        if (o != null) for (String k : o.getKeys(false)) {
            ConfigurationSection s = o.getConfigurationSection(k);
            if (s == null) continue;
            Order r = new Order();
            r.id = Integer.parseInt(k);
            r.owner = UUID.fromString(Objects.requireNonNull(s.getString("owner")));
            r.ownerName = s.getString("ownerName", "?");
            r.mat = Material.matchMaterial(s.getString("mat", "STONE"));
            r.remaining = s.getInt("remaining");
            r.delivered = s.getInt("delivered");
            r.each = s.getDouble("each");
            if (r.mat != null) orders.put(r.id, r);
        }
        ConfigurationSection cl = c.getConfigurationSection("crateloot");
        if (cl != null) for (String k : cl.getKeys(false)) { ItemStack it = cl.getItemStack(k); if (it != null) crateLoot.add(it); }
        for (Object ob : c.getList("crates", new ArrayList<>())) if (ob instanceof Location l) crates.add(l);
    }

    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("mobs", mobs);
        if (spawn != null) c.set("spawn", spawn);
        c.set("nextId", nextId);
        for (Map.Entry<UUID, PD> e : players.entrySet()) {
            String b = "players." + e.getKey() + ".";
            PD p = e.getValue();
            c.set(b + "money", p.money); c.set(b + "gems", p.gems); c.set(b + "kills", p.kills);
            c.set(b + "deaths", p.deaths); c.set(b + "playtime", p.playtime); c.set(b + "rank", p.rank);
            c.set(b + "tpaAuto", p.tpaAuto); c.set(b + "scoreboard", p.scoreboard);
            for (Map.Entry<String, Location> h : p.homes.entrySet()) c.set(b + "homes." + h.getKey(), h.getValue());
            for (int i = 0; i < p.chest.length; i++) if (p.chest[i] != null) c.set(b + "chest." + i, p.chest[i]);
            c.set(b + "enderMigrated", p.enderMigrated);
            for (int i = 0; i < p.ender.length; i++) if (p.ender[i] != null) c.set(b + "ender." + i, p.ender[i]);
        }
        for (Listing l : ah.values()) {
            String b = "ah." + l.id + ".";
            c.set(b + "seller", l.seller.toString()); c.set(b + "sellerName", l.sellerName);
            c.set(b + "item", l.item); c.set(b + "price", l.price);
        }
        for (Order r : orders.values()) {
            String b = "orders." + r.id + ".";
            c.set(b + "owner", r.owner.toString()); c.set(b + "ownerName", r.ownerName); c.set(b + "mat", r.mat.name());
            c.set(b + "remaining", r.remaining); c.set(b + "delivered", r.delivered); c.set(b + "each", r.each);
        }
        for (int i = 0; i < crateLoot.size(); i++) c.set("crateloot." + i, crateLoot.get(i));
        c.set("crates", crates);
        try { c.save(file); } catch (IOException ex) { ex.printStackTrace(); }
    }
}
