package com.icesmp;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static com.icesmp.ICEsmp.LS;

public class Cmds implements CommandExecutor, TabCompleter {
    public static final String[] NAMES = {
        "shop", "sell", "ah", "order", "settings", "bal", "pay", "eco", "ban", "unban", "rank", "drill", "crate",
        "tpa", "tpahere", "tpaccept", "tpdeny", "tpaauto", "ec", "chest", "invsee", "ecsee", "rtp", "afk",
        "sethome", "home", "delhome", "nv", "vanish", "spawnfakestash", "keyall", "spawners", "menu", "spawn", "spawncreate", "setspawn", "leaderboard", "top"
    };

    private record Req(UUID from, boolean here, long time) {}

    private final ICEsmp pl;
    private final Data d;
    private final Map<UUID, Req> reqs = new HashMap<>();

    public Cmds(ICEsmp pl) { this.pl = pl; this.d = pl.data; }

    private boolean msg(CommandSender s, String m) { s.sendMessage(LS.deserialize(m)); return true; }
    private boolean no(CommandSender s) { return msg(s, "&cYou don't have permission."); }

    private Double dbl(String s) {
        try { double v = Double.parseDouble(s); return Double.isFinite(v) ? v : null; } catch (NumberFormatException e) { return null; }
    }
    private Integer num(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return null; }
    }
    private UUID uuid(String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) return p.getUniqueId();
        OfflinePlayer op = Bukkit.getOfflinePlayerIfCached(name);
        return op == null ? null : op.getUniqueId();
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String n = c.getName().toLowerCase();

        // ----- console-capable commands -----
        switch (n) {
            case "ban" -> {
                if (!pl.staff(s)) return no(s);
                if (a.length < 1) { if (s instanceof Player pb) { if (!(s.isOp() || pl.staff(s))) return no(s); pl.gui.openPicker(pb, "ban", 0); return true; } return msg(s, "&cUsage: /ban <player> [reason]"); }
                String reason = a.length > 1 ? String.join(" ", Arrays.copyOfRange(a, 1, a.length)) : "Banned by staff";
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "minecraft:ban " + a[0] + " " + reason);
                return msg(s, "&aBanned " + a[0] + ".");
            }
            case "unban" -> {
                if (!pl.staff(s)) return no(s);
                if (a.length < 1) return msg(s, "&cUsage: /unban <player>");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "minecraft:pardon " + a[0]);
                return msg(s, "&aUnbanned " + a[0] + ".");
            }
            case "rank" -> {
                if (!pl.admin(s)) return no(s);
                if (a.length == 0 && s instanceof Player pr) { pl.gui.openPicker(pr, "rank", 0); return true; }
                if (a.length >= 1 && a[0].equalsIgnoreCase("list")) return msg(s, "&7Ranks: &f" + String.join(", ", ICEsmp.RANKS.keySet()));
                if (a.length < 3 || !a[0].equalsIgnoreCase("set")) return msg(s, "&cUsage: /rank set <player> <rank> | /rank list");
                UUID id = uuid(a[1]);
                String r = a[2].toLowerCase();
                if (id == null || !ICEsmp.RANKS.containsKey(r)) return msg(s, "&cUnknown player or rank.");
                if ((r.equals("owner") || r.equals("cowner")) && !pl.isOwner(s)) return msg(s, "&cOnly the Owner can give that rank.");
                d.get(id).rank = r;
                Player t = Bukkit.getPlayer(id);
                if (t != null) pl.applyRank(t);
                return msg(s, "&aSet " + a[1] + " to rank " + r + ".");
            }
            case "eco" -> {
                if (!pl.staff(s)) return no(s);
                if (a.length < 3) return msg(s, "&cUsage: /eco <give|take|set> <player> <amount>");
                UUID id = uuid(a[1]);
                Double amt = dbl(a[2]);
                if (id == null || amt == null) return msg(s, "&cBad player or amount.");
                Data.PD pd = d.get(id);
                switch (a[0].toLowerCase()) {
                    case "give" -> pd.money += amt;
                    case "take" -> pd.money = Math.max(0, pd.money - amt);
                    case "set" -> pd.money = Math.max(0, amt);
                    default -> { return msg(s, "&cUsage: /eco <give|take|set> <player> <amount>"); }
                }
                return msg(s, "&aDone. New balance: &f$" + ICEsmp.fmt(pd.money));
            }
            case "bal" -> {
                UUID id = a.length > 0 ? uuid(a[0]) : (s instanceof Player pp ? pp.getUniqueId() : null);
                if (id == null) return msg(s, "&cPlayer not found.");
                Data.PD pd = d.get(id);
                return msg(s, "&aBalance: &f$" + ICEsmp.fmt(pd.money) + " &7| &dGems: &f" + pd.gems);
            }
            default -> { }
        }

        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        UUID id = p.getUniqueId();
        Data.PD pd = d.get(id);

        switch (n) {
            case "shop" -> pl.gui.openShop(p);
            case "ah" -> {
                if (a.length == 1 && a[0].equalsIgnoreCase("sell")) { pl.gui.openAhSell(p); return true; }
                if (a.length >= 2 && a[0].equalsIgnoreCase("sell")) {
                    Double price = dbl(a[1]);
                    ItemStack h = p.getInventory().getItemInMainHand();
                    if (price == null || price <= 0) return msg(p, "&cBad price.");
                    if (h.getType().isAir()) return msg(p, "&cHold the item you want to sell.");
                    long mine = d.ah.values().stream().filter(l -> l.seller.equals(id)).count();
                    if (mine >= 15) return msg(p, "&cMax 15 listings.");
                    Data.Listing l = new Data.Listing();
                    l.id = d.nextId++; l.seller = id; l.sellerName = p.getName(); l.item = h.clone(); l.price = price;
                    d.ah.put(l.id, l);
                    p.getInventory().setItemInMainHand(null);
                    return msg(p, "&aListed for &f$" + ICEsmp.fmt(price));
                }
                pl.gui.openAh(p, 0);
            }
            case "sell" -> {
                if (a.length == 0) { pl.gui.openSell(p); return true; }
                if (a[0].equalsIgnoreCase("all")) {
                    double t1 = pl.gui.sellAll(p);
                    return msg(p, t1 <= 0 ? "&cNothing to sell." : "&aSold everything for &f$" + ICEsmp.fmt(t1));
                }
                double t2 = pl.gui.sellHand(p);
                return msg(p, t2 <= 0 ? "&cCan't sell that." : "&aSold for &f$" + ICEsmp.fmt(t2));
            }
            case "order" -> {
                if (a.length == 0) { pl.gui.openOrders(p); return true; }
                switch (a[0].toLowerCase()) {
                    case "create" -> {
                        if (a.length == 1) { pl.gui.openOrderCreate(p); return true; }
                        ItemStack h = p.getInventory().getItemInMainHand();
                        Integer amt = a.length > 1 ? num(a[1]) : null;
                        Double each = a.length > 2 ? dbl(a[2]) : null;
                        if (h.getType().isAir() || amt == null || each == null || amt <= 0 || each <= 0)
                            return msg(p, "&cHold the item, then: /order create <amount> <priceEach>");
                        double total = amt * each;
                        if (pd.money < total) return msg(p, "&cYou need &f$" + ICEsmp.fmt(total) + "&c.");
                        pd.money -= total;
                        Data.Order o = new Data.Order();
                        o.id = d.nextId++; o.owner = id; o.ownerName = p.getName(); o.mat = h.getType();
                        o.remaining = amt; o.each = each;
                        d.orders.put(o.id, o);
                        return msg(p, "&aOrder created for " + amt + "x " + Gui.nice(o.mat) + ". &7Paid &f$" + ICEsmp.fmt(total) + " &7upfront.");
                    }
                    case "collect" -> {
                        int got = 0;
                        for (Iterator<Data.Order> it = d.orders.values().iterator(); it.hasNext();) {
                            Data.Order o = it.next();
                            if (!o.owner.equals(id)) continue;
                            int left = o.delivered;
                            while (left > 0) { int k = Math.min(left, 64); ICEsmp.give(p, new ItemStack(o.mat, k)); left -= k; got += k; }
                            o.delivered = 0;
                            if (o.remaining <= 0) it.remove();
                        }
                        return msg(p, got == 0 ? "&7Nothing to collect." : "&aCollected " + got + " items.");
                    }
                    case "cancel" -> {
                        double refund = 0;
                        for (Data.Order o : d.orders.values()) if (o.owner.equals(id) && o.remaining > 0) { refund += o.remaining * o.each; o.remaining = 0; }
                        pd.money += refund;
                        d.orders.values().removeIf(o -> o.owner.equals(id) && o.remaining <= 0 && o.delivered <= 0);
                        return msg(p, "&eOrders cancelled. Refunded &f$" + ICEsmp.fmt(refund));
                    }
                    default -> { return msg(p, "&cUsage: /order [create <amount> <priceEach> | collect | cancel]"); }
                }
            }
            case "settings" -> pl.gui.openSettings(p);
            case "pay" -> {
                if (a.length == 0) { pl.gui.openPicker(p, "pay", 0); return true; }
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                Double amt = a.length > 1 ? dbl(a[1]) : null;
                if (t == null || amt == null || amt <= 0) return msg(p, "&cUsage: /pay <player> <amount>");
                if (t.equals(p)) return msg(p, "&cYou can't pay yourself.");
                if (pd.money < amt) return msg(p, "&cNot enough money.");
                pd.money -= amt;
                d.get(t.getUniqueId()).money += amt;
                msg(t, "&a" + p.getName() + " paid you &f$" + ICEsmp.fmt(amt));
                return msg(p, "&aPaid " + t.getName() + " &f$" + ICEsmp.fmt(amt));
            }
            case "drill" -> {
                if (!pl.staff(p)) return no(p);
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : p;
                if (t == null) return msg(p, "&cPlayer not found.");
                ICEsmp.give(t, pl.drill());
                return msg(p, "&aGave a drill to " + t.getName());
            }
            case "crate" -> {
                String sub = a.length > 0 ? a[0].toLowerCase() : "";
                switch (sub) {
                    case "" -> pl.gui.openCrates(p);
                    case "list" -> { return msg(p, "&7Crates: &f" + String.join(", ", d.crateTypes.keySet())); }
                    case "create" -> {
                        if (!pl.staff(p)) return no(p);
                        String nm = a.length > 1 ? a[1].toLowerCase() : "";
                        Integer pr = a.length > 2 ? num(a[2]) : Integer.valueOf(25);
                        if (!nm.matches("[a-z0-9_]{1,16}") || d.crateTypes.containsKey(nm) || pr == null || pr < 0)
                            return msg(p, "&cUsage: /crate create <newname> [keyPriceInGems]");
                        String[] cols = {"&e", "&b", "&d", "&6", "&a", "&c", "&9"};
                        d.addCrate(nm, cols[d.crateTypes.size() % cols.length], pr, 1);
                        return msg(p, "&aCreated crate '" + nm + "'. Now: &f/crate loot " + nm + " &a, then &f/crate summon " + nm);
                    }
                    case "delete" -> {
                        if (!pl.staff(p)) return no(p);
                        String nm = a.length > 1 ? a[1].toLowerCase() : "";
                        if (d.crateTypes.remove(nm) == null) return msg(p, "&cNo such crate.");
                        d.crateBlocks.removeIf(cb -> cb.type.equals(nm));
                        return msg(p, "&eDeleted crate '" + nm + "'. Placed blocks of it stop working (remove them with /crate remove first next time).");
                    }
                    case "price" -> {
                        if (!pl.staff(p)) return no(p);
                        Data.Crate cr = a.length > 1 ? d.crateTypes.get(a[1].toLowerCase()) : null;
                        Integer pr = a.length > 2 ? num(a[2]) : null;
                        if (cr == null || pr == null || pr < 0) return msg(p, "&cUsage: /crate price <crate> <gems>");
                        cr.price = pr;
                        return msg(p, "&a" + ICEsmp.cap(cr.name) + " key now costs " + pr + " gems.");
                    }
                    case "summon" -> {
                        if (!pl.staff(p)) return no(p);
                        Data.Crate cr = a.length > 1 ? d.crateTypes.get(a[1].toLowerCase()) : null;
                        if (cr == null) return msg(p, "&cUsage: /crate summon <crate>  &7Crates: &f" + String.join(", ", d.crateTypes.keySet()));
                        Block t = p.getTargetBlockExact(6);
                        Block at = t != null ? t.getRelative(BlockFace.UP) : p.getLocation().getBlock();
                        at.setType(Material.ENDER_CHEST);
                        d.crateBlocks.add(new Data.CrateBlock(at.getLocation(), cr.name));
                        at.getWorld().spawn(at.getLocation().add(0.5, 1.0, 0.5), ArmorStand.class, as -> {
                            as.setInvisible(true); as.setMarker(true); as.setGravity(false);
                            as.customName(LS.deserialize(cr.color + "&l" + ICEsmp.cap(cr.name).toUpperCase() + " CRATE &7- right-click with key"));
                            as.setCustomNameVisible(true);
                        });
                        return msg(p, "&a" + ICEsmp.cap(cr.name) + " crate summoned.");
                    }
                    case "remove" -> {
                        if (!pl.staff(p)) return no(p);
                        Block t = p.getTargetBlockExact(6);
                        Data.CrateBlock cb = t == null ? null : pl.crateAt(t);
                        if (cb == null) return msg(p, "&cLook at a crate.");
                        d.crateBlocks.remove(cb);
                        t.getWorld().getNearbyEntities(t.getLocation().add(0.5, 1, 0.5), 1, 1, 1).stream().filter(en -> en instanceof ArmorStand).forEach(org.bukkit.entity.Entity::remove);
                        t.setType(Material.AIR);
                        return msg(p, "&aCrate removed.");
                    }
                    case "loot" -> {
                        if (!pl.staff(p)) return no(p);
                        if (a.length < 2 || !d.crateTypes.containsKey(a[1].toLowerCase())) return msg(p, "&cUsage: /crate loot <crate>  &7Crates: &f" + String.join(", ", d.crateTypes.keySet()));
                        pl.gui.openCrateLoot(p, a[1].toLowerCase());
                    }
                    case "key" -> {
                        if (!pl.staff(p)) return no(p);
                        String nm = a.length > 1 ? a[1].toLowerCase() : "";
                        Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : p;
                        Integer amt = a.length > 3 ? num(a[3]) : Integer.valueOf(1);
                        if (!d.crateTypes.containsKey(nm) || t == null || amt == null || amt <= 0) return msg(p, "&cUsage: /crate key <crate> [player] [amount]");
                        ICEsmp.give(t, pl.crateKey(nm, amt));
                        return msg(p, "&aGave " + amt + " " + nm + " key(s) to " + t.getName());
                    }
                    case "buy" -> {
                        Data.Crate cr = a.length > 1 ? d.crateTypes.get(a[1].toLowerCase()) : null;
                        if (cr == null) { pl.gui.openCrates(p); return true; }
                        if (pd.gems < cr.price) return msg(p, "&cA " + ICEsmp.cap(cr.name) + " key costs " + cr.price + " gems.");
                        pd.gems -= cr.price;
                        ICEsmp.give(p, pl.crateKey(cr.name, 1));
                        return msg(p, "&aBought a " + ICEsmp.cap(cr.name) + " key for " + cr.price + " gems.");
                    }
                    default -> { return msg(p, "&cUsage: /crate [list|create|delete|price|summon|remove|loot|key|buy]"); }
                }
            }

            // ----- teleport -----
            case "tpa", "tpahere" -> {
                if (a.length == 0) { pl.gui.openPicker(p, n, 0); return true; }
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                if (t == null || t.equals(p)) return msg(p, "&cUsage: /" + n + " <player>");
                Req r = new Req(id, n.equals("tpahere"), System.currentTimeMillis());
                if (d.get(t.getUniqueId()).tpaAuto) { doTp(r, t); return msg(p, "&a" + t.getName() + " auto-accepted."); }
                reqs.put(t.getUniqueId(), r);
                msg(t, "&e" + p.getName() + (r.here() ? " wants you to teleport to them." : " wants to teleport to you.") + " &7/tpaccept or /tpdeny");
                return msg(p, "&aRequest sent to " + t.getName() + ".");
            }
            case "tpaccept" -> {
                Req r = reqs.remove(id);
                if (r == null || System.currentTimeMillis() - r.time() > 60_000L) return msg(p, "&cNo pending request.");
                doTp(r, p);
            }
            case "tpdeny" -> {
                Req r = reqs.remove(id);
                if (r == null) return msg(p, "&cNo pending request.");
                Player f = Bukkit.getPlayer(r.from());
                if (f != null) msg(f, "&c" + p.getName() + " denied your request.");
                return msg(p, "&eDenied.");
            }
            case "tpaauto" -> {
                pd.tpaAuto = !pd.tpaAuto;
                return msg(p, "&dAuto-accept TPA: " + (pd.tpaAuto ? "&aON" : "&cOFF"));
            }
            case "rtp" -> { pl.rtp(p, 10); }
            case "sethome" -> {
                String nm = a.length > 0 ? a[0].toLowerCase() : "home";
                if (!nm.matches("[a-z0-9_]{1,16}")) return msg(p, "&cInvalid name.");
                if (!pd.homes.containsKey(nm) && pd.homes.size() >= 5) return msg(p, "&cMax 5 homes.");
                pd.homes.put(nm, p.getLocation());
                return msg(p, "&aHome '" + nm + "' set.");
            }
            case "home" -> {
                if (a.length == 0 || pd.homes.isEmpty()) { pl.gui.openHomes(p); return true; }
                String nm = a.length > 0 ? a[0].toLowerCase() : (pd.homes.size() == 1 ? pd.homes.keySet().iterator().next() : "home");
                Location l = pd.homes.get(nm);
                if (l == null) return msg(p, "&cHomes: &f" + String.join(", ", pd.homes.keySet()));
                p.teleportAsync(l);
                return msg(p, "&aTeleporting home...");
            }
            case "delhome" -> {
                String nm = a.length > 0 ? a[0].toLowerCase() : "home";
                return msg(p, pd.homes.remove(nm) != null ? "&aHome deleted." : "&cNo such home.");
            }

            // ----- utility -----
            case "ec" -> pl.gui.openEnder(p, id);
            case "chest" -> pl.gui.openChest(p);
            case "invsee", "ecsee" -> {
                if (!pl.staff(p)) return no(p);
                if (a.length == 0) { pl.gui.openPicker(p, n, 0); return true; }
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                if (t == null) return msg(p, "&cPlayer not found.");
                if (n.equals("invsee")) p.openInventory(t.getInventory()); else pl.gui.openEnder(p, t.getUniqueId());
            }
            case "afk" -> {
                if (pl.afk.remove(id)) return msg(p, "&7You are no longer AFK.");
                pl.afk.add(id);
                return msg(p, "&7You are now AFK. &d+5 gems every 30s");
            }
            case "nv" -> msg(p, "&eNight vision: " + (pl.toggleNv(p) ? "&aON" : "&cOFF"));
            case "vanish" -> {
                if (!pl.staff(p)) return no(p);
                if (pl.vanished.remove(id)) {
                    for (Player o : Bukkit.getOnlinePlayers()) o.showPlayer(pl, p);
                    return msg(p, "&eVanish: &cOFF");
                }
                pl.vanished.add(id);
                for (Player o : Bukkit.getOnlinePlayers()) if (!pl.staff(o)) o.hidePlayer(pl, p);
                return msg(p, "&eVanish: &aON");
            }
            case "spawnfakestash" -> {
                if (!pl.staff(p)) return no(p);
                Block t = p.getTargetBlockExact(8);
                Block base = t != null ? t.getRelative(BlockFace.UP) : p.getLocation().getBlock();
                Block[] spots = { base, base.getRelative(1, 0, 0), base.getRelative(0, 0, 1), base.getRelative(1, 0, 1) };
                for (int i = 0; i < spots.length; i++) spots[i].setType(i == 3 ? Material.BARREL : Material.CHEST);
                Material[] loot = { Material.DIAMOND, Material.GOLD_INGOT, Material.IRON_INGOT, Material.EMERALD, Material.ROTTEN_FLESH,
                    Material.COOKED_BEEF, Material.ARROW, Material.COAL, Material.NETHERITE_SCRAP, Material.GOLDEN_APPLE };
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                for (Block b : spots) {
                    if (!(b.getState() instanceof Container cont)) continue;
                    int items = 6 + rnd.nextInt(7);
                    for (int i = 0; i < items; i++) {
                        Material m = loot[rnd.nextInt(loot.length)];
                        int amt = (m == Material.DIAMOND || m == Material.NETHERITE_SCRAP || m == Material.GOLDEN_APPLE) ? 1 + rnd.nextInt(2) : 1 + rnd.nextInt(16);
                        cont.getInventory().setItem(rnd.nextInt(cont.getInventory().getSize()), new ItemStack(m, amt));
                    }
                }
                return msg(p, "&aFake stash spawned.");
            }
            case "keyall" -> {
                if (!pl.staff(p)) return no(p);
                String type = a.length > 0 ? a[0].toLowerCase() : "";
                Integer amt = a.length > 1 ? num(a[1]) : Integer.valueOf(1);
                if (!d.crateTypes.containsKey(type) || amt == null || amt <= 0 || amt > 64)
                    return msg(p, "&cUsage: /keyall <crate> [amount 1-64]  &7Crates: &f" + String.join(", ", d.crateTypes.keySet()));
                pl.keyAll(type, amt, "&7by " + p.getName());
            }
            case "spawn" -> {
                if (pl.data.spawn == null) return msg(p, "&cSpawn isn't set yet. Staff: /spawncreate or /setspawn");
                p.teleportAsync(pl.data.spawn);
                return msg(p, "&aTeleporting to spawn...");
            }
            case "setspawn" -> {
                if (!pl.staff(p)) return no(p);
                pl.data.spawn = p.getLocation();
                pl.data.spawnBuilt = false;
                p.getWorld().setSpawnLocation(p.getLocation());
                return msg(p, "&aSpawn set here.");
            }
            case "spawncreate" -> {
                if (!pl.staff(p)) return no(p);
                msg(p, "&eBuilding spawn north of you... stay close, takes ~20 seconds.");
                SpawnBuilder sb = new SpawnBuilder(p.getLocation());
                sb.start(pl, () -> {
                    Location sp = sb.spawnPoint();
                    pl.data.spawn = sp;
                    pl.data.spawnBuilt = true;
                    sp.getWorld().setSpawnLocation(sp);
                    p.sendMessage(LS.deserialize("&aSpawn built! Use &f/spawn &ato come back."));
                });
            }
            case "top" -> pl.gui.openTop(p);
            case "leaderboard" -> {
                if (!pl.staff(p)) return no(p);
                String sub = a.length > 0 ? a[0].toLowerCase() : "";
                switch (sub) {
                    case "create" -> {
                        String stat = a.length > 1 ? a[1].toLowerCase() : "";
                        if (!Boards.TITLES.containsKey(stat)) return msg(p, "&cUsage: /leaderboard create <" + String.join("|", Boards.TITLES.keySet()) + ">");
                        Data.Board b = new Data.Board();
                        b.id = d.nextId++;
                        b.loc = p.getEyeLocation().add(p.getLocation().getDirection().multiply(2));
                        b.stat = stat;
                        d.boards.add(b);
                        pl.lbs.update();
                        return msg(p, "&aLeaderboard '" + stat + "' placed in front of you. Updates every 30s.");
                    }
                    case "remove" -> {
                        Data.Board near = null; double best = 8;
                        for (Data.Board b : d.boards) {
                            if (b.loc.getWorld() == null || !b.loc.getWorld().equals(p.getWorld())) continue;
                            double dist = b.loc.distance(p.getLocation());
                            if (dist < best) { best = dist; near = b; }
                        }
                        if (near == null) return msg(p, "&cStand within 8 blocks of a leaderboard.");
                        pl.lbs.removeEntity(near);
                        d.boards.remove(near);
                        return msg(p, "&aLeaderboard removed.");
                    }
                    case "list" -> { return msg(p, "&7Leaderboards placed: &f" + d.boards.size()); }
                    default -> { return msg(p, "&cUsage: /leaderboard <create <stat> | remove | list>"); }
                }
            }
            case "spawners" -> pl.gui.openSpawners(p);
            case "menu" -> pl.gui.openHub(p);
            default -> { }
        }
        return true;
    }

    private void doTp(Req r, Player target) {
        Player from = Bukkit.getPlayer(r.from());
        if (from == null) return;
        if (r.here()) { target.teleportAsync(from.getLocation()); msg(target, "&aTeleporting to " + from.getName() + "..."); }
        else { from.teleportAsync(target.getLocation()); msg(from, "&aTeleporting to " + target.getName() + "..."); }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        String n = c.getName().toLowerCase();
        List<String> opts = null;
        if (a.length == 1) {
            switch (n) {
                case "crate" -> opts = List.of("list", "create", "delete", "price", "summon", "remove", "loot", "key", "buy");
                case "leaderboard" -> opts = List.of("create", "remove", "list");
                case "keyall" -> opts = new ArrayList<>(d.crateTypes.keySet());
                case "order" -> opts = List.of("create", "collect", "cancel");
                case "rank" -> opts = List.of("set", "list");
                case "eco" -> opts = List.of("give", "take", "set");
                case "sell" -> opts = List.of("hand", "all");
                case "ah" -> opts = List.of("sell");
                default -> { }
            }
        } else if (a.length == 2 && n.equals("crate") && !a[0].equalsIgnoreCase("create")) {
            opts = new ArrayList<>(d.crateTypes.keySet());
        } else if (a.length == 2 && n.equals("leaderboard") && a[0].equalsIgnoreCase("create")) {
            opts = new ArrayList<>(Boards.TITLES.keySet());
        } else if (a.length == 3 && n.equals("rank")) {
            opts = new ArrayList<>(ICEsmp.RANKS.keySet());
        }
        if (opts != null) {
            String pre = a[a.length - 1].toLowerCase();
            return opts.stream().filter(o -> o.startsWith(pre)).toList();
        }
        boolean playerArg = switch (n) {
            case "tpa", "tpahere", "pay", "bal", "ban", "unban", "invsee", "ecsee", "drill" -> a.length == 1;
            case "eco", "rank" -> a.length == 2;
            case "crate" -> a.length == 2 && a[0].equalsIgnoreCase("key");
            default -> false;
        };
        return playerArg ? null : List.of();
    }
}
