package club.akipvp.dungeons.boss;

import club.akipvp.dungeons.DungeonsPlugin;
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.bukkit.events.MythicMobDeathEvent;
import io.lumine.mythic.bukkit.events.MythicMobSpawnEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** Puente con MythicMobs. Solo se carga si MythicMobs esta instalado. */
public final class MythicListener implements Listener {

    private final DungeonsPlugin plugin;

    public MythicListener(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    /** Dano real: dano final (tras armadura/defensa) mayor que 0 y evento no cancelado. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Player player = damager(event.getDamager());
        if (player == null || !(event.getEntity() instanceof LivingEntity)) return;

        double damage = event.getFinalDamage();
        if (damage <= 0) return;

        var active = MythicBukkit.inst().getMobManager().getActiveMob(event.getEntity().getUniqueId());
        if (active.isEmpty()) return;

        plugin.bosses().registerDamage(player, active.get().getMobType(), damage);
    }

    @EventHandler
    public void onMythicDeath(MythicMobDeathEvent event) {
        plugin.bosses().handleDeath(event.getMob().getMobType());
    }

    /** Cancela el spawn de un boss en cooldown o sin ventana de acceso (segun config). */
    @EventHandler(ignoreCancelled = true)
    public void onMythicSpawn(MythicMobSpawnEvent event) {
        if (plugin.bosses().isSpawnBlocked(event.getMobType().getInternalName())) {
            event.setCancelled(true);
        }
    }

    private Player damager(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
