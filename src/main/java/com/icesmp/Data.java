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
        public String name = "";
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

    public static class Crate {
        public String name, color = "&e";
        public long price = 25;
        public double mult = 1;
        public final List<ItemStack> loot = new ArrayList<>();
    }

    public static class CrateBlock {
        public final Location loc; public final String type;
        public CrateBlock(Location l, String t) { loc = l; type = t; }
    }

    public static class Board { public int id; public Location loc; public String stat; public UUID entity; }

    public final Map<UUID, PD> players = new HashMap<>();
    public final Map<Integer, Listing> ah = new LinkedHashMap<>();
    public final Map<Integer, Order> orders = new LinkedHashMap<>();
    public final List<CrateBlock> crateBlocks = new ArrayList<>();
    public final Map<String, Crate> crateTypes = new LinkedHashMap<>();
    public final List<Board> boards = new ArrayList<>();
    public Location spawn;
    public boolean spawnBuilt;
    public boolean mobs = true;
    public int nextId = 1;
    private final File file;

    public Data(File folder) { file = new File(folder, "data.yml"); }

    public Crate addCrate(String name, String color, long price, double mult) {
        Crate c = new Crate();
        c.name = name; c.color = color; c.price = price; c.mult = mult;
        crateTypes.put(name, c);
        return c;
    }

    public PD get(UUID id) { return players.computeIfAbsent(id, k -> new PD()); }

    public void load() {
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        mobs = c.getBoolean("mobs", true);
        spawn = c.getLocation("spawn");
        spawnBuilt = c.getBoolean("spawnBuilt");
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
            p.name = s.getString("name", "");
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
        ConfigurationSection ct = c.getConfigurationSection("crateTypes");
        if (ct != null) for (String k : ct.getKeys(false)) {
            ConfigurationSection s = ct.getConfigurationSection(k);
            if (s == null) continue;
            Crate cr = new Crate();
            cr.name = k; cr.color = s.getString("color", "&e"); cr.price = s.getLong("price", 25); cr.mult = s.getDouble("mult", 1);
            ConfigurationSection lt = s.getConfigurationSection("loot");
            if (lt != null) for (String i : lt.getKeys(false)) { ItemStack it = lt.getItemStack(i); if (it != null) cr.loot.add(it); }
            crateTypes.put(k, cr);
        }
        if (crateTypes.isEmpty()) {
            addCrate("common", "&e", 25, 1);
            addCrate("rare", "&b", 100, 3);
            addCrate("legendary", "&d", 400, 8);
        }
        ConfigurationSection oldLoot = c.getConfigurationSection("crateloot");   // migrate pre-5.6 single crate
        if (oldLoot != null && ct == null) for (String k : oldLoot.getKeys(false)) { ItemStack it = oldLoot.getItemStack(k); if (it != null) crateTypes.get("common").loot.add(it); }
        ConfigurationSection cbs = c.getConfigurationSection("crateBlocks");
        if (cbs != null) for (String k : cbs.getKeys(false)) {
            ConfigurationSection s = cbs.getConfigurationSection(k);
            if (s == null) continue;
            Location l = s.getLocation("loc");
            if (l != null) crateBlocks.add(new CrateBlock(l, s.getString("type", "common")));
        } else for (Object ob : c.getList("crates", new ArrayList<>())) if (ob instanceof Location l) crateBlocks.add(new CrateBlock(l, "common"));
        ConfigurationSection bs = c.getConfigurationSection("boards");
        if (bs != null) for (String k : bs.getKeys(false)) {
            ConfigurationSection s = bs.getConfigurationSection(k);
            if (s == null || s.getLocation("loc") == null) continue;
            Board b = new Board();
            b.id = Integer.parseInt(k); b.loc = s.getLocation("loc"); b.stat = s.getString("stat", "kills");
            String eu = s.getString("entity");
            if (eu != null) { try { b.entity = UUID.fromString(eu); } catch (IllegalArgumentException ignored) {} }
            boards.add(b);
        }
    }

    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("mobs", mobs);
        if (spawn != null) c.set("spawn", spawn);
        c.set("spawnBuilt", spawnBuilt);
        c.set("nextId", nextId);
        for (Map.Entry<UUID, PD> e : players.entrySet()) {
            String b = "players." + e.getKey() + ".";
            PD p = e.getValue();
            c.set(b + "money", p.money); c.set(b + "gems", p.gems); c.set(b + "kills", p.kills);
            c.set(b + "deaths", p.deaths); c.set(b + "playtime", p.playtime); c.set(b + "rank", p.rank); c.set(b + "name", p.name);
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
        for (Crate cr : crateTypes.values()) {
            String b = "crateTypes." + cr.name + ".";
            c.set(b + "color", cr.color); c.set(b + "price", cr.price); c.set(b + "mult", cr.mult);
            for (int i = 0; i < cr.loot.size(); i++) c.set(b + "loot." + i, cr.loot.get(i));
        }
        for (int i = 0; i < crateBlocks.size(); i++) {
            c.set("crateBlocks." + i + ".loc", crateBlocks.get(i).loc);
            c.set("crateBlocks." + i + ".type", crateBlocks.get(i).type);
        }
        for (Board b : boards) {
            c.set("boards." + b.id + ".loc", b.loc);
            c.set("boards." + b.id + ".stat", b.stat);
            if (b.entity != null) c.set("boards." + b.id + ".entity", b.entity.toString());
        }
        try { c.save(file); } catch (IOException ex) { ex.printStackTrace(); }
    }
}
