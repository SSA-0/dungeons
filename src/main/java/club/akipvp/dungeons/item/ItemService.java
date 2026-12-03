package club.akipvp.dungeons.item;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.QuestItemDef;
import club.akipvp.dungeons.expedition.Expedition;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Objetos de mision: ligados a dueño + expedicion + dungeon mediante
 * PersistentDataContainer (dungeons:item_id, owner, expedition, dungeon).
 */
public final class ItemService {

    public enum GiveResult { GIVEN, NO_EXPEDITION, OUTSIDE_DUNGEON, UNKNOWN_ITEM, ALREADY_HAS, INVENTORY_FULL }

    private final DungeonsPlugin plugin;
    private final NamespacedKey idKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey expeditionKey;
    private final NamespacedKey dungeonKey;

    public ItemService(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "item_id");
        this.ownerKey = new NamespacedKey(plugin, "owner");
        this.expeditionKey = new NamespacedKey(plugin, "expedition");
        this.dungeonKey = new NamespacedKey(plugin, "dungeon");
    }

    // ============================================================
    // ENTREGAR
    // ============================================================

    /** Entrega un objeto de la Dungeon actual del jugador, ligado a su expedicion. */
    public GiveResult give(Player player, String itemId) {
        Optional<Expedition> found = plugin.expeditions().get(player.getUniqueId());
        if (found.isEmpty()) return GiveResult.NO_EXPEDITION;
        Expedition expedition = found.get();

        Optional<DungeonDefinition> dungeon = plugin.registry().byNumber(expedition.dungeonNumber());
        if (dungeon.isEmpty() || !player.getWorld().getName().equals(dungeon.get().world())) {
            return GiveResult.OUTSIDE_DUNGEON;
        }
        QuestItemDef def = dungeon.get().questItems().get(itemId);
        if (def == null) return GiveResult.UNKNOWN_ITEM;

        if (has(player, itemId)) return GiveResult.ALREADY_HAS;

        ItemStack stack = create(player, expedition, def);
        if (!player.getInventory().addItem(stack).isEmpty()) {
            return GiveResult.INVENTORY_FULL;
        }
        plugin.messages().send(player, "&aHas recibido: &f" + def.displayName());
        return GiveResult.GIVEN;
    }

    private ItemStack create(Player player, Expedition expedition, QuestItemDef def) {
        Material material = Material.matchMaterial(def.material());
        ItemStack stack = new ItemStack(material != null ? material : Material.PAPER);

        stack.editMeta(meta -> {
            meta.displayName(plain(def.displayName()));

            List<Component> lore = new ArrayList<>();
            for (String line : def.lore()) {
                lore.add(plain(line));
            }
            lore.add(plain("&8Objeto de misión · Expedición #" + expedition.id()));
            meta.lore(lore);

            PersistentDataContainer data = meta.getPersistentDataContainer();
            data.set(idKey, PersistentDataType.STRING, def.id());
            data.set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
            data.set(expeditionKey, PersistentDataType.INTEGER, expedition.id());
            data.set(dungeonKey, PersistentDataType.INTEGER, expedition.dungeonNumber());
        });
        return stack;
    }

    private static Component plain(String text) {
        return Messages.color(text).decoration(TextDecoration.ITALIC, false);
    }

    // ============================================================
    // CONSULTAR
    // ============================================================

    private PersistentDataContainer container(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) return null;
        return stack.getItemMeta().getPersistentDataContainer();
    }

    /** ID del objeto de mision, o null si no es un objeto de mision. */
    public String itemId(ItemStack stack) {
        PersistentDataContainer data = container(stack);
        return data == null ? null : data.get(idKey, PersistentDataType.STRING);
    }

    public boolean isQuestItem(ItemStack stack) {
        return itemId(stack) != null;
    }

    /** Valido = es un objeto de mision, del jugador, de SU expedicion y de SU Dungeon actual. */
    public boolean isValidFor(ItemStack stack, Player player) {
        PersistentDataContainer data = container(stack);
        if (data == null || data.get(idKey, PersistentDataType.STRING) == null) return false;

        Optional<Expedition> found = plugin.expeditions().get(player.getUniqueId());
        if (found.isEmpty()) return false;

        String owner = data.get(ownerKey, PersistentDataType.STRING);
        Integer expeditionId = data.get(expeditionKey, PersistentDataType.INTEGER);
        Integer dungeonNumber = data.get(dungeonKey, PersistentDataType.INTEGER);
        if (owner == null || expeditionId == null || dungeonNumber == null) return false;

        return owner.equals(player.getUniqueId().toString())
                && expeditionId == found.get().id()
                && dungeonNumber == found.get().dungeonNumber();
    }

    /** true si el jugador lleva ese objeto, valido para su expedicion actual. */
    public boolean has(Player player, String itemId) {
        for (ItemStack stack : player.getInventory().getContents()) {
            if (itemId.equals(itemId(stack)) && isValidFor(stack, player)) return true;
        }
        return false;
    }

    // ============================================================
    // RETIRAR
    // ============================================================

    /** Gasta una unidad de un objeto valido (p. ej. al entregarlo a un NPC). */
    public boolean consume(Player player, String itemId) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            if (itemId.equals(itemId(stack)) && isValidFor(stack, player)) {
                if (stack.getAmount() > 1) {
                    stack.setAmount(stack.getAmount() - 1);
                } else {
                    contents[i] = null;
                }
                inventory.setContents(contents);
                return true;
            }
        }
        return false;
    }

    /** Quita todos los objetos de mision (al terminar la expedicion). */
    public void removeAll(Player player) {
        removeIf(player, this::isQuestItem);
    }

    /** Quita los objetos de mision que no valen para la expedicion/Dungeon actual. */
    public void purgeInvalid(Player player) {
        removeIf(player, stack -> isQuestItem(stack) && !isValidFor(stack, player));
    }

    private void removeIf(Player player, Predicate<ItemStack> condition) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        boolean changed = false;
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null && condition.test(contents[i])) {
                contents[i] = null;
                changed = true;
            }
        }
        if (changed) inventory.setContents(contents);
    }
}
