package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/** Base de los menus de administracion. */
public abstract class Menu implements InventoryHolder {

    protected final DungeonsPlugin plugin;
    private Inventory inventory;

    protected Menu(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    /** true: solo los administradores pueden usar el menu. */
    protected boolean adminOnly() { return true; }

    protected abstract Component title();

    protected abstract int size();

    /** Coloca los objetos del menu. Se vuelve a llamar en cada redibujado. */
    protected abstract void build(Inventory inventory);

    protected abstract void onClick(Player player, int slot, ClickType click);

    public void open(Player player) {
        inventory = Bukkit.createInventory(this, size(), title());
        draw();
        player.openInventory(inventory);
    }

    protected void redraw() {
        inventory.clear();
        draw();
    }

    private void draw() {
        build(inventory);
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, MenuItems.item(Material.GRAY_STAINED_GLASS_PANE, " "));
            }
        }
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
