package com.icesmp;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

import static com.icesmp.ICEsmp.*;

public class Gui implements Listener {
    public static class Menu implements InventoryHolder {
        public final String type;
        public String data = "";
        public int page;
        public final int[] ids = new int[54];
        public final List<UUID> list = new ArrayList<>();
        public Inventory inv;
        public Menu(String t) { type = t; }
        @Override public Inventory getInventory() { return inv; }
    }

    private static class Draft { Material mat; int amt = 1; double price = 10; }

    public record Sp(EntityType type, Material icon, String name, long price) {}

    public static final List<Sp> SPAWNERS = List.of(
        new Sp(EntityType.COW, Material.COW_SPAWN_EGG, "Cow", 400),
        new Sp(EntityType.PIG, Material.PIG_SPAWN_EGG, "Pig", 400),
        new Sp(EntityType.ZOMBIE, Material.ZOMBIE_SPAWN_EGG, "Zombie", 600),
        new Sp(EntityType.SKELETON, Material.SKELETON_SPAWN_EGG, "Skeleton", 800),
        new Sp(EntityType.SPIDER, Material.SPIDER_SPAWN_EGG, "Spider", 800),
        new Sp(EntityType.CREEPER, Material.CREEPER_SPAWN_EGG, "Creeper", 1000),
        new Sp(EntityType.SLIME, Material.SLIME_SPAWN_EGG, "Slime", 1200),
        new Sp(EntityType.BLAZE, Material.BLAZE_SPAWN_EGG, "Blaze", 1500),
        new Sp(EntityType.ENDERMAN, Material.ENDERMAN_SPAWN_EGG, "Enderman", 1500),
        new Sp(EntityType.IRON_GOLEM, Material.IRON_BLOCK, "Iron Golem", 2500)
    );

    public static final LinkedHashMap<Material, Double> SHOP = new LinkedHashMap<>();
    static {
        Object[][] x = {
            {Material.COBBLESTONE, 4.0}, {Material.OAK_LOG, 8.0}, {Material.SAND, 6.0}, {Material.BREAD, 15.0},
            {Material.COOKED_BEEF, 30.0}, {Material.ARROW, 5.0}, {Material.COAL, 20.0}, {Material.REDSTONE, 25.0},
            {Material.LAPIS_LAZULI, 25.0}, {Material.COPPER_INGOT, 15.0}, {Material.IRON_INGOT, 60.0}, {Material.GOLD_INGOT, 100.0},
            {Material.QUARTZ, 40.0}, {Material.OBSIDIAN, 150.0}, {Material.BLAZE_ROD, 150.0}, {Material.ENDER_PEARL, 250.0},
            {Material.TNT, 200.0}, {Material.GOLDEN_APPLE, 400.0}, {Material.EMERALD, 400.0}, {Material.DIAMOND, 500.0},
            {Material.EXPERIENCE_BOTTLE, 300.0}, {Material.SHULKER_SHELL, 1500.0}, {Material.SHULKER_BOX, 2500.0},
            {Material.TOTEM_OF_UNDYING, 5000.0}, {Material.NETHERITE_SCRAP, 2500.0}, {Material.NETHERITE_INGOT, 6000.0},
            {Material.ELYTRA, 8000.0}, {Material.BEACON, 15000.0}, {Material.ENCHANTED_GOLDEN_APPLE, 20000.0}
        };
        for (Object[] o : x) SHOP.put((Material) o[0], (Double) o[1]);
    }

    private final ICEsmp pl;
    private final Data d;
    private final Map<UUID, Draft> drafts = new HashMap<>();

    public Gui(ICEsmp pl) { this.pl = pl; this.d = pl.data; }

    public double sell(Material m, Player p) { return SHOP.getOrDefault(m, 0.0) * 0.5 * pl.rank(p.getUniqueId()).mult(); }

