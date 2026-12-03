package club.akipvp.dungeons.item;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Los objetos de mision no se sueltan, no se guardan en contenedores y no los coge otro jugador. */
public final class ItemListener implements Listener {

    private final DungeonsPlugin plugin;

    public ItemListener(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean quest(ItemStack stack) {
        return plugin.items().isQuestItem(stack);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (quest(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            plugin.messages().send(event.getPlayer(), "&cNo puedes soltar objetos de misión.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack stack = event.getItem().getItemStack();
        if (quest(stack) && !plugin.items().isValidFor(stack, player)) {
            event.setCancelled(true);
        }
    }

    /** Al morir no dejan drops (la expedicion termina y el objeto se pierde). */
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(this::quest);
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        if (top.getType() == InventoryType.CRAFTING) return; // solo su propio inventario

        boolean clickedTop = event.getClickedInventory() == top;

        boolean movesQuestItemIn = false;
        if (clickedTop && quest(event.getCursor())) {
            movesQuestItemIn = true;                       // lo coloca con el cursor
        } else if (!clickedTop && event.isShiftClick() && quest(event.getCurrentItem())) {
            movesQuestItemIn = true;                       // shift-click hacia el contenedor
        } else if (clickedTop && event.getClick() == ClickType.NUMBER_KEY
                && quest(player.getInventory().getItem(event.getHotbarButton()))) {
            movesQuestItemIn = true;                       // tecla numerica
        } else if (clickedTop && event.getClick() == ClickType.SWAP_OFFHAND
                && quest(player.getInventory().getItemInOffHand())) {
            movesQuestItemIn = true;                       // intercambio con la mano secundaria
        }

        if (movesQuestItemIn) {
            event.setCancelled(true);
            plugin.messages().send(player, "&cLos objetos de misión no se pueden guardar en contenedores.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (top.getType() == InventoryType.CRAFTING) return;
        if (!quest(event.getOldCursor())) return;

        boolean touchesTop = event.getRawSlots().stream().anyMatch(slot -> slot < top.getSize());
        if (touchesTop) event.setCancelled(true);
    }
}
