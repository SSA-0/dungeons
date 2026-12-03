package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

/** Menu para jugadores: acceso rapido a todo sin escribir comandos. */
public final class PlayerMenu extends Menu {

    public PlayerMenu(DungeonsPlugin plugin) {
        super(plugin);
    }

    @Override
    protected boolean adminOnly() { return false; }

    @Override
    protected Component title() { return Messages.color("&8Dungeons"); }

    @Override
    protected int size() { return 27; }

    @Override
    protected void build(Inventory inv) {
        inv.setItem(10, MenuItems.item(Material.EMERALD, "&aComenzar expedición", "&7Ver las condiciones y empezar."));
        inv.setItem(11, MenuItems.item(Material.CLOCK, "&bMi expedición", "&7Dungeon actual e ID."));
        inv.setItem(12, MenuItems.item(Material.BOOK, "&bPuzzles", "&7Qué has completado."));
        inv.setItem(13, MenuItems.item(Material.TRIPWIRE_HOOK, "&bObjetos de misión", "&7Llaves y objetos que llevas."));
        inv.setItem(14, MenuItems.item(Material.WITHER_SKELETON_SKULL, "&bBosses", "&7Tu progreso con cada boss."));
        inv.setItem(15, MenuItems.item(Material.CHEST, "&6Reclamar recompensas", "&7Si tenías el inventario lleno."));
        inv.setItem(16, MenuItems.item(Material.PLAYER_HEAD, "&dMi grupo", "&7Ver tu grupo.", "&7Invita con &f/dparty invite <jugador>"));
        inv.setItem(22, MenuItems.item(Material.WRITTEN_BOOK, "&eGuía de la dungeon", "&7Cómo funciona todo."));
        inv.setItem(26, MenuItems.item(Material.BARRIER, "&cCerrar"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        String command = switch (slot) {
            case 10 -> "dungeons start";
            case 11 -> "dungeons info";
            case 12 -> "dungeons puzzles";
            case 13 -> "dungeons items";
            case 14 -> "dungeons bosses";
            case 15 -> "dungeons claim";
            case 16 -> "dungeons party";
            case 22 -> "dungeons guide";
            default -> null;
        };
        if (slot == 26) {
            player.closeInventory();
            return;
        }
        if (command != null) {
            player.closeInventory();
            player.performCommand(command);
        }
    }
}
