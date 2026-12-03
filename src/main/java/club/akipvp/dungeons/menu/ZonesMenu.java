package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.Selection;
import club.akipvp.dungeons.zone.SpawnZone;
import club.akipvp.dungeons.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ZonesMenu extends Menu {

    private final String dungeonId;

    public ZonesMenu(DungeonsPlugin plugin, String dungeonId) {
        super(plugin);
        this.dungeonId = dungeonId;
    }

    @Override
    protected Component title() {
        return Messages.color("&8Zonas &7- " + dungeonId);
    }

    @Override
    protected int size() { return 54; }

    private List<SpawnZone> zones() {
        return new ArrayList<>(plugin.zones().zonesOf(dungeonId));
    }

    @Override
    protected void build(Inventory inv) {
        List<SpawnZone> list = zones();
        for (int i = 0; i < list.size() && i < 45; i++) {
            SpawnZone z = list.get(i);
            inv.setItem(i, MenuItems.item(z.enabled() ? Material.ZOMBIE_SPAWN_EGG : Material.SKELETON_SPAWN_EGG,
                    "&6" + z.name(),
                    "&7Estado: " + (z.enabled() ? "&aactiva" : "&cdesactivada"),
                    "&7Tamaño: &f" + z.size(),
                    "&7Mobs: &f" + (z.mobs().isEmpty() ? "ninguno" : String.join(", ", z.mobs())),
                    "", "&eClic para editar"));
        }
        inv.setItem(45, MenuItems.item(Material.ARROW, "&7Volver"));
        inv.setItem(49, MenuItems.item(Material.EMERALD, "&aCrear zona",
                "&7Usa la selección de la varita.", "&7Te pediré el nombre y el mob por chat."));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        if (slot == 45) {
            new DungeonMenu(plugin, dungeonId).open(player);
            return;
        }
        if (slot == 49) {
            create(player);
            return;
        }
        List<SpawnZone> list = zones();
        if (slot >= 0 && slot < list.size() && slot < 45) {
            new ZoneMenu(plugin, dungeonId, list.get(slot).name()).open(player);
        }
    }

    private void create(Player player) {
        Selection selection = plugin.wands().selection(player.getUniqueId());
        if (!selection.complete()) {
            plugin.messages().send(player, "&cMarca primero dos esquinas con la varita (&f/dungeons wand&c).");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().get(dungeonId);
        if (dungeon.isEmpty()) return;

        plugin.prompts().ask(player, "&eEscribe el &fnombre &ede la zona (letras, números, _ y -):", name -> {
            if (plugin.zones().availableMobs().isEmpty()) {
                plugin.prompts().ask(player, "&eEscribe el &fID del mob de MythicMobs &eque aparecerá:",
                        mob -> finishCreate(player, dungeon.get(), selection, name, mob));
                return;
            }
            new MobPickerMenu(plugin, "Elige el mob de " + name,
                    mob -> finishCreate(player, dungeon.get(), selection, name, mob),
                    mob -> false, false,
                    p -> new ZonesMenu(plugin, dungeonId).open(p)).open(player);
        });
    }

    private void finishCreate(Player player, DungeonDefinition dungeon, Selection selection, String name, String mob) {
        ZoneManager.CreateResult result = plugin.zones().create(dungeon, name, selection, mob);
        switch (result) {
            case CREATED -> {
                plugin.messages().send(player, "&aZona creada. Ajusta la cantidad y el tiempo de reaparición aquí.");
                new ZoneMenu(plugin, dungeonId, ZoneManager.sanitize(name)).open(player);
                return;
            }
            case EXISTS -> plugin.messages().send(player, "&cYa existe una zona con ese nombre.");
            case BAD_SELECTION -> plugin.messages().send(player, "&cLa selección no es válida.");
            case WRONG_WORLD -> plugin.messages().send(player,
                    "&cLa selección debe estar en el mundo &f" + dungeon.world() + "&c.");
            case UNKNOWN_MOB -> plugin.messages().send(player, "&cEse mob no existe en MythicMobs.");
        }
        new ZonesMenu(plugin, dungeonId).open(player);
    }
}
