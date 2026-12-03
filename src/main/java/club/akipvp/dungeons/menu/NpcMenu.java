package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.NpcDef;
import club.akipvp.dungeons.dungeon.DungeonDefinition.QuestItemDef;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** NPC de progresion: nombre, dungeon que desbloquea y objetos que pide. */
public final class NpcMenu extends Menu {

    private final String dungeonId;

    public NpcMenu(DungeonsPlugin plugin, String dungeonId) {
        super(plugin);
        this.dungeonId = dungeonId;
    }

    @Override
    protected Component title() { return Messages.color("&8NPC &7- " + dungeonId); }

    @Override
    protected int size() { return 36; }

    private Optional<DungeonDefinition> dungeon() {
        return plugin.registry().get(dungeonId);
    }

    @Override
    protected void build(Inventory inv) {
        DungeonDefinition d = dungeon().orElse(null);
        if (d == null) return;
        NpcDef npc = d.npc();

        if (npc == null) {
            inv.setItem(13, MenuItems.item(Material.EMERALD, "&aCrear NPC de progresión",
                    "&7Es quien deja pasar a la siguiente", "&7Dungeon a cambio de objetos.", "", "&eClic para crear"));
            inv.setItem(31, MenuItems.item(Material.ARROW, "&7Volver"));
            return;
        }

        inv.setItem(10, MenuItems.item(Material.NAME_TAG, "&bNombre del NPC", "&7Actual: &f" + npc.displayName(), "", "&eClic para cambiar"));
        boolean exists = plugin.registry().byNumber(npc.unlocksDungeon()).isPresent();
        inv.setItem(11, MenuItems.item(Material.ENDER_EYE, "&bDesbloquea la Dungeon",
                "&7Actual: &f" + npc.unlocksDungeon() + (exists ? "" : " &e(aún no existe)"), "", MenuItems.ADJUST_HINT));
        inv.setItem(13, MenuItems.item(Material.PAPER, "&bCómo conectarlo con tu NPC",
                "&7En Citizens/FancyNpcs, haz que el clic", "&7ejecute como consola:", "",
                "&f/dungeons npc interact %player% " + dungeonId));
        inv.setItem(15, MenuItems.item(Material.ENDER_PEARL, "&bProbar el NPC", "&7Interactúas como si fueras el jugador."));
        inv.setItem(16, MenuItems.item(Material.BARRIER, "&cEliminar NPC", "&7Shift + clic para confirmar."));
        inv.setItem(17, MenuItems.item(Material.OAK_SIGN, "&bObjetos que pide", "&7Marca abajo los que debe entregar.", "&7Brillan los que pide."));

        List<QuestItemDef> items = new ArrayList<>(d.questItems().values());
        for (int i = 0; i < items.size() && i < 9; i++) {
            QuestItemDef q = items.get(i);
            Material material = Material.matchMaterial(q.material());
            boolean required = npc.requiresItems().contains(q.id());
            ItemStack stack = MenuItems.item(material != null ? material : Material.PAPER, "&f" + q.displayName(),
                    "&7Lo pide: " + (required ? "&aSÍ" : "&cNO"), "", "&eClic para cambiar");
            if (required) stack.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
            inv.setItem(18 + i, stack);
        }
        inv.setItem(31, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        DungeonDefinition d = dungeon().orElse(null);
        if (d == null) {
            player.closeInventory();
            return;
        }
        if (slot == 31) {
            new DungeonMenu(plugin, dungeonId).open(player);
            return;
        }
        NpcDef npc = d.npc();
        if (npc == null) {
            if (slot == 13) createNpc(player);
            return;
        }

        if (slot == 10) {
            plugin.prompts().ask(player, "&eEscribe el nuevo &fnombre &edel NPC (admite colores con &):", text -> {
                if (plugin.editor().set(dungeonId, "npc.display-name", text)) {
                    plugin.messages().send(player, "&aNombre actualizado.");
                }
                new NpcMenu(plugin, dungeonId).open(player);
            });
        } else if (slot == 11) {
            int delta = MenuItems.delta(click, 1);
            if (delta != 0 && plugin.editor().set(dungeonId, "npc.unlocks-dungeon", Math.max(1, npc.unlocksDungeon() + delta))) {
                redraw();
            }
        } else if (slot == 15) {
            player.closeInventory();
            player.performCommand("dungeons npc interact " + player.getName() + " " + dungeonId);
        } else if (slot == 16) {
            if (click.isShiftClick()) {
                plugin.editor().removeNpc(dungeonId);
                plugin.messages().send(player, "&cNPC eliminado.");
                redraw();
            } else {
                plugin.messages().send(player, "&7Usa &fShift + clic &7para eliminar el NPC.");
            }
        } else if (slot >= 18 && slot < 27) {
            List<QuestItemDef> items = new ArrayList<>(d.questItems().values());
            int index = slot - 18;
            if (index < items.size()) {
                List<String> required = new ArrayList<>(npc.requiresItems());
                String id = items.get(index).id();
                if (!required.remove(id)) required.add(id);
                if (plugin.editor().set(dungeonId, "npc.requires.items", required)) redraw();
            }
        }
    }

    private void createNpc(Player player) {
        plugin.prompts().ask(player, "&eEscribe el &fID &edel NPC (letras, números, _ y -):", raw -> {
            String id = ZoneManager.sanitize(raw);
            plugin.prompts().ask(player, "&eEscribe el &fnombre visible &edel NPC (admite colores con &):", name -> {
                if (plugin.editor().createNpc(dungeonId, id, name)) {
                    plugin.messages().send(player, "&aNPC creado. Marca los objetos que pedirá.");
                }
                new NpcMenu(plugin, dungeonId).open(player);
            });
        });
    }
}
