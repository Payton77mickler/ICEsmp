package com.icesmp;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.*;

import static com.icesmp.ICEsmp.LS;

/** Combat tag: 15s after PvP you can't log out (you die), use teleport/menu commands, or get teleported. */
public class Combat implements Listener {
    private static final long TAG_MS = 15_000L;
    private static final Set<String> BLOCKED = Set.of(
        "tpa", "tpahere", "tpaccept", "tpdeny", "tpaauto", "home", "sethome", "rtp", "ec", "chest", "menu", "hub",
        "shop", "ah", "order", "orders", "sell", "spawners", "settings", "afk", "spawn", "warp", "back", "enderchest");

    private final ICEsmp pl;
    private final Map<UUID, Long> tagged = new HashMap<>();

    public Combat(ICEsmp pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 10L, 10L);
    }

    public boolean inCombat(Player p) {
        Long t = tagged.get(p.getUniqueId());
        return t != null && t > System.currentTimeMillis();
    }

    private void tag(Player p) {
        boolean was = inCombat(p);
        tagged.put(p.getUniqueId(), System.currentTimeMillis() + TAG_MS);
        if (!was) p.sendMessage(LS.deserialize("&c&lCOMBAT &7\u00bb You are in combat! Don't log out for 15s."));
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (UUID id : new ArrayList<>(tagged.keySet())) {
            Player p = Bukkit.getPlayer(id);
            long end = tagged.get(id);
            if (p == null) { tagged.remove(id); continue; }
            if (end <= now) {
                tagged.remove(id);
                p.sendActionBar(LS.deserialize("&aYou are no longer in combat."));
            } else {
                p.sendActionBar(LS.deserialize("&cCombat: &f" + ((end - now + 999) / 1000) + "s"));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Player attacker = null;
        if (e.getDamager() instanceof Player a) attacker = a;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player a) attacker = a;
        if (attacker == null || attacker.equals(victim)) return;
        tag(victim);
        tag(attacker);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) { tagged.remove(e.getEntity().getUniqueId()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (!inCombat(p)) { tagged.remove(p.getUniqueId()); return; }
        tagged.remove(p.getUniqueId());
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR || p.getHealth() <= 0) return;
        Bukkit.broadcast(LS.deserialize("&c&lCOMBAT &7\u00bb &f" + p.getName() + " &clogged out in combat and died!"));
        p.setHealth(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!inCombat(p)) return;
        String msg = e.getMessage().trim();
        if (msg.startsWith("/")) msg = msg.substring(1);
        String root = msg.split("\\s+")[0].toLowerCase();
        if (root.contains(":")) root = root.substring(root.indexOf(':') + 1);
        if (BLOCKED.contains(root)) {
            e.setCancelled(true);
            p.sendMessage(LS.deserialize("&cYou can't use that command while in combat."));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (!inCombat(e.getPlayer())) return;
        PlayerTeleportEvent.TeleportCause c = e.getCause();
        if (c == PlayerTeleportEvent.TeleportCause.PLUGIN || c == PlayerTeleportEvent.TeleportCause.COMMAND) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(LS.deserialize("&cYou can't teleport while in combat."));
        }
    }
}
