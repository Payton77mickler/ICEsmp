package com.icesmp;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Bamboo;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * Builds an east-asian style spawn plaza: stone courtyard, bamboo gardens, lantern posts,
 * two 3-tier pagoda halls and a gate hall with a purple door. Extends NORTH (-Z) from the
 * block the staff member stands on. Built in small stages so the server doesn't lag.
 */
public class SpawnBuilder {
    private final World w;
    private final int ox, oy, oz;
    private final Random rnd = new Random();
    private final Deque<Runnable> stages = new ArrayDeque<>();

    public SpawnBuilder(Location base) {
        w = base.getWorld();
        ox = base.getBlockX();
        oy = base.getBlockY() - 1; // floor level
        oz = base.getBlockZ();
    }

    public Location spawnPoint() { return new Location(w, ox + 0.5, oy + 1, oz + 0.5, 180f, 0f); }

    public void start(JavaPlugin pl, Runnable done) {
        for (int z0 = -50; z0 <= 4; z0 += 5) {
            final int a = z0, b = Math.min(z0 + 4, 4);
            stages.add(() -> fill(-24, 1, a, 24, 26, b, Material.AIR));
        }
        stages.add(this::base);
        stages.add(this::gardens);
        stages.add(this::posts);
        stages.add(() -> { hall(10, 20, -38, -12); fill(10, 1, -26, 10, 3, -24, Material.AIR); });
        stages.add(() -> { hall(-20, -10, -38, -12); fill(-10, 1, -26, -10, 3, -24, Material.AIR); });
        stages.add(this::gate);
        new BukkitRunnable() {
            @Override public void run() {
                Runnable r = stages.poll();
                if (r == null) { cancel(); done.run(); return; }
                r.run();
            }
        }.runTaskTimer(pl, 1L, 1L);
    }

