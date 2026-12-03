package club.akipvp.dungeons.zone;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Varita para marcar zonas + selecciones por jugador. */
public final class WandService {

    private final DungeonsPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, Selection> selections = new HashMap<>();

    public WandService(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "wand");
    }

    public ItemStack create() {
        ItemStack stack = new ItemStack(Material.BLAZE_ROD);
        stack.editMeta(meta -> {
            meta.displayName(plain("&6Varita de zonas"));
            meta.lore(List.of(
                    plain("&7Clic izquierdo: &fposición 1"),
                    plain("&7Clic derecho: &fposición 2"),
                    plain(""),
                    plain("&7Después usa &f/dungeons admin &7→ Zonas")));
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        });
        return stack;
    }

    public void give(Player player) {
        if (!player.getInventory().addItem(create()).isEmpty()) {
            plugin.messages().send(player, "&cTu inventario está lleno.");
            return;
        }
        plugin.messages().send(player, "&aHas recibido la varita de zonas.");
    }

    public boolean isWand(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public Selection selection(UUID playerId) {
        return selections.computeIfAbsent(playerId, k -> new Selection());
    }

    public void clear(UUID playerId) {
        selections.remove(playerId);
    }

    private static Component plain(String text) {
        return Messages.color(text).decoration(TextDecoration.ITALIC, false);
    }
}
