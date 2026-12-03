package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

public final class AdminMenu extends Menu {

    public AdminMenu(DungeonsPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() { return Messages.color("&8Dungeons &7- Administración"); }

    @Override
    protected int size() { return 27; }

    @Override
    protected void build(Inventory inv) {
        inv.setItem(11, MenuItems.item(Material.COMPARATOR, "&bAjustes generales",
                "&7Cooldowns, ventanas, anuncios", "&7y valores por defecto de las zonas.", "", "&eClic para abrir"));
        inv.setItem(13, MenuItems.item(Material.BOOK, "&bDungeons",
                "&7Bosses y zonas de mobs", "&7de cada Dungeon.", "", "&eClic para abrir"));
        inv.setItem(15, MenuItems.item(Material.BLAZE_ROD, "&6Varita de zonas",
                "&7Para marcar las zonas donde", "&7aparecen los mobs pequeños.", "", "&eClic para recibirla"));
        inv.setItem(22, MenuItems.item(Material.BARRIER, "&cCerrar"));
        inv.setItem(26, MenuItems.item(Material.REDSTONE, "&cRecargar",
                "&7Recarga config, dungeons y zonas", "&7desde los archivos."));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        switch (slot) {
            case 11 -> new SettingsMenu(plugin).open(player);
            case 13 -> new DungeonListMenu(plugin).open(player);
            case 15 -> plugin.wands().give(player);
            case 22 -> player.closeInventory();
            case 26 -> {
                plugin.reloadAll();
                plugin.messages().send(player, "&aRecargado.");
            }
            default -> { }
        }
    }
}
