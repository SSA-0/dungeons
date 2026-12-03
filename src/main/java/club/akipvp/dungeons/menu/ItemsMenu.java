package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.QuestItemDef;
import club.akipvp.dungeons.util.Ids;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

/** Objetos de mision de la dungeon (las llaves son los que empiezan por "key"). */
public final class ItemsMenu extends Menu {

    private final String dungeonId;

    public ItemsMenu(DungeonsPlugin plugin, String dungeonId) {
        super(plugin);
        this.dungeonId = dungeonId;
    }

    @Override
    protected Component title() { return Messages.color("&8Objetos &7- " + dungeonId); }

    @Override
    protected int size() { return 54; }

    private List<QuestItemDef> items() {
        DungeonDefinition d = plugin.registry().get(dungeonId).orElse(null);
        if (d == null) return new ArrayList<>();
        return new ArrayList<>(d.questItems().values());
    }

    @Override
    protected void build(Inventory inv) {
        List<QuestItemDef> list = items();
        for (int i = 0; i < list.size() && i < 45; i++) {
            QuestItemDef q = list.get(i);
            Material material = Material.matchMaterial(q.material());
            inv.setItem(i, MenuItems.item(material != null ? material : Material.PAPER,
                    "&6" + q.displayName(),
                    "&7ID: &f" + q.id(),
                    q.id().startsWith("key") ? "&7Tipo: &fllave" : "&7Tipo: &fobjeto de misión",
                    "", "&eClic para editar"));
        }
        inv.setItem(45, MenuItems.item(Material.ARROW, "&7Volver"));
        inv.setItem(48, MenuItems.item(Material.TRIPWIRE_HOOK, "&aCrear llave",
                "&7Solo te pido el nombre.", "&7El ID empieza por &fkey_&7."));
        inv.setItem(50, MenuItems.item(Material.EMERALD, "&aCrear objeto",
                "&7Te pido ID y nombre.", "&7El icono será el objeto que tengas en la mano."));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        if (slot == 45) {
            new DungeonMenu(plugin, dungeonId).open(player);
            return;
        }
        if (slot == 48) {
            addKey(player);
            return;
        }
        if (slot == 50) {
            addItem(player);
            return;
        }
        List<QuestItemDef> list = items();
        if (slot >= 0 && slot < list.size() && slot < 45) {
            new ItemMenu(plugin, dungeonId, list.get(slot).id()).open(player);
        }
    }

    private boolean exists(String id) {
        return plugin.registry().get(dungeonId).map(d -> d.questItems().containsKey(id)).orElse(false);
    }

    private void addKey(Player player) {
        plugin.prompts().ask(player, "&eEscribe el &fnombre &ede la llave (ej: &6Llave Roja&e, admite colores con &):", name -> {
            String id = "key_" + ZoneManager.sanitize(Ids.stripColors(name));
            if (exists(id)) {
                plugin.messages().send(player, "&cYa existe un objeto con el ID &f" + id + "&c.");
                new ItemsMenu(plugin, dungeonId).open(player);
                return;
            }
            if (plugin.editor().addItem(dungeonId, id, name, Material.TRIPWIRE_HOOK)) {
                plugin.messages().send(player, "&aLlave creada: &f" + id);
                new ItemMenu(plugin, dungeonId, id).open(player);
                return;
            }
            new ItemsMenu(plugin, dungeonId).open(player);
        });
    }

    private void addItem(Player player) {
        plugin.prompts().ask(player, "&eEscribe el &fID &edel objeto (letras, números, _ y -):", raw -> {
            String id = ZoneManager.sanitize(raw);
            if (exists(id)) {
                plugin.messages().send(player, "&cYa existe un objeto con ese ID.");
                new ItemsMenu(plugin, dungeonId).open(player);
                return;
            }
            plugin.prompts().ask(player, "&eEscribe el &fnombre visible &e(admite colores con &).\n"
                    + "&7El icono será el objeto que tienes ahora en la mano.", name -> {
                Material hand = player.getInventory().getItemInMainHand().getType();
                Material material = hand.isAir() ? Material.PAPER : hand;
                if (plugin.editor().addItem(dungeonId, id, name, material)) {
                    plugin.messages().send(player, "&aObjeto creado: &f" + id);
                    new ItemMenu(plugin, dungeonId, id).open(player);
                    return;
                }
                new ItemsMenu(plugin, dungeonId).open(player);
            });
        });
    }
}
