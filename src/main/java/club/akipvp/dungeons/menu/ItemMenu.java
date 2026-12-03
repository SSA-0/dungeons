package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition.QuestItemDef;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.Optional;

/** Edicion de un objeto de mision. */
public final class ItemMenu extends Menu {

    private final String dungeonId;
    private final String itemId;

    public ItemMenu(DungeonsPlugin plugin, String dungeonId, String itemId) {
        super(plugin);
        this.dungeonId = dungeonId;
        this.itemId = itemId;
    }

    @Override
    protected Component title() { return Messages.color("&8Objeto &7- " + itemId); }

    @Override
    protected int size() { return 27; }

    private Optional<QuestItemDef> item() {
        return plugin.registry().get(dungeonId).map(d -> d.questItems().get(itemId));
    }

    @Override
    protected void build(Inventory inv) {
        QuestItemDef q = item().orElse(null);
        if (q == null) return;
        Material material = Material.matchMaterial(q.material());

        inv.setItem(4, MenuItems.item(material != null ? material : Material.PAPER, "&f" + q.displayName(),
                "&7ID: &f" + q.id(), "&7Material: &f" + q.material()));
        inv.setItem(10, MenuItems.item(Material.NAME_TAG, "&bNombre", "&7Actual: &f" + q.displayName(), "", "&eClic para cambiar"));
        inv.setItem(12, MenuItems.item(Material.ITEM_FRAME, "&bIcono = objeto de mi mano",
                "&7Material actual: &f" + q.material(), "", "&eClic con el objeto en la mano"));
        inv.setItem(14, MenuItems.item(Material.EMERALD, "&bDármelo (prueba)",
                "&7Necesitas una expedición activa", "&7dentro del mundo de la dungeon."));
        inv.setItem(16, MenuItems.item(Material.BARRIER, "&cEliminar objeto",
                "&7También se quita de puzzles, bosses,", "&7NPC y salas que lo usaban.", "", "&7Shift + clic para confirmar."));
        inv.setItem(18, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        if (item().isEmpty()) {
            new ItemsMenu(plugin, dungeonId).open(player);
            return;
        }
        switch (slot) {
            case 10 -> plugin.prompts().ask(player, "&eEscribe el nuevo &fnombre &edel objeto:", text -> {
                if (plugin.editor().set(dungeonId, "quest-items." + itemId + ".display-name", text)) {
                    plugin.messages().send(player, "&aNombre actualizado.");
                }
                new ItemMenu(plugin, dungeonId, itemId).open(player);
            });
            case 12 -> {
                Material hand = player.getInventory().getItemInMainHand().getType();
                if (hand.isAir()) {
                    plugin.messages().send(player, "&cSostén en la mano el objeto que quieres usar de icono.");
                } else if (plugin.editor().set(dungeonId, "quest-items." + itemId + ".material", hand.name())) {
                    redraw();
                }
            }
            case 14 -> {
                player.closeInventory();
                player.performCommand("dungeons item give " + player.getName() + " " + itemId);
            }
            case 16 -> {
                if (click.isShiftClick()) {
                    plugin.editor().removeItem(dungeonId, itemId);
                    plugin.messages().send(player, "&cObjeto eliminado.");
                    new ItemsMenu(plugin, dungeonId).open(player);
                } else {
                    plugin.messages().send(player, "&7Usa &fShift + clic &7para eliminar el objeto.");
                }
            }
            case 18 -> new ItemsMenu(plugin, dungeonId).open(player);
            default -> { }
        }
    }
}