    static String nice(Material m) {
        StringBuilder sb = new StringBuilder();
        for (String w : m.name().toLowerCase().split("_")) sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' ');
        return sb.toString().trim();
    }

    private Menu menu(String type, int size, String title) {
        Menu m = new Menu(type);
        m.inv = Bukkit.createInventory(m, size, Component.text(title));
        return m;
    }

    private void say(Player p, String s) { p.sendMessage(LS.deserialize(s)); }
    private void later(Runnable r) { Bukkit.getScheduler().runTask(pl, r); }

    // ================= HUB =================
    public void openHub(Player p) {
        Menu m = menu("hub", 36, "ICEsmp Menu");
        m.inv.setItem(10, item(Material.EMERALD, "&aShop"));
        m.inv.setItem(11, item(Material.GOLD_BLOCK, "&6Auction House"));
        m.inv.setItem(12, item(Material.WRITABLE_BOOK, "&eOrders"));
        m.inv.setItem(13, item(Material.HOPPER, "&aSell"));
        m.inv.setItem(14, item(Material.RED_BED, "&cHomes"));
        m.inv.setItem(15, item(Material.SPAWNER, "&dSpawners &7(gems)"));
        m.inv.setItem(16, item(Material.COMPARATOR, "&7Settings"));
        m.inv.setItem(19, item(Material.ENDER_PEARL, "&bTPA"));
        m.inv.setItem(20, item(Material.ENDER_EYE, "&bTPA Here"));
        m.inv.setItem(21, item(Material.GOLD_INGOT, "&ePay a player"));
        m.inv.setItem(22, item(Material.CHEST, "&fPersonal Chest"));
        m.inv.setItem(23, item(Material.ENDER_CHEST, "&5Ender Chest"));
        m.inv.setItem(24, item(Material.COMPASS, "&bRandom Teleport"));
        m.inv.setItem(25, item(Material.GOLDEN_CARROT, "&eNight Vision"));
        m.inv.setItem(28, item(Material.CLOCK, "&7Toggle AFK &8(+5 gems / 30s)"));
        p.openInventory(m.inv);
    }

    private void hubClick(Player p, int s) {
        switch (s) {
            case 10 -> openShop(p);
            case 11 -> openAh(p, 0);
            case 12 -> openOrders(p);
            case 13 -> openSell(p);
            case 14 -> openHomes(p);
            case 15 -> openSpawners(p);
            case 16 -> openSettings(p);
            case 19 -> openPicker(p, "tpa", 0);
            case 20 -> openPicker(p, "tpahere", 0);
            case 21 -> openPicker(p, "pay", 0);
            case 22 -> openChest(p);
            case 23 -> { p.closeInventory(); later(() -> p.openInventory(p.getEnderChest())); }
            case 24 -> { p.closeInventory(); pl.rtp(p, 10); }
            case 25 -> { boolean on = pl.toggleNv(p); say(p, "&eNight vision: " + (on ? "&aON" : "&cOFF")); }
            case 28 -> { p.closeInventory(); later(() -> p.performCommand("afk")); }
            default -> { }
        }
    }

    // ================= SHOP =================
    public void openShop(Player p) {
        Menu m = menu("shop", 54, "Shop");
        int i = 0;
        for (Map.Entry<Material, Double> e : SHOP.entrySet()) {
            if (i >= 45) break;
            m.inv.setItem(i++, item(e.getKey(), "&f" + nice(e.getKey()),
                "&aBuy: &f$" + fmt(e.getValue()) + " &7(L-click 1 / Shift 64)",
                "&cSell: &f$" + fmt(sell(e.getKey(), p)) + " &7(R-click 1 / Shift all)"));
        }
        m.inv.setItem(45, item(Material.SPAWNER, "&dSpawners &7(gems)"));
        m.inv.setItem(46, item(Material.WRITABLE_BOOK, "&eOrders"));
        m.inv.setItem(47, item(Material.GOLD_BLOCK, "&6Auction House"));
        m.inv.setItem(48, item(Material.HOPPER, "&aSell GUI"));
        m.inv.setItem(49, item(Material.GOLD_INGOT, "&eBalance: &f$" + fmt(d.get(p.getUniqueId()).money)));
        p.openInventory(m.inv);
    }

    private void shopClick(Player p, int slot, ClickType c) {
        switch (slot) {
            case 45 -> { openSpawners(p); return; }
            case 46 -> { openOrders(p); return; }
            case 47 -> { openAh(p, 0); return; }
            case 48 -> { openSell(p); return; }
            default -> { }
        }
        List<Material> mats = new ArrayList<>(SHOP.keySet());
        if (slot < 0 || slot >= mats.size() || slot >= 45) return;
        Material mat = mats.get(slot);
        double price = SHOP.get(mat);
        Data.PD pd = d.get(p.getUniqueId());
        if (c.isLeftClick()) {
            int amt = c.isShiftClick() ? 64 : 1;
            double cost = price * amt;
            if (pd.money < cost) { say(p, "&cNot enough money."); return; }
            pd.money -= cost;
            give(p, new ItemStack(mat, amt));
            say(p, "&aBought " + amt + "x " + nice(mat) + " for &f$" + fmt(cost));
        } else if (c.isRightClick()) {
            int amt = c.isShiftClick() ? count(p, mat) : 1;
            int got = take(p, mat, amt);
            if (got == 0) { say(p, "&cYou have none to sell."); return; }
            double pay = got * sell(mat, p);
            pd.money += pay;
            say(p, "&aSold " + got + "x " + nice(mat) + " for &f$" + fmt(pay));
        } else return;
        p.getOpenInventory().getTopInventory().setItem(49, item(Material.GOLD_INGOT, "&eBalance: &f$" + fmt(pd.money)));
    }

    // ================= SELL GUI =================
    public void openSell(Player p) {
        Menu m = menu("sell", 54, "Sell - put items in, close to sell");
        for (int i = 45; i < 54; i++) m.inv.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));
        m.inv.setItem(47, item(Material.PAPER, "&eHow it works", "&7Put sellable items above", "&7and close this menu to sell."));
        m.inv.setItem(49, item(Material.EMERALD, "&a&lSELL ALL", "&7Click to sell every sellable", "&7item in your inventory"));
        m.inv.setItem(51, item(Material.GOLD_INGOT, "&eBalance: &f$" + fmt(d.get(p.getUniqueId()).money)));
        p.openInventory(m.inv);
    }

    public double sellAll(Player p) {
        double total = 0;
        for (Material mt : SHOP.keySet()) total += take(p, mt, count(p, mt)) * sell(mt, p);
        d.get(p.getUniqueId()).money += total;
        return total;
    }

    private void sellAllButton(Player p) {
        double t = sellAll(p);
        say(p, t <= 0 ? "&cNothing to sell." : "&aSold everything for &f$" + fmt(t));
        p.getOpenInventory().getTopInventory().setItem(51, item(Material.GOLD_INGOT, "&eBalance: &f$" + fmt(d.get(p.getUniqueId()).money)));
    }

    // ================= AUCTION HOUSE =================
    public void openAh(Player p, int page) {
        Menu m = menu("ah", 54, "Auction House - Page " + (page + 1));
        m.page = page;
        List<Data.Listing> ls = new ArrayList<>(d.ah.values());
        int start = page * 45;
        for (int i = 0; i < 45 && start + i < ls.size(); i++) {
            Data.Listing l = ls.get(start + i);
            ItemStack it = l.item.clone();
            ItemMeta im = it.getItemMeta();
            List<Component> lore = im.hasLore() ? new ArrayList<>(im.lore()) : new ArrayList<>();
            lore.add(Component.empty());
            lore.add(deco("&aPrice: &f$" + fmt(l.price)));
            lore.add(deco("&7Seller: " + l.sellerName));
            lore.add(deco(l.seller.equals(p.getUniqueId()) ? "&cClick to cancel" : "&eClick to buy"));
            im.lore(lore);
            it.setItemMeta(im);
            m.inv.setItem(i, it);
            m.ids[i] = l.id;
        }
        if (page > 0) m.inv.setItem(45, item(Material.ARROW, "&ePrevious page"));
        if (start + 45 < ls.size()) m.inv.setItem(53, item(Material.ARROW, "&eNext page"));
        m.inv.setItem(49, item(Material.ANVIL, "&aList item in your hand", "&7Click to set a price"));
        p.openInventory(m.inv);
    }

    private void ahClick(Player p, Menu m, int s) {
        if (s == 45 && m.inv.getItem(45) != null) { openAh(p, m.page - 1); return; }
        if (s == 53 && m.inv.getItem(53) != null) { openAh(p, m.page + 1); return; }
        if (s == 49) { openAhSell(p); return; }
        if (s < 0 || s >= 45 || m.ids[s] == 0) return;
        Data.Listing l = d.ah.get(m.ids[s]);
        if (l == null) { say(p, "&cThat listing is gone."); openAh(p, m.page); return; }
        if (l.seller.equals(p.getUniqueId())) {
            d.ah.remove(l.id);
            give(p, l.item);
            say(p, "&eListing cancelled.");
            openAh(p, m.page);
            return;
        }
        Data.PD pd = d.get(p.getUniqueId());
        if (pd.money < l.price) { say(p, "&cNot enough money."); return; }
        pd.money -= l.price;
        d.get(l.seller).money += l.price;
        d.ah.remove(l.id);
        give(p, l.item);
        say(p, "&aBought item for &f$" + fmt(l.price));
        Player sp = Bukkit.getPlayer(l.seller);
        if (sp != null) say(sp, "&a" + p.getName() + " bought your listing for &f$" + fmt(l.price));
        openAh(p, m.page);
    }

    // ================= AH SELL + ORDER CREATE (draft editors) =================
    public void openAhSell(Player p) {
        Draft dr = new Draft(); dr.price = 100;
        drafts.put(p.getUniqueId(), dr);
        Menu m = menu("ahsell", 54, "List item in hand");
        render(m, p);
        p.openInventory(m.inv);
    }

    public void openOrderCreate(Player p) {
        drafts.put(p.getUniqueId(), new Draft());
        Menu m = menu("ordercreate", 54, "Create Order");
        render(m, p);
        p.openInventory(m.inv);
    }

    private static final int[] PSLOTS = {28, 29, 30, 32, 33, 34};
    private static final int[] ASLOTS = {19, 20, 21, 23, 24, 25};
    private static final int[] ADELTA = {-64, -10, -1, 1, 10, 64};

    private int[] steps(boolean order) {
        return order ? new int[]{-100, -10, -1, 1, 10, 100} : new int[]{-10000, -1000, -100, 100, 1000, 10000};
    }

    private void render(Menu m, Player p) {
        Draft dr = drafts.computeIfAbsent(p.getUniqueId(), k -> new Draft());
        boolean order = m.type.equals("ordercreate");
        Inventory inv = m.inv;
        if (order) {
            inv.setItem(13, dr.mat == null ? item(Material.BARRIER, "&cNo item chosen", "&7Click ANY item in your", "&7inventory to pick it")
                : item(dr.mat, "&f" + nice(dr.mat), "&7Item to order"));
            for (int i = 0; i < 6; i++) inv.setItem(ASLOTS[i], item(ADELTA[i] < 0 ? Material.RED_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE, (ADELTA[i] > 0 ? "&a+" : "&c") + ADELTA[i]));
            inv.setItem(22, item(Material.PAPER, "&eAmount: &f" + dr.amt));
        } else {
            ItemStack h = p.getInventory().getItemInMainHand();
            inv.setItem(13, h.getType().isAir() ? item(Material.BARRIER, "&cHold an item first") : h.clone());
        }
        int[] st = steps(order);
        for (int i = 0; i < 6; i++) inv.setItem(PSLOTS[i], item(st[i] < 0 ? Material.RED_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE, (st[i] > 0 ? "&a+$" : "&c-$") + Math.abs(st[i])));
        inv.setItem(31, item(Material.GOLD_NUGGET, "&ePrice" + (order ? " each" : "") + ": &f$" + fmt(dr.price)));
        inv.setItem(40, order ? item(Material.LIME_CONCRETE, "&a&lCONFIRM ORDER", "&7Total (paid upfront): &f$" + fmt(dr.amt * dr.price))
            : item(Material.LIME_CONCRETE, "&a&lLIST ITEM", "&7For: &f$" + fmt(dr.price)));
        inv.setItem(49, item(Material.ARROW, "&7Back"));
    }

    private void draftClick(Player p, Menu m, int s) {
        Draft dr = drafts.computeIfAbsent(p.getUniqueId(), k -> new Draft());
        boolean order = m.type.equals("ordercreate");
        int[] st = steps(order);
        for (int i = 0; i < 6; i++) {
            if (s == PSLOTS[i]) { dr.price = Math.max(1, Math.min(1_000_000_000, dr.price + st[i])); render(m, p); return; }
            if (order && s == ASLOTS[i]) { dr.amt = Math.max(1, Math.min(2304, dr.amt + ADELTA[i])); render(m, p); return; }
        }
        if (s == 49) { if (order) openOrders(p); else openAh(p, 0); return; }
        if (s != 40) return;
        Data.PD pd = d.get(p.getUniqueId());
        UUID id = p.getUniqueId();
        if (order) {
            if (dr.mat == null) { say(p, "&cPick an item first (click it in your inventory)."); return; }
            double total = dr.amt * dr.price;
            if (pd.money < total) { say(p, "&cYou need &f$" + fmt(total) + "&c."); return; }
            pd.money -= total;
            Data.Order o = new Data.Order();
            o.id = d.nextId++; o.owner = id; o.ownerName = p.getName(); o.mat = dr.mat; o.remaining = dr.amt; o.each = dr.price;
            d.orders.put(o.id, o);
            say(p, "&aOrder created: " + dr.amt + "x " + nice(o.mat) + " @ $" + fmt(o.each) + " each.");
            drafts.remove(id);
            openOrders(p);
        } else {
            ItemStack h = p.getInventory().getItemInMainHand();
            if (h.getType().isAir()) { say(p, "&cHold the item you want to list."); return; }
            long mine = d.ah.values().stream().filter(l -> l.seller.equals(id)).count();
            if (mine >= 15) { say(p, "&cMax 15 listings."); return; }
            Data.Listing l = new Data.Listing();
            l.id = d.nextId++; l.seller = id; l.sellerName = p.getName(); l.item = h.clone(); l.price = dr.price;
            d.ah.put(l.id, l);
            p.getInventory().setItemInMainHand(null);
            say(p, "&aListed for &f$" + fmt(dr.price));
            drafts.remove(id);
            openAh(p, 0);
        }
    }

    // ================= ORDERS =================
    public void openOrders(Player p) {
        Menu m = menu("orders", 54, "Orders");
        int i = 0;
        for (Data.Order o : d.orders.values()) {
            if (o.remaining <= 0 || i >= 45) continue;
            m.inv.setItem(i, item(o.mat, "&f" + nice(o.mat),
                "&7Buyer: " + o.ownerName, "&7Needed: &f" + o.remaining, "&aPays: &f$" + fmt(o.each) + " each",
                "&eClick to fill from your inventory"));
            m.ids[i] = o.id;
            i++;
        }
        m.inv.setItem(45, item(Material.WRITABLE_BOOK, "&a&lCreate Order", "&7Pick ANY item, amount & price"));
        m.inv.setItem(47, item(Material.CHEST, "&eCollect delivered items"));
        m.inv.setItem(49, item(Material.BARRIER, "&cCancel my orders", "&7Refunds unfilled amounts"));
        m.inv.setItem(53, item(Material.EMERALD, "&aShop"));
        p.openInventory(m.inv);
    }

    public void collectOrders(Player p) {
        UUID id = p.getUniqueId();
        int got = 0;
        for (Iterator<Data.Order> it = d.orders.values().iterator(); it.hasNext();) {
            Data.Order o = it.next();
            if (!o.owner.equals(id)) continue;
            int left = o.delivered;
            while (left > 0) { int k = Math.min(left, 64); give(p, new ItemStack(o.mat, k)); left -= k; got += k; }
            o.delivered = 0;
            if (o.remaining <= 0) it.remove();
        }
        say(p, got == 0 ? "&7Nothing to collect." : "&aCollected " + got + " items.");
    }

    public void cancelOrders(Player p) {
        UUID id = p.getUniqueId();
        double refund = 0;
        for (Data.Order o : d.orders.values()) if (o.owner.equals(id) && o.remaining > 0) { refund += o.remaining * o.each; o.remaining = 0; }
        d.get(id).money += refund;
        d.orders.values().removeIf(o -> o.owner.equals(id) && o.remaining <= 0 && o.delivered <= 0);
        say(p, "&eOrders cancelled. Refunded &f$" + fmt(refund));
    }

    private void orderClick(Player p, Menu m, int s) {
        switch (s) {
            case 45 -> { openOrderCreate(p); return; }
            case 47 -> { collectOrders(p); return; }
            case 49 -> { cancelOrders(p); openOrders(p); return; }
            case 53 -> { openShop(p); return; }
            default -> { }
        }
        if (s < 0 || s >= 45 || m.ids[s] == 0) return;
        Data.Order o = d.orders.get(m.ids[s]);
        if (o == null || o.remaining <= 0) { say(p, "&cOrder no longer available."); openOrders(p); return; }
        if (o.owner.equals(p.getUniqueId())) { say(p, "&cYou can't fill your own order."); return; }
        int n = Math.min(o.remaining, count(p, o.mat));
        if (n <= 0) { say(p, "&cYou don't have any " + nice(o.mat) + "."); return; }
        int got = take(p, o.mat, n);
        o.remaining -= got;
        o.delivered += got;
        double pay = got * o.each;
        d.get(p.getUniqueId()).money += pay;
        say(p, "&aFilled " + got + "x for &f$" + fmt(pay));
        Player op = Bukkit.getPlayer(o.owner);
        if (op != null) say(op, "&a" + p.getName() + " filled " + got + "x " + nice(o.mat) + " of your order. &7Collect in /order");
        openOrders(p);
    }

    // ================= HOMES =================
    public void openHomes(Player p) {
        Menu m = menu("home", 27, "Homes");
        Data.PD pd = d.get(p.getUniqueId());
        List<String> names = new ArrayList<>(pd.homes.keySet());
        m.data = String.join(",", names);
        for (int i = 0; i < 5; i++) {
            if (i < names.size()) m.inv.setItem(10 + i, item(Material.RED_BED, "&c" + names.get(i), "&aLeft-click: teleport", "&cRight-click: delete"));
            else m.inv.setItem(10 + i, item(Material.LIGHT_GRAY_BED, "&7Empty slot", "&eClick to set a home here"));
        }
        p.openInventory(m.inv);
    }

    private void homeClick(Player p, Menu m, int s, ClickType c) {
        int idx = s - 10;
        if (idx < 0 || idx > 4) return;
        Data.PD pd = d.get(p.getUniqueId());
        String[] names = m.data.isEmpty() ? new String[0] : m.data.split(",");
        if (idx < names.length) {
            String nm = names[idx];
            if (c.isRightClick()) { pd.homes.remove(nm); say(p, "&eHome deleted."); openHomes(p); }
            else {
                Location l = pd.homes.get(nm);
                if (l == null) { openHomes(p); return; }
                p.closeInventory();
                p.teleportAsync(l);
                say(p, "&aTeleporting to " + nm + "...");
            }
        } else {
            String nm = null;
            for (int k = 1; k <= 99; k++) if (!pd.homes.containsKey("home" + k)) { nm = "home" + k; break; }
            if (nm == null) return;
            pd.homes.put(nm, p.getLocation());
            say(p, "&aHome '" + nm + "' set.");
            openHomes(p);
        }
    }

    // ================= SPAWNERS (gems) =================
    public void openSpawners(Player p) {
        Menu m = menu("spawners", 36, "Spawner Shop (Gems)");
        for (int i = 0; i < SPAWNERS.size(); i++) {
            Sp sp = SPAWNERS.get(i);
            m.inv.setItem(10 + i + (i >= 7 ? 2 : 0), item(sp.icon(), "&b" + sp.name() + " Spawner", "&dPrice: &f" + sp.price() + " gems", "&eClick to buy"));
        }
        m.inv.setItem(31, item(Material.NETHER_STAR, "&dYour gems: &f" + d.get(p.getUniqueId()).gems, "&7Earn gems with /afk"));
        p.openInventory(m.inv);
    }

    private int spawnerIndex(int slot) {
        for (int i = 0; i < SPAWNERS.size(); i++) if (10 + i + (i >= 7 ? 2 : 0) == slot) return i;
        return -1;
    }

    public void openSpawnBuy(Player p, int idx) {
        Sp sp = SPAWNERS.get(idx);
        Menu m = menu("spawnbuy", 27, sp.name() + " Spawner");
        m.data = String.valueOf(idx);
        m.inv.setItem(4, pl.spawnerItem(sp.type(), sp.name(), 1));
        int[] amts = {1, 5, 10, 25};
        int[] slots = {10, 12, 14, 16};
        for (int i = 0; i < 4; i++)
            m.inv.setItem(slots[i], item(Material.LIME_CONCRETE, "&aBuy x" + amts[i], "&dCost: &f" + (sp.price() * amts[i]) + " gems"));
        m.inv.setItem(22, item(Material.ARROW, "&7Back"));
        p.openInventory(m.inv);
    }

    private void spawnBuyClick(Player p, Menu m, int s) {
        if (s == 22) { openSpawners(p); return; }
        int[] amts = {1, 5, 10, 25};
        int[] slots = {10, 12, 14, 16};
        for (int i = 0; i < 4; i++) {
            if (s != slots[i]) continue;
            Sp sp = SPAWNERS.get(Integer.parseInt(m.data));
            long cost = sp.price() * amts[i];
            Data.PD pd = d.get(p.getUniqueId());
            if (pd.gems < cost) { say(p, "&cYou need &f" + cost + " &cgems."); return; }
            pd.gems -= cost;
            give(p, pl.spawnerItem(sp.type(), sp.name(), amts[i]));
            say(p, "&aBought " + amts[i] + "x " + sp.name() + " Spawner for &d" + cost + " gems&a.");
            return;
        }
    }

    // ================= PLAYER PICKER =================
    public void openPicker(Player p, String mode, int page) {
        Menu m = menu("pick", 54, "Pick a player - " + mode);
        m.data = mode;
        m.page = page;
        List<Player> online = new ArrayList<>();
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (o.equals(p)) continue;
            if (pl.vanished.contains(o.getUniqueId()) && !pl.staff(p)) continue;
            online.add(o);
        }
        int start = page * 45;
        for (int i = 0; i < 45 && start + i < online.size(); i++) {
            Player o = online.get(start + i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(o);
            sm.displayName(deco("&f" + o.getName()));
            head.setItemMeta(sm);
            m.inv.setItem(i, head);
            m.list.add(o.getUniqueId());
        }
        if (page > 0) m.inv.setItem(45, item(Material.ARROW, "&ePrevious page"));
        if (start + 45 < online.size()) m.inv.setItem(53, item(Material.ARROW, "&eNext page"));
        p.openInventory(m.inv);
    }

    private void pickClick(Player p, Menu m, int s) {
        if (s == 45 && m.inv.getItem(45) != null) { openPicker(p, m.data, m.page - 1); return; }
        if (s == 53 && m.inv.getItem(53) != null) { openPicker(p, m.data, m.page + 1); return; }
        if (s < 0 || s >= m.list.size()) return;
        Player t = Bukkit.getPlayer(m.list.get(s));
        if (t == null) { say(p, "&cThat player left."); openPicker(p, m.data, m.page); return; }
        switch (m.data) {
            case "tpa", "tpahere", "invsee", "ecsee" -> { String cmd = m.data + " " + t.getName(); p.closeInventory(); later(() -> p.performCommand(cmd)); }
            case "pay" -> openPayAmount(p, t);
            case "ban" -> { if (pl.staff(p)) openBanConfirm(p, t); }
            case "rank" -> { if (pl.admin(p)) openRankMenu(p, t); }
            default -> { }
        }
    }

    private void openPayAmount(Player p, Player t) {
        Menu m = menu("payamt", 27, "Pay " + t.getName());
        m.data = t.getUniqueId().toString();
        long[] a = {100, 1000, 10000, 100000, 1000000};
        for (int i = 0; i < 5; i++) m.inv.setItem(10 + i, item(Material.GOLD_INGOT, "&aPay $" + fmt(a[i])));
        p.openInventory(m.inv);
    }

    private void payClick(Player p, Menu m, int s) {
        long[] a = {100, 1000, 10000, 100000, 1000000};
        int i = s - 10;
        if (i < 0 || i > 4) return;
        Player t = Bukkit.getPlayer(UUID.fromString(m.data));
        if (t == null) { say(p, "&cThat player left."); p.closeInventory(); return; }
        Data.PD pd = d.get(p.getUniqueId());
        if (pd.money < a[i]) { say(p, "&cNot enough money."); return; }
        pd.money -= a[i];
        d.get(t.getUniqueId()).money += a[i];
        say(p, "&aPaid " + t.getName() + " &f$" + fmt(a[i]));
        say(t, "&a" + p.getName() + " paid you &f$" + fmt(a[i]));
    }

    private void openBanConfirm(Player p, Player t) {
        Menu m = menu("banconfirm", 27, "Ban " + t.getName() + "?");
        m.data = t.getName();
        m.inv.setItem(11, item(Material.RED_CONCRETE, "&c&lBAN " + t.getName(), "&7Reason: Banned by staff"));
        m.inv.setItem(15, item(Material.LIME_CONCRETE, "&aCancel"));
        p.openInventory(m.inv);
    }

    private void openRankMenu(Player p, Player t) {
        Menu m = menu("rankset", 27, "Set rank: " + t.getName());
        m.data = t.getUniqueId().toString();
        int i = 10;
        for (RankList.R r : RankList.all()) m.inv.setItem(i++, item(Material.NAME_TAG, r.title(), "&7Click to set"));
        p.openInventory(m.inv);
    }

    // ================= SETTINGS =================
    public void openSettings(Player p) {
        Menu m = menu("settings", 27, "Settings");
        Data.PD pd = d.get(p.getUniqueId());
        m.inv.setItem(10, item(Material.ENDER_PEARL, "&bRandomize Coords (RTP)", "&7Teleport to random coordinates"));
        m.inv.setItem(11, item(Material.ZOMBIE_HEAD, "&cNatural Mob Spawns: " + (d.mobs ? "&aON" : "&cOFF"), "&7Staff only"));
        m.inv.setItem(12, item(Material.GOLDEN_CARROT, "&eNight Vision: " + (p.hasPotionEffect(PotionEffectType.NIGHT_VISION) ? "&aON" : "&cOFF")));
        m.inv.setItem(13, item(Material.OAK_SIGN, "&fScoreboard: " + (pd.scoreboard ? "&aON" : "&cOFF")));
        m.inv.setItem(14, item(Material.ENDER_EYE, "&dAuto-accept TPA: " + (pd.tpaAuto ? "&aON" : "&cOFF")));
        m.inv.setItem(15, item(Material.CLOCK, "&6Set Day", "&7Staff only"));
        m.inv.setItem(16, item(Material.WATER_BUCKET, "&9Clear Weather", "&7Staff only"));
        p.openInventory(m.inv);
    }

    private void settingsClick(Player p, int s) {
        Data.PD pd = d.get(p.getUniqueId());
        switch (s) {
            case 10 -> { p.closeInventory(); pl.rtp(p, 10); return; }
            case 11 -> { if (!pl.staff(p)) { say(p, "&cStaff only."); return; } d.mobs = !d.mobs; }
            case 12 -> pl.toggleNv(p);
            case 13 -> { pd.scoreboard = !pd.scoreboard; pl.board(p); }
            case 14 -> pd.tpaAuto = !pd.tpaAuto;
            case 15 -> { if (!pl.staff(p)) { say(p, "&cStaff only."); return; } p.getWorld().setTime(1000); }
            case 16 -> { if (!pl.staff(p)) { say(p, "&cStaff only."); return; } p.getWorld().setStorm(false); }
            default -> { return; }
        }
        openSettings(p);
    }

    // ================= CHEST + CRATE LOOT EDITOR =================
    public void openChest(Player p) {
        Menu m = menu("chest", 54, "Personal Chest");
        m.inv.setContents(d.get(p.getUniqueId()).chest.clone());
        p.openInventory(m.inv);
    }

    public void openCrateLoot(Player p) {
        Menu m = menu("crateloot", 54, "Crate Loot - put items in, close to save");
        int i = 0;
        for (ItemStack it : d.crateLoot) if (i < 54) m.inv.setItem(i++, it.clone());
        p.openInventory(m.inv);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m) || !(e.getPlayer() instanceof Player p)) return;
        switch (m.type) {
            case "chest" -> d.get(p.getUniqueId()).chest = e.getInventory().getContents().clone();
            case "crateloot" -> {
                if (!pl.staff(p)) return;
                d.crateLoot.clear();
                for (ItemStack it : e.getInventory().getContents()) if (it != null && !it.getType().isAir()) d.crateLoot.add(it.clone());
                say(p, "&aCrate loot saved (" + d.crateLoot.size() + " items). Empty = default rewards.");
            }
            case "sell" -> {
                double total = 0;
                for (int i = 0; i < 45; i++) {
                    ItemStack it = e.getInventory().getItem(i);
                    if (it == null || it.getType().isAir()) continue;
                    if (SHOP.containsKey(it.getType()) && !it.hasItemMeta()) total += it.getAmount() * sell(it.getType(), p);
                    else give(p, it);
                }
                if (total > 0) { d.get(p.getUniqueId()).money += total; say(p, "&aSold for &f$" + fmt(total)); }
            }
            default -> { }
        }
    }

    // ================= CLICK ROUTER =================
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String t = m.type;
        if (t.equals("chest")) return;
        if (t.equals("crateloot")) { if (!pl.staff(p)) e.setCancelled(true); return; }
        boolean top = e.getClickedInventory() == e.getInventory();
        if (t.equals("sell")) {
            if (top && e.getRawSlot() >= 45) { e.setCancelled(true); if (e.getRawSlot() == 49) sellAllButton(p); }
            return;
        }
        e.setCancelled(true);
        if (t.equals("ordercreate") && !top) {
            ItemStack it = e.getCurrentItem();
            if (it != null && !it.getType().isAir()) { drafts.computeIfAbsent(p.getUniqueId(), k -> new Draft()).mat = it.getType(); render(m, p); }
            return;
        }
        if (!top) return;
        int s = e.getRawSlot();
        switch (t) {
            case "hub" -> hubClick(p, s);
            case "shop" -> shopClick(p, s, e.getClick());
            case "ah" -> ahClick(p, m, s);
            case "ahsell", "ordercreate" -> draftClick(p, m, s);
            case "orders" -> orderClick(p, m, s);
            case "home" -> homeClick(p, m, s, e.getClick());
            case "spawners" -> { int i = spawnerIndex(s); if (i >= 0) openSpawnBuy(p, i); }
            case "spawnbuy" -> spawnBuyClick(p, m, s);
            case "pick" -> pickClick(p, m, s);
            case "payamt" -> payClick(p, m, s);
            case "banconfirm" -> {
                if (s == 11 && pl.staff(p)) { p.closeInventory(); Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "minecraft:ban " + m.data + " Banned by staff"); say(p, "&aBanned " + m.data); }
                else if (s == 15) p.closeInventory();
            }
            case "rankset" -> {
                int i = s - 10;
                List<RankList.R> all = RankList.all();
                if (i >= 0 && i < all.size() && pl.admin(p)) {
                    UUID id = UUID.fromString(m.data);
                    d.get(id).rank = all.get(i).key();
                    Player t2 = Bukkit.getPlayer(id);
                    if (t2 != null) pl.applyRank(t2);
                    say(p, "&aRank set to " + all.get(i).key());
                    p.closeInventory();
                }
            }
            case "settings" -> settingsClick(p, s);
            default -> { }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m)) return;
        if (m.type.equals("chest") || m.type.equals("crateloot")) return;
        if (m.type.equals("sell")) { for (int sl : e.getRawSlots()) if (sl >= 45 && sl < 54) { e.setCancelled(true); return; } return; }
        e.setCancelled(true);
    }
}
