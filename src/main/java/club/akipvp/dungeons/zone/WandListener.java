package club.akipvp.dungeons.zone;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class WandListener implements Listener {

    private final DungeonsPlugin plugin;

    public WandListener(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_BLOCK && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        if (!plugin.wands().isWand(player.getInventory().getItemInMainHand())) return;

        event.setCancelled(true);
        if (!player.hasPermission("dungeons.admin")) return;

        Block block = event.getClickedBlock();
        if (block == null) return;

        Selection selection = plugin.wands().selection(player.getUniqueId());
        Selection.Pos pos = new Selection.Pos(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        boolean first = action == Action.LEFT_CLICK_BLOCK;
        if (first) selection.setPos1(pos); else selection.setPos2(pos);

        plugin.messages().send(player, "&aPosición &f" + (first ? 1 : 2) + " &afijada: &7"
                + pos.x() + ", " + pos.y() + ", " + pos.z());

        if (selection.complete()) {
            plugin.messages().send(player, "&7Selección: &f"
                    + (selection.maxX() - selection.minX() + 1) + "x"
                    + (selection.maxY() - selection.minY() + 1) + "x"
                    + (selection.maxZ() - selection.minZ() + 1)
                    + " &7(" + selection.volume() + " bloques). Abre &f/dungeons admin &7→ Zonas para crear la zona.");
            ZoneVisualizer.show(plugin, player, selection);
        } else if (selection.pos1() != null && selection.pos2() != null) {
            plugin.messages().send(player, "&cLas dos posiciones deben estar en el mismo mundo.");
        }
    }

    /** Con la varita en la mano no se rompen bloques (creativo). */
    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (plugin.wands().isWand(event.getPlayer().getInventory().getItemInMainHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.wands().clear(event.getPlayer().getUniqueId());
    }
}
