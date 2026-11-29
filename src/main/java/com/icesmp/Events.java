package com.icesmp;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static com.icesmp.ICEsmp.LS;

public class Events implements Listener {
    private final ICEsmp pl;
    private final Map<UUID, Long> acCool = new HashMap<>();

    public Events(ICEsmp pl) { this.pl = pl; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        pl.data.get(p.getUniqueId());
        pl.lastMove.put(p.getUniqueId(), System.currentTimeMillis());
        pl.applyRank(p);
        if (!p.hasPlayedBefore() && pl.data.spawn != null) p.teleportAsync(pl.data.spawn);
        if (!pl.staff(p)) for (UUID v : pl.vanished) { Player vp = Bukkit.getPlayer(v); if (vp != null) p.hidePlayer(pl, vp); }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (pl.data.spawn != null && !e.isBedSpawn() && !e.isAnchorSpawn()) e.setRespawnLocation(pl.data.spawn);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (pl.vanished.remove(id)) e.quitMessage(null);
        pl.boards.remove(id);
        pl.afk.remove(id);
        pl.lastMove.remove(id);
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        ICEsmp.Rank r = pl.rank(e.getPlayer().getUniqueId());
        e.renderer((src, dn, msg, viewer) -> LS.deserialize(r.prefix() + "&f" + src.getName() + " &8\u00bb &7").append(msg));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player v = e.getEntity();
        pl.data.get(v.getUniqueId()).deaths++;
        Player k = v.getKiller();
        if (k != null && !k.equals(v)) {
            Data.PD kd = pl.data.get(k.getUniqueId());
            kd.kills++;
            kd.money += 100;
            k.sendMessage(LS.deserialize("&a+$100 &7for killing " + v.getName()));
        }
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (!pl.data.mobs && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) e.setCancelled(true);
    }

    // ---------- drill (3x3) + crate protection ----------
    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (pl.isCrate(b)) { e.setCancelled(true); return; }
        Player p = e.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!pl.isDrill(tool)) return;
        RayTraceResult rt = p.rayTraceBlocks(6);
        BlockFace face = rt != null && rt.getHitBlockFace() != null ? rt.getHitBlockFace() : BlockFace.UP;
        for (int a = -1; a <= 1; a++) {
            for (int c = -1; c <= 1; c++) {
                if (a == 0 && c == 0) continue;
                Block t = switch (face) {
                    case UP, DOWN -> b.getRelative(a, 0, c);
                    case NORTH, SOUTH -> b.getRelative(a, c, 0);
                    default -> b.getRelative(0, c, a);
                };
                Material m = t.getType();
                if (m.isAir() || t.isLiquid() || m.getHardness() < 0 || pl.isCrate(t)) continue;
                t.breakNaturally(tool);
            }
        }
    }

    // ---------- crates ----------
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        if (!pl.isCrate(b)) {
            if (b.getType() == Material.ENDER_CHEST) {
                Player ep = e.getPlayer();
                if (ep.isSneaking() && !ep.getInventory().getItemInMainHand().getType().isAir()) return;
                e.setCancelled(true);
                if (e.getHand() != EquipmentSlot.HAND) return;
                if (pl.combat != null && pl.combat.inCombat(ep)) { ep.sendMessage(LS.deserialize("&cYou can't open that while in combat.")); return; }
                pl.gui.openEnder(ep, ep.getUniqueId());
            }
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        ItemStack h = p.getInventory().getItemInMainHand();
        if (!pl.isKey(h)) { p.sendMessage(LS.deserialize("&cYou need a crate key! &7(/crate buy = 25 gems)")); return; }
        h.setAmount(h.getAmount() - 1);
        reward(p);
    }

    private void reward(Player p) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Data.PD pd = pl.data.get(p.getUniqueId());
        if (!pl.data.crateLoot.isEmpty()) {
            ItemStack won = pl.data.crateLoot.get(rnd.nextInt(pl.data.crateLoot.size())).clone();
            ICEsmp.give(p, won);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            p.sendMessage(LS.deserialize("&6&lCRATE &7\u00bb You won &f" + won.getAmount() + "x " + won.getType().name().toLowerCase().replace('_', ' ')));
            return;
        }
        int r = rnd.nextInt(100);
        String msg;
        if (r < 35) { int m = 5000 + rnd.nextInt(10001); pd.money += m; msg = "$" + ICEsmp.fmt(m); }
        else if (r < 60) { int g = 10 + rnd.nextInt(21); pd.gems += g; msg = g + " gems"; }
        else if (r < 75) { ICEsmp.give(p, new ItemStack(Material.DIAMOND, 8)); msg = "8 diamonds"; }
        else if (r < 85) { ICEsmp.give(p, pl.drill()); msg = "a Drill!"; }
        else if (r < 95) { ICEsmp.give(p, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 1)); msg = "an enchanted golden apple"; }
        else { ICEsmp.give(p, new ItemStack(Material.NETHERITE_INGOT, 4)); msg = "4 netherite ingots!"; }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        p.sendMessage(LS.deserialize("&6&lCRATE &7» You won &f" + msg));
    }

    // ---------- movement: afk + basic anticheat ----------
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!e.hasChangedPosition()) return;
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        Location f = e.getFrom(), t = e.getTo();
        if (f.getBlockX() != t.getBlockX() || f.getBlockZ() != t.getBlockZ()) {
            pl.lastMove.put(id, System.currentTimeMillis());
            if (pl.afk.remove(id)) p.sendMessage(LS.deserialize("&7You are no longer AFK."));
        }
        double dist = Math.hypot(t.getX() - f.getX(), t.getZ() - f.getZ());
        GameMode gm = p.getGameMode();
        if (dist > 1.3 && (gm == GameMode.SURVIVAL || gm == GameMode.ADVENTURE) && !p.isGliding() && !p.isRiptiding()
            && !p.isInsideVehicle() && !p.getAllowFlight() && !p.hasPotionEffect(PotionEffectType.SPEED)) {
            long now = System.currentTimeMillis();
            if (now - acCool.getOrDefault(id, 0L) > 10_000L) {
                acCool.put(id, now);
                for (Player s : Bukkit.getOnlinePlayers())
                    if (pl.staff(s)) s.sendMessage(LS.deserialize("&c[AC] &f" + p.getName() + " &7moved " + String.format("%.2f", dist) + " blocks/tick (possible speed)"));
            }
        }
    }
}
