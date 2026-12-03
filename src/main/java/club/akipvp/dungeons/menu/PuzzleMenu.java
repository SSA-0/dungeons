package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition.PuzzleDef;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.Optional;

/** Edicion de un puzzle: nombre, llave de recompensa, prueba y borrado. */
public final class PuzzleMenu extends Menu {

    private final String dungeonId;
    private final String puzzleId;

    public PuzzleMenu(DungeonsPlugin plugin, String dungeonId, String puzzleId) {
        super(plugin);
        this.dungeonId = dungeonId;
        this.puzzleId = puzzleId;
    }

    @Override
    protected Component title() { return Messages.color("&8Puzzle &7- " + puzzleId); }

    @Override
    protected int size() { return 27; }

    private Optional<PuzzleDef> puzzle() {
        return plugin.registry().get(dungeonId).map(d -> d.puzzles().get(puzzleId));
    }

    @Override
    protected void build(Inventory inv) {
        PuzzleDef p = puzzle().orElse(null);
        if (p == null) return;
        boolean key = p.rewardItem() != null;

        inv.setItem(10, MenuItems.item(Material.NAME_TAG, "&bNombre", "&7Actual: &f" + p.displayName(), "", "&eClic para cambiar"));
        inv.setItem(12, MenuItems.item(key ? Material.TRIPWIRE_HOOK : Material.GRAY_DYE,
                "&bDar llave al completar: " + (key ? "&aSÍ" : "&cNO"),
                key ? "&7Llave: &f" + p.rewardItem() : "&7No entrega ningún objeto.", "",
                "&7Las llaves sirven para abrir la sala del boss.", "", "&eClic para cambiar"));
        inv.setItem(14, MenuItems.item(Material.REDSTONE_TORCH, "&bCompletar para mí (prueba)",
                "&7Lo marca como completado en tu expedición.", "&7Necesitas una expedición activa."));
        inv.setItem(16, MenuItems.item(Material.BARRIER, "&cEliminar puzzle", "&7Shift + clic para confirmar."));
        inv.setItem(18, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        PuzzleDef p = puzzle().orElse(null);
        if (p == null) {
            new PuzzlesMenu(plugin, dungeonId).open(player);
            return;
        }
        switch (slot) {
            case 10 -> plugin.prompts().ask(player, "&eEscribe el nuevo &fnombre &edel puzzle:", text -> {
                if (plugin.editor().set(dungeonId, "puzzles." + puzzleId + ".display-name", text)) {
                    plugin.messages().send(player, "&aNombre actualizado.");
                }
                new PuzzleMenu(plugin, dungeonId, puzzleId).open(player);
            });
            case 12 -> {
                if (plugin.editor().setPuzzleKey(dungeonId, puzzleId, p.rewardItem() == null)) redraw();
            }
            case 14 -> {
                player.closeInventory();
                player.performCommand("dungeons puzzle complete " + player.getName() + " " + puzzleId);
            }
            case 16 -> {
                if (click.isShiftClick()) {
                    plugin.editor().removePuzzle(dungeonId, puzzleId);
                    plugin.messages().send(player, "&cPuzzle eliminado.");
                    new PuzzlesMenu(plugin, dungeonId).open(player);
                } else {
                    plugin.messages().send(player, "&7Usa &fShift + clic &7para eliminar el puzzle.");
                }
            }
            case 18 -> new PuzzlesMenu(plugin, dungeonId).open(player);
            default -> { }
        }
    }
}