    // ---------- helpers ----------
    private Block at(int x, int y, int z) { return w.getBlockAt(ox + x, oy + y, oz + z); }
    private void set(int x, int y, int z, Material m) { at(x, y, z).setType(m, false); }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    set(x, y, z, m);
    }

    private void stair(int x, int y, int z, Material m, BlockFace face) {
        Block b = at(x, y, z);
        b.setType(m, false);
        if (b.getBlockData() instanceof Stairs s) { s.setFacing(face); b.setBlockData(s, false); }
    }

    /** Stair ring whose high side faces inward (so the roof slopes down and outward). */
    private void ring(int minX, int maxX, int minZ, int maxZ, int y) {
        Material st = Material.DARK_OAK_STAIRS;
        for (int x = minX; x <= maxX; x++) { stair(x, y, minZ, st, BlockFace.SOUTH); stair(x, y, maxZ, st, BlockFace.NORTH); }
        for (int z = minZ; z <= maxZ; z++) { stair(minX, y, z, st, BlockFace.EAST); stair(maxX, y, z, st, BlockFace.WEST); }
        set(minX, y, minZ, Material.DARK_OAK_PLANKS); set(maxX, y, minZ, Material.DARK_OAK_PLANKS);
        set(minX, y, maxZ, Material.DARK_OAK_PLANKS); set(maxX, y, maxZ, Material.DARK_OAK_PLANKS);
    }

    private boolean pillar(int v, int min, int max) { return (v - min) % 4 == 0 || v == max; }

    /** One pagoda tier: hollow dark-oak box, red stem pillars, red band, lit windows, stair roof rim. */
    private void tier(int minX, int maxX, int minZ, int maxZ, int y0, int h) {
        fill(minX, y0, minZ, maxX, y0 + h - 1, maxZ, Material.DARK_OAK_PLANKS);
        fill(minX + 1, y0, minZ + 1, maxX - 1, y0 + h - 2, maxZ - 1, Material.AIR);
        fill(minX, y0 + h - 1, minZ, maxX, y0 + h - 1, maxZ, Material.CRIMSON_PLANKS);
        if (h >= 4) {
            for (int x = minX; x <= maxX; x++) if (!pillar(x, minX, maxX)) {
                fill(x, y0 + 1, minZ, x, y0 + 2, minZ, Material.ORANGE_STAINED_GLASS);
                fill(x, y0 + 1, maxZ, x, y0 + 2, maxZ, Material.ORANGE_STAINED_GLASS);
            }
            for (int z = minZ; z <= maxZ; z++) if (!pillar(z, minZ, maxZ)) {
                fill(minX, y0 + 1, z, minX, y0 + 2, z, Material.ORANGE_STAINED_GLASS);
                fill(maxX, y0 + 1, z, maxX, y0 + 2, z, Material.ORANGE_STAINED_GLASS);
            }
        }
        for (int x = minX; x <= maxX; x++) if (pillar(x, minX, maxX)) {
            fill(x, y0, minZ, x, y0 + h - 1, minZ, Material.CRIMSON_STEM);
            fill(x, y0, maxZ, x, y0 + h - 1, maxZ, Material.CRIMSON_STEM);
        }
        for (int z = minZ; z <= maxZ; z++) if (pillar(z, minZ, maxZ)) {
            fill(minX, y0, z, minX, y0 + h - 1, z, Material.CRIMSON_STEM);
            fill(maxX, y0, z, maxX, y0 + h - 1, z, Material.CRIMSON_STEM);
        }
        ring(minX - 1, maxX + 1, minZ - 1, maxZ + 1, y0 + h);
        fill(minX, y0 + h, minZ, maxX, y0 + h, maxZ, Material.DARK_OAK_PLANKS);
    }

    // ---------- stages ----------
    private void base() {
        fill(-24, -3, -50, 24, -1, 4, Material.STONE);
        for (int x = -24; x <= 24; x++) for (int z = -50; z <= 4; z++) {
            int r = rnd.nextInt(100);
            set(x, 0, z, r < 55 ? Material.STONE : r < 85 ? Material.ANDESITE : Material.POLISHED_ANDESITE);
        }
    }

    private void gardens() {
        Material[] flowers = {Material.DANDELION, Material.POPPY, Material.ALLIUM, Material.AZURE_BLUET,
            Material.CORNFLOWER, Material.OXEYE_DAISY, Material.RED_TULIP};
        for (int s = -1; s <= 1; s += 2) {
            for (int a = 4; a <= 9; a++) for (int z = -41; z <= -9; z++) {
                int x = s * a;
                boolean edge = a == 4 || a == 9 || z == -41 || z == -9;
                if (edge) { set(x, 1, z, Material.STONE_BRICK_SLAB); continue; }
                set(x, 0, z, Material.GRASS_BLOCK);
                int r = rnd.nextInt(100);
                if (r < 12) {
                    int h = 5 + rnd.nextInt(8);
                    for (int y = 1; y <= h; y++) {
                        set(x, y, z, Material.BAMBOO);
                        if (y >= h - 1) {
                            Block b = at(x, y, z);
                            if (b.getBlockData() instanceof Bamboo bd) {
                                bd.setLeaves(y == h ? Bamboo.Leaves.LARGE : Bamboo.Leaves.SMALL);
                                b.setBlockData(bd, false);
                            }
                        }
                    }
                } else if (r < 55) set(x, 1, z, Material.SHORT_GRASS);
                else if (r < 68) set(x, 1, z, flowers[rnd.nextInt(flowers.length)]);
            }
        }
    }

    private void posts() {
        for (int z = -8; z >= -40; z -= 8) for (int x = -3; x <= 3; x += 6) {
            fill(x, 1, z, x, 3, z, Material.DARK_OAK_FENCE);
            set(x, 4, z, Material.LANTERN);
        }
    }

    private void hall(int minX, int maxX, int minZ, int maxZ) {
        tier(minX, maxX, minZ, maxZ, 1, 5);
        tier(minX + 2, maxX - 2, minZ + 2, maxZ - 2, 7, 4);
        tier(minX + 4, maxX - 4, minZ + 4, maxZ - 4, 12, 3);
        int cx = (minX + maxX) / 2, cz = (minZ + maxZ) / 2;
        fill(cx, 16, cz, cx, 17, cz, Material.DARK_OAK_FENCE);
        set(cx, 18, cz, Material.LANTERN);
    }

    private void gate() {
        tier(-10, 10, -48, -42, 1, 6);
        tier(-8, 8, -46, -44, 8, 4);
        tier(-3, 3, -46, -44, 13, 4);
        // grey stone facade
        fill(-10, 1, -42, 10, 5, -42, Material.STONE_BRICKS);
        fill(-5, 1, -42, -4, 5, -42, Material.POLISHED_ANDESITE);
        fill(4, 1, -42, 5, 5, -42, Material.POLISHED_ANDESITE);
        // purple door
        fill(-3, 1, -42, 3, 5, -42, Material.AIR);
        fill(-3, 1, -43, 3, 5, -43, Material.PURPLE_STAINED_GLASS);
        // red hangings
        fill(-7, 2, -41, -7, 5, -41, Material.RED_WOOL);
        fill(7, 2, -41, 7, 5, -41, Material.RED_WOOL);
        // flag on top
        fill(0, 18, -45, 0, 22, -45, Material.DARK_OAK_FENCE);
        fill(1, 21, -45, 3, 22, -45, Material.RED_WOOL);
        // gate lanterns
        fill(-4, 1, -40, -4, 3, -40, Material.DARK_OAK_FENCE); set(-4, 4, -40, Material.LANTERN);
        fill(4, 1, -40, 4, 3, -40, Material.DARK_OAK_FENCE); set(4, 4, -40, Material.LANTERN);
    }
}
