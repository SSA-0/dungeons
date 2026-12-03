package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;

final class MenuItems {

    static final String ADJUST_HINT = "&7Clic izq: &a+ &7· Clic der: &c- &7· Shift: x5";

    private MenuItems() {}

    static ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        stack.editMeta(meta -> {
            meta.displayName(plain(name));
            if (lore.length > 0) {
                meta.lore(Arrays.stream(lore).map(MenuItems::plain).toList());
            }
        });
        return stack;
    }

    static Component plain(String text) {
        return Messages.color(text).decoration(TextDecoration.ITALIC, false);
    }

    /** Cambio al ajustar un numero: izq +unit, der -unit, shift x5. */
    static int delta(ClickType click, int unit) {
        return switch (click) {
            case LEFT -> unit;
            case RIGHT -> -unit;
            case SHIFT_LEFT -> unit * 5;
            case SHIFT_RIGHT -> -unit * 5;
            default -> 0;
        };
    }
}
