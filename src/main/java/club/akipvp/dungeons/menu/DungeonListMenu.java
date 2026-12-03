package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonEditor;
import club.akipvp.dungeons.zone.ZoneManager;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class DungeonListMenu extends Menu {

    public DungeonListMenu(DungeonsPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() { return Messages.color("&8Dungeons &7- Lista"); }

    @Override
    protected int size() { return 36; }

    private List<DungeonDefinition> dungeons() {
        return new ArrayList<>(plugin.registry().all());
    }

    @Override
    protected void build(Inventory inv) {
        List<DungeonDefinition> list = dungeons();
        for (int i = 0; i < list.size() && i < 27; i++) {
            DungeonDefinition d = list.get(i);
            inv.setItem(i, MenuItems.item(Material.MAP, "&b" + d.number() + ". " + d.displayName(),
                    "&7ID: &f" + d.id(),
                    "&7Mundo: &f" + d.world(),
                    "&7Puzzles: &f" + d.puzzles().size() + " &7Bosses: &f" + d.bosses().size(),
                    "&7Zonas de mobs: &f" + plugin.zones().zonesOf(d.id()).size(),
                    "", "&eClic para abrir"));
        }
        inv.setItem(33, MenuItems.item(Material.EMERALD, "&aCrear dungeon",
                "&7Crea una dungeon nueva con su nombre.", "&7Tu posición actual será la entrada.", "",
                "&eClic para crear"));
        inv.setItem(31, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        if (slot == 33) {
            createDungeon(player);
            return;
        }
        if (slot == 31) {
            new AdminMenu(plugin).open(player);
            return;
        }
        List<DungeonDefinition> list = dungeons();
        if (slot >= 0 && slot < list.size() && slot < 27) {
            new DungeonMenu(plugin, list.get(slot).id()).open(player);
        }
    }

    private void createDungeon(Player player) {
        if (player.getWorld().equals(Bukkit.getWorlds().get(0))) {
            plugin.messages().send(player, "&cNo crees dungeons en el mundo principal. Ve al mundo de la dungeon y vuelve a intentarlo.");
            return;
        }
        String world = player.getWorld().getName();
        plugin.prompts().ask(player, "&eEscribe el &fID &ede la nueva dungeon (letras, números, _ y -).\n"
                + "&7Mundo: &f" + world + " &7· Tu posición actual será la entrada.", rawId -> {
            String id = ZoneManager.sanitize(rawId);
            if (plugin.registry().get(id).isPresent()) {
                plugin.messages().send(player, "&cYa existe una dungeon con el ID &f" + id + "&c.");
                new DungeonListMenu(plugin).open(player);
                return;
            }
            plugin.prompts().ask(player, "&eEscribe el &fnombre visible &ede la dungeon (admite colores con &, ej: &b&lAetheria&e).", name -> {
                DungeonEditor.CreateResult result = plugin.editor().create(id, name, player.getLocation());
                switch (result) {
                    case CREATED -> {
                        plugin.messages().send(player, "&aDungeon &f" + id + " &acreada. Añade bosses, zonas y salas desde aquí.");
                        new DungeonMenu(plugin, id).open(player);
                        return;
                    }
                    case EXISTS -> plugin.messages().send(player, "&cYa existe una dungeon con ese ID.");
                    case ERROR -> plugin.messages().send(player, "&cNo se pudo crear la dungeon. Mira la consola.");
                }
                new DungeonListMenu(plugin).open(player);
            });
        });
    }
}
