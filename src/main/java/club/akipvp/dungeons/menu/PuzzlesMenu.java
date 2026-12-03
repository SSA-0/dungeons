package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.PuzzleDef;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class PuzzlesMenu extends Menu {

    private final String dungeonId;

    public PuzzlesMenu(DungeonsPlugin plugin, String dungeonId) {
        super(plugin);
        this.dungeonId = dungeonId;
    }

    @Override
    protected Component title() { return Messages.color("&8Puzzles &7- " + dungeonId); }

    @Override
    protected int size() { return 54; }

    private List<PuzzleDef> puzzles() {
        DungeonDefinition d = plugin.registry().get(dungeonId).orElse(null);
        if (d == null) return new ArrayList<>();
        return new ArrayList<>(d.puzzles().values());
    }

    @Override
    protected void build(Inventory inv) {
        List<PuzzleDef> list = puzzles();
        for (int i = 0; i < list.size() && i < 45; i++) {
            PuzzleDef p = list.get(i);
            inv.setItem(i, MenuItems.item(p.rewardItem() != null ? Material.TRIPWIRE_HOOK : Material.PAPER,
                    "&6" + p.displayName(),
                    "&7ID: &f" + p.id(),
                    "&7Llave al completar: &f" + (p.rewardItem() == null ? "no" : p.rewardItem()),
                    "", "&eClic para editar"));
        }
        inv.setItem(45, MenuItems.item(Material.ARROW, "&7Volver"));
        inv.setItem(49, MenuItems.item(Material.EMERALD, "&aAñadir puzzle",
                "&7Te pediré el ID y el nombre.", "&7Después podrás hacer que dé una llave."));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        if (slot == 45) {
            new DungeonMenu(plugin, dungeonId).open(player);
            return;
        }
        if (slot == 49) {
            add(player);
            return;
        }
        List<PuzzleDef> list = puzzles();
        if (slot >= 0 && slot < list.size() && slot < 45) {
            new PuzzleMenu(plugin, dungeonId, list.get(slot).id()).open(player);
        }
    }

    private void add(Player player) {
        plugin.prompts().ask(player, "&eEscribe el &fID &edel puzzle nuevo (letras, números, _ y -):", raw -> {
            String id = ZoneManager.sanitize(raw);
            boolean exists = plugin.registry().get(dungeonId).map(d -> d.puzzles().containsKey(id)).orElse(false);
            if (exists) {
                plugin.messages().send(player, "&cYa existe un puzzle con ese ID.");
                new PuzzlesMenu(plugin, dungeonId).open(player);
                return;
            }
            plugin.prompts().ask(player, "&eEscribe el &fnombre visible &edel puzzle (admite colores con &):", name -> {
                if (plugin.editor().addPuzzle(dungeonId, id, name)) {
                    plugin.messages().send(player, "&aPuzzle creado. Actívale la llave si quieres que dé una.");
                    new PuzzleMenu(plugin, dungeonId, id).open(player);
                    return;
                }
                new PuzzlesMenu(plugin, dungeonId).open(player);
            });
        });
    }
}
