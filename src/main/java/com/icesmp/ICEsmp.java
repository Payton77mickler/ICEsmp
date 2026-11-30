package com.icesmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.*;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class ICEsmp extends JavaPlugin {
    public static final LegacyComponentSerializer LS = LegacyComponentSerializer.legacyAmpersand();

    public record Rank(String key, String prefix, String title, double mult, boolean staff) {}

    public static final Map<String, Rank> RANKS = new LinkedHashMap<>();
    static {
        RANKS.put("default", new Rank("default", "", "&7Member", 1.0, false));
        RANKS.put("media", new Rank("media", "&d[Media] ", "&dMedia", 1.5, false));
        RANKS.put("helper", new Rank("helper", "&a[Helper] ", "&aHelper", 1.75, true));
        RANKS.put("cowner", new Rank("cowner", "&4[Co-Owner] ", "&4Co-Owner", 1.9, true));
        RANKS.put("owner", new Rank("owner", "&c[Owner] ", "&cOwner", 2.0, true));
    }

    public Data data;
    public Gui gui;
    public Combat combat;
    public Boards lbs;
    public NamespacedKey drillKey, keyKey;
    public final Set<UUID> vanished = new HashSet<>();
    public final Set<UUID> afk = new HashSet<>();
    public final Map<UUID, Long> lastMove = new HashMap<>();
    public final Map<UUID, Scoreboard> boards = new HashMap<>();
    private long ticks;

    @Override
    public void onEnable() {
        drillKey = new NamespacedKey(this, "drill");
        keyKey = new NamespacedKey(this, "cratekey");
        getDataFolder().mkdirs();
        data = new Data(getDataFolder());
        data.load();
        gui = new Gui(this);
        getServer().getPluginManager().registerEvents(gui, this);
        getServer().getPluginManager().registerEvents(new Events(this), this);
        combat = new Combat(this);
        getServer().getPluginManager().registerEvents(combat, this);
        lbs = new Boards(this);
        Cmds cmds = new Cmds(this);
        for (String n : Cmds.NAMES) {
            PluginCommand pc = getCommand(n);
            if (pc != null) { pc.setExecutor(cmds); pc.setTabCompleter(cmds); }
        }
        Bukkit.getScheduler().runTaskTimer(this, this::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, () -> data.save(), 6000L, 6000L);
        // keyall every 30 minutes
        Bukkit.getScheduler().runTaskTimer(this, () -> { if (!data.crateTypes.isEmpty()) keyAll(data.crateTypes.keySet().iterator().next(), 1, "&b30-minute reward"); }, 36000L, 36000L);
        for (Player p : Bukkit.getOnlinePlayers()) { data.get(p.getUniqueId()); lastMove.put(p.getUniqueId(), System.currentTimeMillis()); applyRank(p); }
    }

    @Override
    public void onDisable() {
        if (data != null) data.save();
    }

    // ---------- ranks / permissions ----------
    public Rank rank(UUID id) { return RANKS.getOrDefault(data.get(id).rank, RANKS.get("default")); }

    public boolean staff(CommandSender s) {
        return s.isOp() || (s instanceof Player p && rank(p.getUniqueId()).staff());
    }

    public boolean admin(CommandSender s) {
        return s.isOp() || (s instanceof Player p && (rank(p.getUniqueId()).key().equals("owner") || rank(p.getUniqueId()).key().equals("cowner")));
    }

    /** True if the location is inside the protected spawn area. */
    public boolean inSpawn(Location l) {
        Location s = data.spawn;
        if (s == null || l.getWorld() == null || !l.getWorld().equals(s.getWorld())) return false;
        double dx = l.getX() - s.getX(), dz = l.getZ() - s.getZ(), dy = l.getY() - s.getY();
        if (dy < -6 || dy > 32) return false;
        return data.spawnBuilt ? (dx >= -26 && dx <= 26 && dz >= -52 && dz <= 6) : (Math.abs(dx) <= 16 && Math.abs(dz) <= 16);
    }

    /** Only op / Owner can hand out Owner and Co-Owner. */
    public boolean isOwner(CommandSender s) {
        return s.isOp() || (s instanceof Player p && rank(p.getUniqueId()).key().equals("owner"));
    }

    public void applyRank(Player p) {
        Rank r = rank(p.getUniqueId());
        p.playerListName(LS.deserialize(r.prefix() + "&f" + p.getName()));
    }

    // ---------- tick: playtime, afk gems, scoreboard ----------
    private void tick() {
        ticks++;
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            Data.PD d = data.get(id);
            d.playtime++;
            d.name = p.getName();
            Long lm = lastMove.get(id);
            if (lm != null && now - lm > 300_000L && afk.add(id)) p.sendMessage(LS.deserialize("&7You are now AFK."));
            if (afk.contains(id) && ticks % 30 == 0) {
                d.gems += 5;
                p.sendActionBar(LS.deserialize("&d+5 gems &7(AFK)"));
            }
            board(p);
        }
    }

    public void board(Player p) {
        Data.PD d = data.get(p.getUniqueId());
        if (!d.scoreboard) {
            if (boards.remove(p.getUniqueId()) != null) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            return;
        }
        Scoreboard sb = boards.get(p.getUniqueId());
        if (sb == null) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective o = sb.registerNewObjective("ss", Criteria.DUMMY, LS.deserialize("&b&lICESMP"));
            o.setDisplaySlot(DisplaySlot.SIDEBAR);
            for (int i = 0; i < 9; i++) {
                Team t = sb.registerNewTeam("l" + i);
                String entry = "\u00a7" + Integer.toHexString(i) + "\u00a7r";
                t.addEntry(entry);
                o.getScore(entry).setScore(9 - i);
            }
            boards.put(p.getUniqueId(), sb);
        }
        String[] lines = {
            "&7&m--------------",
            "&bRank: " + rank(p.getUniqueId()).title(),
            "&aMoney: &f$" + fmt(d.money),
            "&dGems: &f" + d.gems,
            "&cKills: &f" + d.kills,
            "&6Deaths: &f" + d.deaths,
            "&eTime: &f" + time(d.playtime),
            "&bPing: &f" + p.getPing() + "ms",
            "&7&m--------------"
        };
        for (int i = 0; i < lines.length; i++) sb.getTeam("l" + i).prefix(LS.deserialize(lines[i]));
        if (p.getScoreboard() != sb) p.setScoreboard(sb);
    }

    public static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    public void keyAll(String type, int amount, String reason) {
        for (Player p : Bukkit.getOnlinePlayers()) give(p, crateKey(type, amount));
        Bukkit.broadcast(LS.deserialize("&6&lKEYALL &7\u00bb Everyone got &e" + amount + " " + cap(type) + " key(s)&7! (" + reason + "&7)"));
    }

    public ItemStack spawnerItem(EntityType t, String name, int amount) {
        ItemStack s = new ItemStack(Material.SPAWNER, amount);
        BlockStateMeta bsm = (BlockStateMeta) s.getItemMeta();
        CreatureSpawner cs = (CreatureSpawner) bsm.getBlockState();
        cs.setSpawnedType(t);
        bsm.setBlockState(cs);
        bsm.displayName(deco("&b" + name + " Spawner"));
        s.setItemMeta(bsm);
        return s;
    }

    // ---------- helpers ----------
    public static String fmt(double v) { return String.format("%,.0f", v); }

    public static String time(long s) { return (s / 3600) + "h " + ((s % 3600) / 60) + "m"; }

    public static Component deco(String s) { return LS.deserialize(s).decoration(TextDecoration.ITALIC, false); }

    public static ItemStack item(Material m, String name, String... lore) {
        ItemStack s = new ItemStack(m);
        ItemMeta im = s.getItemMeta();
        im.displayName(deco(name));
        if (lore.length > 0) { List<Component> l = new ArrayList<>(); for (String x : lore) l.add(deco(x)); im.lore(l); }
        s.setItemMeta(im);
        return s;
    }

    public ItemStack drill() {
        ItemStack s = item(Material.NETHERITE_PICKAXE, "&b&lDrill &7(3x3)", "&7Breaks a 3x3 area");
        ItemMeta im = s.getItemMeta();
        im.setUnbreakable(true);
        im.addEnchant(Enchantment.EFFICIENCY, 5, true);
        im.getPersistentDataContainer().set(drillKey, PersistentDataType.BYTE, (byte) 1);
        s.setItemMeta(im);
        return s;
    }

    public boolean isDrill(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(drillKey, PersistentDataType.BYTE);
    }

    public ItemStack crateKey(String type, int amount) {
        Data.Crate c = data.crateTypes.get(type);
        String disp = c != null ? c.color + "&l" + cap(type) + " Key" : "&e&lCrate Key";
        ItemStack s = item(Material.TRIPWIRE_HOOK, disp, "&7Right-click a " + cap(type) + " crate");
        ItemMeta im = s.getItemMeta();
        im.getPersistentDataContainer().set(keyKey, PersistentDataType.STRING, type);
        s.setItemMeta(im);
        s.setAmount(amount);
        return s;
    }

    /** Crate name this key opens, or null if not a key. Old (pre-5.6) keys open "common". */
    public String keyType(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        var pdc = it.getItemMeta().getPersistentDataContainer();
        if (pdc.has(keyKey, PersistentDataType.STRING)) return pdc.get(keyKey, PersistentDataType.STRING);
        if (pdc.has(keyKey, PersistentDataType.BYTE)) return "common";
        return null;
    }

    public boolean isKey(ItemStack it) { return keyType(it) != null; }

    public Data.CrateBlock crateAt(Block b) {
        for (Data.CrateBlock cb : data.crateBlocks) {
            Location l = cb.loc;
            if (l.getWorld() != null && l.getWorld().equals(b.getWorld()) && l.getBlockX() == b.getX() && l.getBlockY() == b.getY() && l.getBlockZ() == b.getZ()) return cb;
        }
        return null;
    }

    public boolean isCrate(Block b) { return crateAt(b) != null; }

    public static int count(Player p, Material m) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) if (it != null && it.getType() == m && !it.hasItemMeta()) n += it.getAmount();
        return n;
    }

    public static int take(Player p, Material m, int amount) {
        int left = amount;
        ItemStack[] c = p.getInventory().getStorageContents();
        for (int i = 0; i < c.length && left > 0; i++) {
            ItemStack it = c[i];
            if (it == null || it.getType() != m || it.hasItemMeta()) continue;
            int t = Math.min(left, it.getAmount());
            if (t == it.getAmount()) c[i] = null; else it.setAmount(it.getAmount() - t);
            left -= t;
        }
        p.getInventory().setStorageContents(c);
        return amount - left;
    }

    public static void give(Player p, ItemStack it) {
        p.getInventory().addItem(it).values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
    }

    public boolean toggleNv(Player p) {
        if (p.hasPotionEffect(PotionEffectType.NIGHT_VISION)) { p.removePotionEffect(PotionEffectType.NIGHT_VISION); return false; }
        p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0, false, false));
        return true;
    }

    public void rtp(Player p, int tries) {
        if (tries <= 0) { p.sendMessage(LS.deserialize("&cCouldn't find a safe spot, try again.")); return; }
        World w = p.getWorld().getEnvironment() == World.Environment.NORMAL ? p.getWorld() : Bukkit.getWorlds().get(0);
        int r = 5000;
        int x = ThreadLocalRandom.current().nextInt(-r, r);
        int z = ThreadLocalRandom.current().nextInt(-r, r);
        w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(c -> {
            int y = w.getHighestBlockYAt(x, z);
            Block b = w.getBlockAt(x, y, z);
            if (b.isLiquid() || b.getType() == Material.LAVA || b.getType() == Material.MAGMA_BLOCK || b.getType() == Material.CACTUS) { rtp(p, tries - 1); return; }
            p.teleportAsync(new Location(w, x + 0.5, y + 1, z + 0.5));
            p.sendMessage(LS.deserialize("&aTeleported to &f" + x + ", " + (y + 1) + ", " + z));
        });
    }
}
