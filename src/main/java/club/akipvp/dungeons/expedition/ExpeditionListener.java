package club.akipvp.dungeons.expedition;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.expedition.ExpeditionManager.EndReason;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** Reglas de reset: muerte, salida del mundo y reconexion fuera de Dungeons. */
public final class ExpeditionListener implements Listener {

    private final DungeonsPlugin plugin;

    public ExpeditionListener(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean isDungeonWorld(String worldName) {
        return plugin.registry().isDungeonWorld(worldName);
    }

    /** Conecta dentro de Dungeons -> conserva. Conecta fuera -> pierde la expedicion. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.vault().restoreIfNeeded(player); // por si la expedicion termino con el jugador desconectado
        plugin.items().purgeInvalid(player);
        if (!plugin.expeditions().has(player.getUniqueId())) return;
        if (isDungeonWorld(player.getWorld().getName())) return;

        plugin.expeditions().endAndNotify(player, EndReason.OFFLINE_OUTSIDE);
    }

    /** Cubre teleports, portales y respawn entre mundos. */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        boolean fromDungeon = isDungeonWorld(event.getFrom().getName());
        boolean toDungeon = isDungeonWorld(player.getWorld().getName());

        if (!fromDungeon && toDungeon) {
            plugin.messages().send(player, "&fHas entrado en el mundo de Dungeons.");
            if (!plugin.expeditions().has(player.getUniqueId())) {
                plugin.messages().send(player, "&7Usa &f/dungeons start &7para comenzar una expedición.");
            }
            return;
        }

        if (fromDungeon && !toDungeon) {
            plugin.expeditions().endAndNotify(player, EndReason.LEFT_DUNGEON);
            plugin.messages().send(player, "&cHas salido del mundo de Dungeons.");
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!isDungeonWorld(player.getWorld().getName())) return;

        // Inventarios separados: lo de la dungeon se pierde y el original vuelve al reaparecer.
        if (plugin.vault().has(player.getUniqueId())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            event.setKeepInventory(false);
            event.setKeepLevel(false);
        }
        plugin.expeditions().endAndNotify(player, EndReason.DEATH);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.vault().restoreIfNeeded(player), 2L);
    }
}
