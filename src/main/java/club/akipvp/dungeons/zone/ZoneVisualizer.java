package club.akipvp.dungeons.zone;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;

/** Dibuja con particulas las aristas de un cuboide durante unos segundos. */
public final class ZoneVisualizer {

    private ZoneVisualizer() {}

    public static void show(DungeonsPlugin plugin, Player player, String worldName,
                            int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        World world = Bukkit.getWorld(worldName);
        if (world == null || !player.getWorld().equals(world)) return;

        double x1 = minX, y1 = minY, z1 = minZ;
        double x2 = maxX + 1.0, y2 = maxY + 1.0, z2 = maxZ + 1.0;
        double step = Math.max(1.0, Math.max(x2 - x1, Math.max(y2 - y1, z2 - z1)) / 40.0);

        List<double[]> points = new ArrayList<>();
        for (double x = x1; x <= x2; x += step) {
            for (double y : new double[]{y1, y2}) {
                for (double z : new double[]{z1, z2}) points.add(new double[]{x, y, z});
            }
        }
        for (double y = y1; y <= y2; y += step) {
            for (double x : new double[]{x1, x2}) {
                for (double z : new double[]{z1, z2}) points.add(new double[]{x, y, z});
            }
        }
        for (double z = z1; z <= z2; z += step) {
            for (double x : new double[]{x1, x2}) {
                for (double y : new double[]{y1, y2}) points.add(new double[]{x, y, z});
            }
        }

        new BukkitRunnable() {
            int runs = 0;

            @Override
            public void run() {
                if (!player.isOnline() || runs++ >= 20) {
                    cancel();
                    return;
                }
                for (double[] p : points) {
                    player.spawnParticle(Particle.END_ROD, p[0], p[1], p[2], 1, 0, 0, 0, 0);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    public static void show(DungeonsPlugin plugin, Player player, SpawnZone z) {
        show(plugin, player, z.world(), z.minX(), z.minY(), z.minZ(), z.maxX(), z.maxY(), z.maxZ());
    }

    public static void show(DungeonsPlugin plugin, Player player, Selection s) {
        show(plugin, player, s.world(), s.minX(), s.minY(), s.minZ(), s.maxX(), s.maxY(), s.maxZ());
    }
}
