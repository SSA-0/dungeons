package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.room.BossRoom;
import club.akipvp.dungeons.room.RoomManager;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.Selection;
import club.akipvp.dungeons.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class RoomsMenu extends Menu {

    private final String dungeonId;

    public RoomsMenu(DungeonsPlugin plugin, String dungeonId) {
        super(plugin);
        this.dungeonId = dungeonId;
    }

    @Override
    protected Component title() {
        return Messages.color("&8Salas de boss &7- " + dungeonId);
    }

    @Override
    protected int size() { return 54; }

    private List<BossRoom> rooms() {
        return new ArrayList<>(plugin.rooms().roomsOf(dungeonId));
    }

    @Override
    protected void build(Inventory inv) {
        List<BossRoom> list = rooms();
        for (int i = 0; i < list.size() && i < 45; i++) {
            BossRoom r = list.get(i);
            inv.setItem(i, MenuItems.item(Material.IRON_DOOR, "&6" + r.name(),
                    "&7Tamaño: &f" + r.size(),
                    "&7Llaves: &f" + r.required() + " &7de &f" + r.keys().size(),
                    "&7Estado: " + (plugin.rooms().isClaimed(dungeonId, r.name()) ? "&cocupada" : "&alibre"),
                    "", "&eClic para editar"));
        }
        inv.setItem(45, MenuItems.item(Material.ARROW, "&7Volver"));
        inv.setItem(49, MenuItems.item(Material.EMERALD, "&aCrear sala",
                "&7Usa la selección de la varita.", "&7Te pediré el nombre por chat."));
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
        List<BossRoom> list = rooms();
        if (slot >= 0 && slot < list.size() && slot < 45) {
            new RoomMenu(plugin, dungeonId, list.get(slot).name()).open(player);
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

        plugin.prompts().ask(player, "&eEscribe el &fnombre &ede la sala (letras, números, _ y -):", name -> {
            RoomManager.CreateResult result = plugin.rooms().create(dungeon.get(), name, selection);
            switch (result) {
                case CREATED -> {
                    plugin.messages().send(player, "&aSala creada. Ajusta sus valores en el menú.");
                    new RoomMenu(plugin, dungeonId, ZoneManager.sanitize(name)).open(player);
                    return;
                }
                case EXISTS -> plugin.messages().send(player, "&cYa existe una sala con ese nombre.");
                case BAD_SELECTION -> plugin.messages().send(player, "&cLa selección no es válida.");
                case WRONG_WORLD -> plugin.messages().send(player,
                        "&cLa selección debe estar en el mundo &f" + dungeon.get().world() + "&c.");
            }
            new RoomsMenu(plugin, dungeonId).open(player);
        });
    }
}
